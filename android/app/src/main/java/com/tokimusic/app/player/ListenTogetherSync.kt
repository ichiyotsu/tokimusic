package com.tokimusic.app.player

import com.tokimusic.app.data.api.LT_CMD_GOTO
import com.tokimusic.app.data.api.LT_CMD_PAUSE
import com.tokimusic.app.data.api.LT_CMD_PLAY
import com.tokimusic.app.data.api.LT_CMD_SEEK
import com.tokimusic.app.data.api.LtPlayState

/**
 * 一起听同步决策（本轮 0146，纯函数，JVM 单测覆盖）。同步是叠加在现有
 * 播放器之上的一层：这里只做「该发什么命令 / 该跟随什么动作」的决策，
 * 不碰 PlayerController 本身。
 *
 * 时间语义：房主上报的 progress 是上报时刻的位置（毫秒，照上游参考页
 * playCommand 的 currentTime*1000）。访客拿到时已过去一段时间，房主
 * 处于播放态时按经过时长补偿后再比对；暂停态不补偿。
 */

/** 访客进度容差：与房主期望位置相差在此以内不 seek（避免抖动反复跳）。 */
const val LT_PROGRESS_TOLERANCE_MS = 2_500L

/** 房主心跳间隔：heartbeat 接口本身就是保活/状态发布通道，10 秒一发。 */
const val LT_HEARTBEAT_INTERVAL_MS = 10_000L

/** 房主 seek 判定：实际位置偏离「上次位置 + 自然流逝」超过此值算拖动。 */
const val LT_HOST_SEEK_THRESHOLD_MS = 3_000L

/** 房主某一时刻的播放快照（songId<=0 表示当前不是可发布的网易云歌曲）。 */
data class LtHostSnapshot(
    val songId: Long,
    val playing: Boolean,
    val positionMs: Long,
    val queueIds: List<Long>,
)

/** 房主需要发出的动作（由控制器翻译成上游接口调用）。 */
sealed interface LtHostAction {
    data class PlayCommand(
        val commandType: String,
        val playing: Boolean,
        val progressMs: Long,
        val formerSongId: String,
        val targetSongId: Long,
    ) : LtHostAction

    data class SyncList(val displayIds: List<Long>) : LtHostAction
    data class Heartbeat(val songId: Long, val playing: Boolean, val progressMs: Long) : LtHostAction
}

/**
 * 房主发布决策：对比前后两帧快照与时间，决定要发的播放指令 / 列表
 * 同步 / 心跳。[prev] 为 null 表示刚建房（首帧：有歌发 GOTO + 列表
 * 同步 + 心跳，让晚加入的访客有完整起点）。
 * 当前不是网易云歌曲（songId<=0）时不发布任何播放状态（源门禁）。
 */
fun decideHostPublish(
    prev: LtHostSnapshot?,
    now: LtHostSnapshot,
    prevAtMs: Long,
    nowMs: Long,
    lastHeartbeatAtMs: Long,
): List<LtHostAction> {
    if (now.songId <= 0) return emptyList()
    val out = ArrayList<LtHostAction>()
    if (prev == null || prev.songId <= 0) {
        out += LtHostAction.PlayCommand(LT_CMD_GOTO, now.playing, now.positionMs, "-1", now.songId)
        if (now.queueIds.isNotEmpty()) out += LtHostAction.SyncList(now.queueIds)
        out += LtHostAction.Heartbeat(now.songId, now.playing, now.positionMs)
        return out
    }
    if (now.songId != prev.songId) {
        out += LtHostAction.PlayCommand(LT_CMD_GOTO, now.playing, now.positionMs, prev.songId.toString(), now.songId)
    } else if (now.playing != prev.playing) {
        out += LtHostAction.PlayCommand(if (now.playing) LT_CMD_PLAY else LT_CMD_PAUSE, now.playing, now.positionMs, now.songId.toString(), now.songId)
    } else {
        val expected = prev.positionMs + if (prev.playing) (nowMs - prevAtMs).coerceAtLeast(0) else 0L
        if (kotlin.math.abs(now.positionMs - expected) > LT_HOST_SEEK_THRESHOLD_MS) {
            out += LtHostAction.PlayCommand(LT_CMD_SEEK, now.playing, now.positionMs, now.songId.toString(), now.songId)
        }
    }
    if (now.queueIds != prev.queueIds && now.queueIds.isNotEmpty()) {
        out += LtHostAction.SyncList(now.queueIds)
    }
    if (nowMs - lastHeartbeatAtMs >= LT_HEARTBEAT_INTERVAL_MS) {
        out += LtHostAction.Heartbeat(now.songId, now.playing, now.positionMs)
    }
    return out
}

/** 访客收到的房主状态（附本地接收时刻，用于进度补偿）。 */
data class LtRemoteState(
    val playState: LtPlayState,
    val fetchedAtMs: Long,
)

/** 访客需要执行的跟随动作（由控制器翻译成播放器操作）。 */
sealed interface LtFollowAction {
    data class SwitchSong(val songId: Long, val positionMs: Long, val playing: Boolean) : LtFollowAction
    data class SeekTo(val positionMs: Long) : LtFollowAction
    data class SetPlaying(val playing: Boolean) : LtFollowAction
}

/** 房主期望位置：播放态按取回后经过的时长补偿，暂停态原样。 */
fun expectedRemotePosition(remote: LtRemoteState, nowMs: Long): Long =
    remote.playState.progressMs + if (remote.playState.playing) (nowMs - remote.fetchedAtMs).coerceAtLeast(0) else 0L

/**
 * 访客跟随决策：
 * - 房主换歌 → 切歌到期望位置，并按房主播放态收尾（暂停时切完即停）。
 * - 同歌：进度漂移超过 [LT_PROGRESS_TOLERANCE_MS] 才 seek；播放态
 *   不一致时对齐播放态（暂停优先于 seek，先停再对位置，免得边播边跳）。
 */
fun decideGuestFollow(
    remote: LtRemoteState,
    localSongId: Long?,
    localPlaying: Boolean,
    localPositionMs: Long,
    nowMs: Long,
): List<LtFollowAction> {
    val target = remote.playState
    if (target.songId <= 0) return emptyList()
    val expected = expectedRemotePosition(remote, nowMs)
    if (localSongId != target.songId) {
        val out = ArrayList<LtFollowAction>()
        out += LtFollowAction.SwitchSong(target.songId, expected, target.playing)
        if (!target.playing) out += LtFollowAction.SetPlaying(false)
        return out
    }
    val out = ArrayList<LtFollowAction>()
    val drift = kotlin.math.abs(localPositionMs - expected)
    if (localPlaying != target.playing && !target.playing) {
        out += LtFollowAction.SetPlaying(false)
        if (drift > LT_PROGRESS_TOLERANCE_MS) out += LtFollowAction.SeekTo(expected)
    } else {
        if (drift > LT_PROGRESS_TOLERANCE_MS) out += LtFollowAction.SeekTo(expected)
        if (localPlaying != target.playing) out += LtFollowAction.SetPlaying(target.playing)
    }
    return out
}
