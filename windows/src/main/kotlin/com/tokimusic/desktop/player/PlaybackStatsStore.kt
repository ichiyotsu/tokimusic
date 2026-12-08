package com.tokimusic.desktop.player

import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * 本地累计真实播放时长，按天分桶（Android player/PlaybackStatsStore.kt
 * 逐字移植；SharedPreferences 换成桌面数据目录里的 JSON 文件，键形
 * "day:yyyy-MM-dd" 不变）。网易云没有按天/月/年的听歌时长接口，
 * 分期时长只能来自这里；只从功能上线起累计，删数据目录后归零。
 */
class PlaybackStatsStore(
    private val file: File = File(
        System.getProperty("user.home"), ".tokimusic-desktop/playback-stats.json",
    ),
) {
    @Synchronized
    private fun load(): JSONObject {
        val raw = runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("")
        if (raw.isBlank()) return JSONObject()
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    @Synchronized
    private fun save(o: JSONObject) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(o.toString())
        }
    }

    /** Adds [ms] of real playback to the given day's bucket (default today). */
    @Synchronized
    fun addPlayed(ms: Long, date: LocalDate = LocalDate.now()) {
        if (ms <= 0) return
        val o = load()
        val key = keyFor(date)
        o.put(key, o.optLong(key, 0L) + ms)
        save(o)
    }

    fun dayMillis(date: LocalDate): Long = load().optLong(keyFor(date), 0L)

    fun monthMillis(year: Int, month: Int): Long {
        val days = LocalDate.of(year, month, 1).lengthOfMonth()
        var total = 0L
        for (d in 1..days) total += dayMillis(LocalDate.of(year, month, d))
        return total
    }

    /** Days in the month that have data, newest first. */
    fun monthDays(year: Int, month: Int): List<Pair<LocalDate, Long>> {
        val days = LocalDate.of(year, month, 1).lengthOfMonth()
        return (1..days).map { LocalDate.of(year, month, it) }
            .map { it to dayMillis(it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.first }
    }

    fun yearMillis(year: Int): Long = (1..12).sumOf { monthMillis(year, it) }

    /** 全部累计播放毫秒——扫全部 "day:" 键求和。 */
    fun totalMillis(): Long {
        val o = load()
        var total = 0L
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.startsWith("day:")) total += o.optLong(k, 0L)
        }
        return total
    }

    /** 全部累计播放分钟（totalMillis 的分钟数，向下取整）。 */
    fun totalMinutes(): Long = totalMillis() / 60_000L

    /** Months in the year that have data, newest first. */
    fun yearMonths(year: Int): List<Pair<Int, Long>> =
        (1..12).map { it to monthMillis(year, it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.first }

    private fun keyFor(date: LocalDate): String = "day:$date"
}
