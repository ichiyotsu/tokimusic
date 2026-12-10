package com.tokimusic.desktop.player

import androidx.compose.ui.graphics.Color
import java.util.Calendar

/**
 * 回顾歌单的纯函数层（Android player/Retrospective.kt 移植，0148 任务 3 ④；
 * 与听歌统计共用 [PlayEventLog] 的同一批播放事件 + 月度聚合，不另建
 * 统计系统——与 Android 同一口径）：
 *
 * - 月份键 monthKey = year*12 + (month-1)，单调递增、可排序。
 * - 回顾只做到「过去月份」：当前月还在进行中，不生成。
 * - 生成门槛：当月不同歌曲 ≥ [MIN_DISTINCT_SONGS] 首；每月取播放次数
 *   top [TOP_LIMIT]（并列时听得久的靠前）。
 * - 虚拟歌单 id：-(100 + monthKey)，与既有虚拟 id（-1..-4）、本地源
 *   歌单（-7/-8）、QQ 负 id 段（≤ -1_000_000）都不冲突。
 * - 封面：按年月种子从同类色家族里选 3 色渐变 + "OCT'26" 大字，
 *   深/浅两套色按主题选（生成封面，不用图片）。
 */
object Retrospective {
    const val TOP_LIMIT = 40
    const val MIN_DISTINCT_SONGS = 10
    const val ID_BASE = 100L

    /** 一首歌在某段时期的播放聚合（次数 + 累计秒数）。 */
    data class PlayCount(val songId: Long, val source: String, val plays: Int, val seconds: Long)

    fun monthKey(timeMs: Long): Int = retrospectiveMonthKey(timeMs)

    fun yearOf(monthKey: Int): Int = monthKey / 12

    /** 1–12。 */
    fun monthOf(monthKey: Int): Int = monthKey % 12 + 1

    /** 卡面文案，如 2026 年 10 月 → "10'26"。 */
    fun monthLabel(monthKey: Int): String = "${monthOf(monthKey)}'${(yearOf(monthKey) % 100).toString().padStart(2, '0')}"

    fun playlistId(monthKey: Int): Long = -(ID_BASE + monthKey)
    fun monthKeyOfPlaylist(id: Long): Int? {
        if (id >= -ID_BASE) return null
        val key = (-id - ID_BASE).toInt()
        return if (key in 2000 * 12..2100 * 12) key else null
    }

    /** 全部事件按歌聚合排序（回顾与统计共用的计数口径）。 */
    fun topSongs(events: List<PlayEvent>, limit: Int): List<PlayCount> {
        val agg = HashMap<Pair<Long, String>, PlayCount>()
        for (e in events) {
            val key = e.songId to e.source
            val cur = agg[key]
            agg[key] = if (cur == null) {
                PlayCount(e.songId, e.source, 1, e.playedSeconds)
            } else {
                cur.copy(plays = cur.plays + 1, seconds = cur.seconds + e.playedSeconds)
            }
        }
        return agg.values
            .sortedWith(compareByDescending<PlayCount> { it.plays }.thenByDescending { it.seconds })
            .take(limit)
    }

    /**
     * 原始事件 + 已瘦身的月度聚合合并后的「有足够数据的过去月份 →
     * 该月 top 歌」（月份倒序，最新在前）。不变量：一条事件要么还在
     * 原始表、要么已进聚合表，永不同时存在，合并不会重复计数。
     */
    fun monthlyTopMerged(
        events: List<PlayEvent>,
        songAggregates: List<MonthlySongAgg>,
        nowMs: Long,
        limit: Int = TOP_LIMIT,
    ): List<Pair<Int, List<PlayCount>>> {
        val current = monthKey(nowMs)
        val merged = HashMap<Int, HashMap<Pair<Long, String>, PlayCount>>()
        fun add(monthKey: Int, pc: PlayCount) {
            if (monthKey >= current) return
            val bySong = merged.getOrPut(monthKey) { HashMap() }
            val key = pc.songId to pc.source
            val cur = bySong[key]
            bySong[key] = if (cur == null) pc else cur.copy(plays = cur.plays + pc.plays, seconds = cur.seconds + pc.seconds)
        }
        for ((key, monthEvents) in events.groupBy { monthKey(it.playedAtMs) }) {
            topSongs(monthEvents, Int.MAX_VALUE).forEach { add(key, it) }
        }
        for (agg in songAggregates) {
            add(agg.monthKey, PlayCount(agg.songId, agg.source, agg.plays, agg.seconds))
        }
        return merged.mapNotNull { (key, bySong) ->
            if (bySong.size < MIN_DISTINCT_SONGS) return@mapNotNull null
            val top = bySong.values
                .sortedWith(compareByDescending<PlayCount> { it.plays }.thenByDescending { it.seconds })
                .take(limit)
            key to top
        }.sortedByDescending { it.first }
    }

    /**
     * 单月 top 歌曲（原始事件 + 月度聚合合并计数，不设 ≥10 门槛、不排除
     * 目标月——调用方给哪个月就数哪个月）。分桶性质：事件按 playedAtMs
     * 的 monthKey 分桶，派生结果对过去月份恒定（回顾冻结、统计单月
     * 口径都靠这条性质）。
     */
    fun monthTopCounts(
        events: List<PlayEvent>,
        songAggregates: List<MonthlySongAgg>,
        targetMonthKey: Int,
        limit: Int = TOP_LIMIT,
    ): List<PlayCount> {
        val bySong = HashMap<Pair<Long, String>, PlayCount>()
        fun add(pc: PlayCount) {
            val key = pc.songId to pc.source
            val cur = bySong[key]
            bySong[key] = if (cur == null) pc else cur.copy(plays = cur.plays + pc.plays, seconds = cur.seconds + pc.seconds)
        }
        topSongs(events.filter { monthKey(it.playedAtMs) == targetMonthKey }, Int.MAX_VALUE).forEach { add(it) }
        for (agg in songAggregates) {
            if (agg.monthKey == targetMonthKey) {
                add(PlayCount(agg.songId, agg.source, agg.plays, agg.seconds))
            }
        }
        return bySong.values
            .sortedWith(compareByDescending<PlayCount> { it.plays }.thenByDescending { it.seconds })
            .take(limit)
    }

    /**
     * 任意时间区间的 top 歌曲：原始事件（区间内逐条计）+ 月度聚合
     * （整月完全落在区间内才并入——日级数据只存在于当前月的原始事件
     * 里，过去月份只有月度聚合；区间按自然日/月/年对齐时月份要么全含
     * 要么不含）。
     */
    fun topSongsInRange(
        events: List<PlayEvent>,
        songAggregates: List<MonthlySongAgg>,
        startMs: Long,
        endMs: Long,
        limit: Int = 5,
    ): List<PlayCount> {
        if (endMs <= startMs || limit <= 0) return emptyList()
        val bySong = HashMap<Pair<Long, String>, PlayCount>()
        fun add(pc: PlayCount) {
            val key = pc.songId to pc.source
            val cur = bySong[key]
            bySong[key] = if (cur == null) pc else cur.copy(plays = cur.plays + pc.plays, seconds = cur.seconds + pc.seconds)
        }
        topSongs(events.filter { it.playedAtMs in startMs until endMs }, Int.MAX_VALUE).forEach { add(it) }
        for (agg in songAggregates) {
            val monthStart = monthStartMs(agg.monthKey)
            val monthEnd = monthStartMs(agg.monthKey + 1)
            if (monthStart >= startMs && monthEnd <= endMs) {
                add(PlayCount(agg.songId, agg.source, agg.plays, agg.seconds))
            }
        }
        return bySong.values
            .sortedWith(compareByDescending<PlayCount> { it.plays }.thenByDescending { it.seconds })
            .take(limit)
    }

    /** monthKey 对应月份第一天的本地零点毫秒（纯函数）。 */
    fun monthStartMs(monthKey: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(yearOf(monthKey), monthOf(monthKey) - 1, 1, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // ---- 生成封面（Android 0125 第 6 项口径）----
    // 回顾歌单卡的封面不用图片：按年月种子从同类色（相邻色相）家族里
    // 选一组 3 色做渐变，同月永远同组；深/浅两套色按主题选，两套都
    // 压在中低明度上，保证白色粗体字可读。

    private val MONTH_ABBR: List<String> = listOf(
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
    )

    fun monthAbbr(monthKey: Int): String = MONTH_ABBR[monthOf(monthKey) - 1]

    /** 封面大字，如 2026 年 10 月 → "OCT'26"。 */
    fun coverTitle(monthKey: Int): String =
        "${monthAbbr(monthKey)}'${(yearOf(monthKey) % 100).toString().padStart(2, '0')}"

    /** 封面副标，如「回顾 · 10月」。 */
    fun coverSubtitle(monthKey: Int): String = "回顾 · ${monthOf(monthKey)}月"

    /** 深色主题的封面色族（每族 3 色为同色相的浅→深）。 */
    val COVER_FAMILIES_DARK: List<List<Color>> = listOf(
        listOf(Color(0xFF55839B), Color(0xFF33566B), Color(0xFF16242F)), // 青蓝
        listOf(Color(0xFF6E4FA8), Color(0xFF472A73), Color(0xFF221238)), // 紫
        listOf(Color(0xFF5B6FC0), Color(0xFF3A4890), Color(0xFF1D2447)), // 靛蓝
        listOf(Color(0xFF4E8A6A), Color(0xFF2F5D45), Color(0xFF152B20)), // 深绿
        listOf(Color(0xFFA04E68), Color(0xFF6E3049), Color(0xFF33161F)), // 酒红玫瑰
        listOf(Color(0xFF96703E), Color(0xFF6B4E24), Color(0xFF2F2110)), // 琥珀铜
        listOf(Color(0xFF4E7E8C), Color(0xFF2E5563), Color(0xFF14262D)), // 石板青
        listOf(Color(0xFF8A5580), Color(0xFF5D3560), Color(0xFF2A1730)), // 梅紫
    )

    /** 浅色主题的封面色族（同色相、整体更亮，但仍压住明度保证白字可读）。与深色版同序同色相。 */
    val COVER_FAMILIES_LIGHT: List<List<Color>> = listOf(
        listOf(Color(0xFF6FA3BC), Color(0xFF4A7E99), Color(0xFF2E5A73)), // 青蓝
        listOf(Color(0xFF8B6CC4), Color(0xFF65449E), Color(0xFF422A6E)), // 紫
        listOf(Color(0xFF7C8CD4), Color(0xFF5565B4), Color(0xFF35448A)), // 靛蓝
        listOf(Color(0xFF6BAE87), Color(0xFF478A64), Color(0xFF2A5C40)), // 绿
        listOf(Color(0xFFC0738D), Color(0xFF9C4E6B), Color(0xFF6E3049)), // 玫瑰
        listOf(Color(0xFFC09A5E), Color(0xFF9C7739), Color(0xFF75552B)), // 琥珀
        listOf(Color(0xFF71A3B3), Color(0xFF4C7E90), Color(0xFF2E5563)), // 石板青
        listOf(Color(0xFFAC7CA6), Color(0xFF84548A), Color(0xFF5D3560)), // 梅紫
    )

    /**
     * 某月的生成封面 3 色（确定性：同月同族；按主题在深/浅两套里选）。
     * 家族下标哈希口径与 Android 一致。
     */
    fun coverColors(monthKey: Int, darkTheme: Boolean): List<Color> {
        val families = if (darkTheme) COVER_FAMILIES_DARK else COVER_FAMILIES_LIGHT
        val idx = ((monthKey * 31 + 7) % families.size + families.size) % families.size
        return families[idx]
    }
}
