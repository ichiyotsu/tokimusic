package com.tokimusic.app.player

import com.tokimusic.app.R
import com.tokimusic.app.data.AppStrings
import com.tokimusic.app.data.api.ApiException
import com.tokimusic.app.data.api.LtUser
import com.tokimusic.app.data.api.NeteaseApi
import com.tokimusic.app.data.api.apiErrorText
import com.tokimusic.app.data.api.parseLtInvite
import com.tokimusic.app.data.model.MusicSource
import com.tokimusic.app.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 一起听会话控制器（本轮 0146）。同步是叠加在现有播放器之上的一层：
 * 本类只读 PlayerController 的状态、调用它既有的 toggle/seekTo，并通过
 * AppViewModel 的 play() 切歌；关房即取消全部循环，与播放器完全脱离，
 * 不改播放器任何既有逻辑。
 *
 * 机制（全部出自上游 module/listentogether_* 与官方主机参考页）：
 * - 房主：1 秒监视本地播放快照，变化经 decideHostPublish 翻译成
 *   play/command/report（GOTO/PLAY/PAUSE/seek）与 sync/list REPLACE；
 *   每 10 秒 heartbeat 发布当前 songId/playStatus/progress（毫秒）。
 *   只发布 NeteaseMusic 源歌曲，非网易云歌曲在房期间不外发。
 * - 访客：每 3 秒 room/check 取房间播放状态（响应形状上游未给，
 *   解析是防御式多路径，见 ListenTogether.kt），经 decideGuestFollow
 *   跟随切歌 / 对齐播放态 / 进度（容差 2.5 秒）；每 15 秒刷新一次
 *   sync/playlist/get 的房间列表作为本地队列。访客不发心跳——上游
 *   没有访客上报播放状态的语义证据，访客在房靠 accept + status。
 * - 双方：每 15 秒 status/get 巡查在房状态（响应形状见参考页），
 *   服务端确认不在房才解散本地会话；网络失败只跳过本轮，不误散房。
 * - 结束/退出：上游只有 end/v2 一条路，房主「结束」与访客「退出」
 *   都走它；本地先脱离（停循环、清状态），请求失败如实报原因。
 */
class ListenTogetherController(
    private val scope: CoroutineScope,
    private val api: NeteaseApi,
    private val player: PlayerController,
    private val myUid: () -> Long?,
    private val playSongs: (List<Song>, Int) -> Unit,
    private val showMessage: (String) -> Unit,
) {
    data class UiState(
        val inRoom: Boolean = false,
        val isHost: Boolean = false,
        val roomId: String = "",
        val inviterId: Long = 0,
        val users: List<LtUser> = emptyList(),
        val busy: Boolean = false,
        /** 访客视角：房间当前同步的歌曲名（本地解析到才有）。 */
        val roomSongName: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    /** 播放指令与列表同步共用一个递增序号（参考页 clientSeq 同款）。 */
    private var clientSeq = 1L
    private var loopsJob: Job? = null
    private var guestQueue: List<Song> = emptyList()

    private fun text(resId: Int, fallback: String, vararg args: Any): String =
        AppStrings.getOrFallback(resId, fallback, *args)

    private fun failText(e: Exception): String =
        if (e is ApiException) apiErrorText(e)
        else text(R.string.lt_failed_reason, "一起听失败：%1\$s", e.message ?: "")

    fun create() {
        val uid = myUid() ?: run {
            showMessage(text(R.string.msg_login_netease_first, "请先登录 NeteaseMusic")); return
        }
        if (_state.value.inRoom || _state.value.busy) return
        _state.value = _state.value.copy(busy = true)
        scope.launch {
            try {
                val roomId = api.listenTogetherCreate()
                _state.value = UiState(inRoom = true, isHost = true, roomId = roomId, inviterId = uid)
                showMessage(text(R.string.lt_room_created, "一起听房间已创建"))
                startLoops()
            } catch (e: Exception) {
                _state.value = UiState()
                showMessage(failText(e))
            }
        }
    }

    fun join(roomInput: String, inviterInput: String) {
        if (myUid() == null) {
            showMessage(text(R.string.msg_login_netease_first, "请先登录 NeteaseMusic")); return
        }
        if (_state.value.inRoom || _state.value.busy) return
        val parsed = parseLtInvite(roomInput)
        val roomId = parsed?.first ?: roomInput.trim()
        val inviterId = parsed?.second ?: inviterInput.trim().toLongOrNull()
        if (roomId.isBlank() || inviterId == null || inviterId <= 0) {
            showMessage(text(R.string.lt_invite_incomplete, "邀请信息不完整：需要房间码和邀请人 ID")); return
        }
        _state.value = _state.value.copy(busy = true)
        scope.launch {
            try {
                api.listenTogetherAccept(roomId, inviterId)
                _state.value = UiState(inRoom = true, isHost = false, roomId = roomId, inviterId = inviterId)
                showMessage(text(R.string.lt_room_joined, "已加入一起听"))
                refreshGuestPlaylist()
                pollGuestOnce()
                startLoops()
            } catch (e: Exception) {
                _state.value = UiState()
                showMessage(failText(e))
            }
        }
    }

    /** 退出（访客）/ 结束（房主）：本地先脱离，end/v2 失败如实上报。 */
    fun leave() {
        val s = _state.value
        if (!s.inRoom) return
        stopLoops()
        _state.value = UiState()
        guestQueue = emptyList()
        scope.launch {
            try {
                if (!api.listenTogetherEnd(s.roomId)) {
                    showMessage(text(R.string.lt_end_unconfirmed, "结束房间未获服务端确认，房间可能仍在"))
                }
            } catch (e: Exception) {
                showMessage(failText(e))
            }
        }
    }

    fun release() {
        stopLoops()
    }

    private fun startLoops() {
        stopLoops()
        val s = _state.value
        if (!s.inRoom) return
        loopsJob = scope.launch {
            launch { statusLoop() }
            if (s.isHost) launch { hostLoop(s.roomId) } else launch { guestLoop(s.roomId) }
        }
    }

    private fun stopLoops() {
        loopsJob?.cancel()
        loopsJob = null
    }

    private fun dissolve() {
        stopLoops()
        _state.value = UiState()
        guestQueue = emptyList()
        showMessage(text(R.string.lt_room_ended, "一起听已结束"))
    }

    /** 在房巡查（双方）：只有服务端明确回「不在房」才解散。 */
    private suspend fun statusLoop() {
        while (true) {
            delay(15_000)
            val st = runCatching { api.listenTogetherStatus() }.getOrNull() ?: continue
            if (!st.inRoom) {
                dissolve()
                return
            }
            val cur = _state.value
            if (cur.inRoom && st.users.isNotEmpty()) {
                _state.value = cur.copy(users = st.users)
            }
        }
    }

    private fun hostSnapshot(): LtHostSnapshot {
        val st = player.state.value
        val song = st.queue.getOrNull(st.index)
        return if (song != null && song.source == MusicSource.NETEASE) {
            LtHostSnapshot(
                songId = song.id,
                playing = st.isPlaying,
                positionMs = player.currentPosition(),
                queueIds = st.queue.filter { it.source == MusicSource.NETEASE }.map { it.id },
            )
        } else {
            LtHostSnapshot(songId = -1, playing = false, positionMs = 0, queueIds = emptyList())
        }
    }

    private suspend fun hostLoop(roomId: String) {
        var prev: LtHostSnapshot? = null
        var prevAtMs = 0L
        var lastHeartbeatAtMs = 0L
        while (true) {
            val nowMs = System.currentTimeMillis()
            val snap = hostSnapshot()
            val actions = decideHostPublish(prev, snap, prevAtMs, nowMs, lastHeartbeatAtMs)
            for (action in actions) {
                val ok = runCatching {
                    when (action) {
                        is LtHostAction.PlayCommand -> api.listenTogetherPlayCommand(
                            roomId, action.commandType, action.playing, action.progressMs,
                            action.formerSongId, action.targetSongId, clientSeq++,
                        )
                        is LtHostAction.SyncList -> api.listenTogetherSyncList(
                            roomId, myUid() ?: 0L, clientSeq++, action.displayIds,
                        )
                        is LtHostAction.Heartbeat -> api.listenTogetherHeartbeat(
                            roomId, action.songId, action.playing, action.progressMs,
                        )
                    }
                }.isSuccess
                if (ok && action is LtHostAction.Heartbeat) lastHeartbeatAtMs = nowMs
            }
            prev = snap
            prevAtMs = nowMs
            delay(1_000)
        }
    }

    private suspend fun guestLoop(roomId: String) {
        var tick = 0
        while (true) {
            delay(3_000)
            pollGuestOnce()
            if (++tick % 5 == 0) refreshGuestPlaylist()
        }
    }

    private suspend fun pollGuestOnce() {
        val s = _state.value
        if (!s.inRoom || s.isHost) return
        val fetchedAt = System.currentTimeMillis()
        val check = runCatching { api.listenTogetherRoomCheck(s.roomId) }.getOrNull() ?: return
        if (check.users.isNotEmpty()) {
            _state.value = _state.value.copy(users = check.users)
        }
        val playState = check.playState ?: return
        val local = player.state.value
        val localSong = local.queue.getOrNull(local.index)
        val actions = decideGuestFollow(
            remote = LtRemoteState(playState, fetchedAt),
            localSongId = localSong?.id,
            localPlaying = local.isPlaying,
            localPositionMs = player.currentPosition(),
            nowMs = System.currentTimeMillis(),
        )
        for (action in actions) applyFollow(action)
    }

    private fun applyFollow(action: LtFollowAction) {
        // 已退出/散房后，在途轮询的动作一律作废，不能再动播放器。
        if (!_state.value.inRoom) return
        when (action) {
            is LtFollowAction.SwitchSong -> {
                val idx = guestQueue.indexOfFirst { it.id == action.songId }
                if (idx >= 0) {
                    val song = guestQueue[idx]
                    _state.value = _state.value.copy(roomSongName = song.name)
                    playSongs(guestQueue, idx)
                    settleAfterSwitch(action)
                } else {
                    scope.launch {
                        val songs = runCatching { api.songDetail(listOf(action.songId)) }.getOrDefault(emptyList())
                        val song = songs.firstOrNull() ?: return@launch
                        _state.value = _state.value.copy(roomSongName = song.name)
                        playSongs(listOf(song), 0)
                        settleAfterSwitch(action)
                    }
                }
            }
            is LtFollowAction.SeekTo -> player.seekTo(action.positionMs)
            is LtFollowAction.SetPlaying -> {
                if (player.state.value.isPlaying != action.playing) player.toggle()
            }
        }
    }

    /** 切歌后等新歌起播再对位置/播放态；后续轮询会继续纠偏（容差 2.5 秒）。 */
    private fun settleAfterSwitch(action: LtFollowAction.SwitchSong) {
        scope.launch {
            delay(800)
            if (!_state.value.inRoom) return@launch
            player.seekTo(action.positionMs + if (action.playing) 800 else 0)
            if (!action.playing && player.state.value.isPlaying) player.toggle()
        }
    }

    private suspend fun refreshGuestPlaylist() {
        val s = _state.value
        if (!s.inRoom || s.isHost) return
        val ids = runCatching { api.listenTogetherSyncPlaylist(s.roomId) }.getOrNull() ?: return
        if (ids.isEmpty() || ids == guestQueue.map { it.id }) return
        val songs = runCatching { api.songDetail(ids) }.getOrDefault(emptyList())
        if (songs.isEmpty()) return
        val byId = songs.associateBy { it.id }
        guestQueue = ids.mapNotNull { byId[it] }
    }
}
