package com.tokimusic.desktop.player

import org.json.JSONObject
import java.io.File
import java.util.Calendar

/**
 * 音乐等级机制（Android player/MusicLevel.kt 逐字移植，用户 2026-11-27
 * 定版数值）：等级 1–25；每听满 1 分钟 +1 分，整首听完 +2 分；每日上限
 * 135（分钟分与完成奖励共用）；累计门槛 cumulative(L) = 60 × L²
 * （Lv1 起点 0、Lv2 = 240、Lv25 = 37,500）。
 * 持久化由 SharedPreferences JSON 换成桌面数据目录里的 JSON 文件
 * （键名与 Android 同形：total/day/today/todayMinutes/todayCompletions/
 * lastGainMs），写入口仍是 AppState 的 finishPlayEvent（联合数据层）。
 */
object MusicLevel {
    const val MAX_LEVEL = 25
    const val DAILY_CAP = 135
    const val POINTS_PER_MINUTE = 1
    const val COMPLETION_BONUS = 2

    /** 到达等级 L 需要的累计积分。L ≥ 2 时 = 60 × L²；Lv1 起点 0。 */
    fun levelFloor(level: Int): Int {
        val l = level.coerceIn(1, MAX_LEVEL)
        return if (l <= 1) 0 else 60 * l * l
    }

    /** 下一级门槛；已满级返回 null。 */
    fun nextLevelFloor(level: Int): Int? {
        val l = level.coerceIn(1, MAX_LEVEL)
        return if (l >= MAX_LEVEL) null else levelFloor(l + 1)
    }

    /** 累计积分对应的当前等级（1–25）。 */
    fun levelForPoints(points: Int): Int {
        val p = points.coerceAtLeast(0)
        var level = 1
        while (level < MAX_LEVEL && p >= levelFloor(level + 1)) level++
        return level
    }

    /** 本级内进度（0–1）；满级恒 1。 */
    fun progressInLevel(points: Int): Float {
        val level = levelForPoints(points)
        val next = nextLevelFloor(level) ?: return 1f
        val floor = levelFloor(level)
        return ((points - floor).toFloat() / (next - floor).toFloat()).coerceIn(0f, 1f)
    }

    /** 一次播放事件的原始积分（未扣每日上限）。 */
    fun rawPoints(playedSeconds: Int, completed: Boolean): Int {
        val minutes = (playedSeconds.coerceAtLeast(0) / 60) * POINTS_PER_MINUTE
        return minutes + if (completed) COMPLETION_BONUS else 0
    }

    /** 是否算「整首听完」：实际播放达到时长的 90%。 */
    fun isCompleted(playedSeconds: Int, durationMs: Long): Boolean {
        if (durationMs <= 0L || playedSeconds <= 0) return false
        return playedSeconds.toLong() * 1000L >= durationMs * 9L / 10L
    }

    /** 每日上限钳制：今日已得 todayPoints 时，本次最多再加多少。 */
    fun cappedGain(rawGain: Int, todayPoints: Int): Int =
        rawGain.coerceAtMost((DAILY_CAP - todayPoints).coerceAtLeast(0)).coerceAtLeast(0)
}

/** 等级状态快照（UI 展示用；全部来自 [MusicLevel] 纯函数，不另算）。 */
data class MusicLevelSnapshot(
    val totalPoints: Int,
    val level: Int,
    val levelFloor: Int,
    val nextLevelFloor: Int?,
    val progress: Float,
    val todayPoints: Int,
    val todayMinutePoints: Int,
    val todayCompletions: Int,
    val dailyCap: Int,
) {
    val isMaxLevel: Boolean get() = nextLevelFloor == null
}

/**
 * 等级积分持久化（桌面版：~/.tokimusic-desktop/music-level.json，JSON
 * 形状与 Android SharedPreferences 里存的完全一致）。跨天由 [record]
 * 时按本地日期自动清零当日计数。
 */
class MusicLevelStore(
    private val file: File = File(
        System.getProperty("user.home"), ".tokimusic-desktop/music-level.json",
    ),
) {
    private data class State(
        val totalPoints: Int = 0,
        val dayKey: Int = 0,
        val todayPoints: Int = 0,
        val todayMinutePoints: Int = 0,
        val todayCompletions: Int = 0,
        val lastGainMs: Long = 0L,
    )

    private fun dayKeyOf(nowMs: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMs
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
    }

    @Synchronized
    private fun load(): State {
        val raw = runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("")
        if (raw.isBlank()) return State()
        return runCatching {
            val o = JSONObject(raw)
            State(
                totalPoints = o.optInt("total", 0),
                dayKey = o.optInt("day", 0),
                todayPoints = o.optInt("today", 0),
                todayMinutePoints = o.optInt("todayMinutes", 0),
                todayCompletions = o.optInt("todayCompletions", 0),
                lastGainMs = o.optLong("lastGainMs", 0L),
            )
        }.getOrDefault(State())
    }

    @Synchronized
    private fun save(state: State) {
        val o = JSONObject()
            .put("total", state.totalPoints)
            .put("day", state.dayKey)
            .put("today", state.todayPoints)
            .put("todayMinutes", state.todayMinutePoints)
            .put("todayCompletions", state.todayCompletions)
            .put("lastGainMs", state.lastGainMs)
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(o.toString())
        }
    }

    /**
     * 记一次播放事件的积分，返回本次实际入账（经每日上限钳制）。
     * 钳制时先记分钟分、再记完成奖励（与 Android 逐字一致）。
     */
    @Synchronized
    fun record(playedSeconds: Int, completed: Boolean, nowMs: Long): Int {
        val today = dayKeyOf(nowMs)
        var state = load()
        if (state.dayKey != today) {
            state = state.copy(dayKey = today, todayPoints = 0, todayMinutePoints = 0, todayCompletions = 0)
        }
        val minuteRaw = (playedSeconds.coerceAtLeast(0) / 60) * MusicLevel.POINTS_PER_MINUTE
        val minuteGain = MusicLevel.cappedGain(minuteRaw, state.todayPoints)
        val bonusGain = if (completed) {
            MusicLevel.cappedGain(MusicLevel.COMPLETION_BONUS, state.todayPoints + minuteGain)
        } else {
            0
        }
        val gained = minuteGain + bonusGain
        if (gained > 0 || state.dayKey == today) {
            save(
                state.copy(
                    totalPoints = state.totalPoints + gained,
                    todayPoints = state.todayPoints + gained,
                    todayMinutePoints = state.todayMinutePoints + minuteGain,
                    todayCompletions = state.todayCompletions + if (bonusGain > 0) 1 else 0,
                    lastGainMs = if (gained > 0) nowMs else state.lastGainMs,
                ),
            )
        }
        return gained
    }

    fun lastGainMs(): Long = load().lastGainMs

    /** 当前快照（跨天未记账时当日计数按 0 呈现，不写盘）。 */
    fun snapshot(nowMs: Long): MusicLevelSnapshot {
        val state = load()
        val sameDay = state.dayKey == dayKeyOf(nowMs)
        val total = state.totalPoints
        val level = MusicLevel.levelForPoints(total)
        return MusicLevelSnapshot(
            totalPoints = total,
            level = level,
            levelFloor = MusicLevel.levelFloor(level),
            nextLevelFloor = MusicLevel.nextLevelFloor(level),
            progress = MusicLevel.progressInLevel(total),
            todayPoints = if (sameDay) state.todayPoints else 0,
            todayMinutePoints = if (sameDay) state.todayMinutePoints else 0,
            todayCompletions = if (sameDay) state.todayCompletions else 0,
            dailyCap = MusicLevel.DAILY_CAP,
        )
    }
}

/** 积分数字千分位格式化（纯函数）：1234567 → "1,234,567"。 */
fun formatPointCount(points: Int): String {
    val raw = points.coerceAtLeast(0).toString()
    val sb = StringBuilder()
    for ((i, ch) in raw.withIndex()) {
        if (i > 0 && (raw.length - i) % 3 == 0) sb.append(',')
        sb.append(ch)
    }
    return sb.toString()
}

/** 等级详情页「达成条件 + 达成进度」的一行（Android 0124 第 15b 项）。 */
data class LevelEarningRow(
    val title: String,
    val description: String,
    val progressText: String,
    /** 今日进度（0–1），进度条填充用。 */
    val fraction: Float,
)

/** 达成条件行的文案（默认值简体中文，与 Android LevelEarningLabels 同值）。 */
data class LevelEarningLabels(
    val listenTitle: String = "听歌时长",
    val listenDesc: String = "每听满 1 分钟 +${MusicLevel.POINTS_PER_MINUTE} 分",
    val listenProgressTemplate: String = "今日已得 %1\$d 分",
    val completeTitle: String = "整首听完奖励",
    val completeDesc: String = "整首听完（播放达到 90%）+${MusicLevel.COMPLETION_BONUS} 分/首",
    val completeProgressTemplate: String = "今日已完成 %1\$d 首 · +%2\$d 分",
)

/** 由快照构建达成条件行（纯函数）。数字全走 [MusicLevel]。 */
fun levelEarningRows(snapshot: MusicLevelSnapshot, labels: LevelEarningLabels = LevelEarningLabels()): List<LevelEarningRow> {
    val bonusPoints = snapshot.todayPoints - snapshot.todayMinutePoints
    return listOf(
        LevelEarningRow(
            title = labels.listenTitle,
            description = labels.listenDesc,
            progressText = labels.listenProgressTemplate.format(snapshot.todayMinutePoints),
            fraction = (snapshot.todayMinutePoints.toFloat() / snapshot.dailyCap).coerceIn(0f, 1f),
        ),
        LevelEarningRow(
            title = labels.completeTitle,
            description = labels.completeDesc,
            progressText = labels.completeProgressTemplate.format(snapshot.todayCompletions, bonusPoints),
            fraction = (snapshot.todayPoints.toFloat() / snapshot.dailyCap).coerceIn(0f, 1f),
        ),
    )
}
