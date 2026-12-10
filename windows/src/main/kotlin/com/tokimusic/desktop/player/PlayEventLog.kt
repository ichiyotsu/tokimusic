package com.tokimusic.desktop.player

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 一次播放事件（Android player/PlayEventLog.kt 同形）：一首歌从开始播
 * 到切走 / 播完时落一条，playedSeconds 是这首歌累计的真实播放秒数
 * （暂停不计，与听歌时长统计同一累计口径）。artistNames 是全部歌手名。
 */
data class PlayEvent(
    val songId: Long,
    val source: String,
    val artistNames: List<String>,
    val playedSeconds: Long,
    val playedAtMs: Long,
)

/**
 * 最近播放去重（Android 0124 第 22 项，纯函数逐字移植）：输入按
 * played_at 倒序，按（source, songId）去重保留第一次出现（= 最近
 * 一次播放），截到 [limit] 条。资料库「歌曲」只读本机记录，不读云端。
 */
fun recentDistinct(events: List<PlayEvent>, limit: Int): List<PlayEvent> {
    if (limit <= 0) return emptyList()
    val seen = HashSet<Pair<String, Long>>()
    val out = ArrayList<PlayEvent>()
    for (event in events) {
        if (seen.add(event.source to event.songId)) {
            out += event
            if (out.size >= limit) break
        }
    }
    return out
}

/**
 * 播放事件本地记录（桌面版）：Android 用 SQLite（play_events 表 +
 * 月度聚合瘦身），桌面用数据目录里的 JSON 文件存原始事件数组，
 * 上限同 Android 的 MAX_RAW_EVENTS = 20,000（超出丢最旧）。
 * 月度聚合 / 回顾不在桌面现状范围内，随回顾批次再补（见 0141
 * NOTES 的数据层缺口清单）——原始事件先如实落盘，不丢数据。
 */
class PlayEventLog(
    private val file: File = File(
        System.getProperty("user.home"), ".tokimusic-desktop/play-events.json",
    ),
) {
    @Synchronized
    private fun loadAll(): MutableList<PlayEvent> {
        val raw = runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("")
        if (raw.isBlank()) return mutableListOf()
        return runCatching {
            val arr = JSONArray(raw)
            val out = ArrayList<PlayEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val artists = o.optJSONArray("artists") ?: JSONArray()
                out += PlayEvent(
                    songId = o.optLong("songId"),
                    source = o.optString("source"),
                    artistNames = (0 until artists.length()).map { artists.optString(it) },
                    playedSeconds = o.optLong("playedSeconds"),
                    playedAtMs = o.optLong("playedAtMs"),
                )
            }
            out
        }.getOrDefault(mutableListOf())
    }

    @Synchronized
    private fun saveAll(events: List<PlayEvent>) {
        val arr = JSONArray()
        for (e in events) {
            val artists = JSONArray()
            e.artistNames.forEach { artists.put(it) }
            arr.put(
                JSONObject()
                    .put("songId", e.songId)
                    .put("source", e.source)
                    .put("artists", artists)
                    .put("playedSeconds", e.playedSeconds)
                    .put("playedAtMs", e.playedAtMs),
            )
        }
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(arr.toString())
        }
    }

    @Synchronized
    fun insert(event: PlayEvent) {
        val events = loadAll()
        events += event
        // 与 Android 同上限：原始事件最多 20,000 条，超出丢最旧。
        val trimmed = if (events.size > MAX_RAW_EVENTS) {
            events.subList(events.size - MAX_RAW_EVENTS, events.size).toList()
        } else {
            events
        }
        saveAll(trimmed)
    }

    /** 最近 [limit] 条事件（按 played_at 倒序）。 */
    @Synchronized
    fun recentEvents(limit: Int = 5000): List<PlayEvent> =
        loadAll().sortedByDescending { it.playedAtMs }.take(limit)

    // ---- 月度聚合（0148 任务 3 ④：Android PlayEventLog 瘦身口径移植）----
    // 不变量（与 Android 相同）：一条事件要么还在原始表、要么已进聚合
    // 表，永不同时存在。聚合存独立 JSON 文件（歌曲 + 歌手两张表）。

    private val aggFile: File = File(file.parentFile, "monthly-agg.json")

    @Synchronized
    fun monthlySongAggregates(): List<MonthlySongAgg> {
        val o = loadAgg()
        val arr = o.optJSONArray("songs") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val a = arr.getJSONObject(i)
            MonthlySongAgg(a.optInt("monthKey"), a.optLong("songId"), a.optString("source"), a.optInt("plays"), a.optLong("seconds"))
        }
    }

    @Synchronized
    fun monthlyArtistAggregates(): List<MonthlyArtistAgg> {
        val o = loadAgg()
        val arr = o.optJSONArray("artists") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val a = arr.getJSONObject(i)
            MonthlyArtistAgg(a.optInt("monthKey"), a.optString("artistName"), a.optLong("seconds"))
        }
    }

    private fun loadAgg(): JSONObject {
        val raw = runCatching { if (aggFile.exists()) aggFile.readText() else "" }.getOrDefault("")
        if (raw.isBlank()) return JSONObject()
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    private fun saveAgg(songs: List<MonthlySongAgg>, artists: List<MonthlyArtistAgg>) {
        val songArr = org.json.JSONArray()
        for (a in songs) {
            songArr.put(
                JSONObject().put("monthKey", a.monthKey).put("songId", a.songId)
                    .put("source", a.source).put("plays", a.plays).put("seconds", a.seconds),
            )
        }
        val artistArr = org.json.JSONArray()
        for (a in artists) {
            artistArr.put(
                JSONObject().put("monthKey", a.monthKey).put("artistName", a.artistName).put("seconds", a.seconds),
            )
        }
        runCatching {
            aggFile.parentFile?.mkdirs()
            aggFile.writeText(JSONObject().put("songs", songArr).put("artists", artistArr).toString())
        }
    }

    /**
     * 瘦身（Android compactIfDue 同口径）：距上次超过一周才跑；把当前月
     * 之前的原始事件汇总进月度聚合表并从原始表删除。返回是否真的跑了
     * （调用方据此更新 lastCompactMs）。
     */
    @Synchronized
    fun compactIfDue(nowMs: Long, lastCompactMs: Long): Boolean {
        if (nowMs - lastCompactMs < COMPACT_INTERVAL_MS) return false
        val cutoff = startOfCurrentMonthMs(nowMs)
        val events = loadAll()
        val (old, recent) = events.partition { it.playedAtMs < cutoff }
        if (old.isEmpty()) return true
        val (newSongs, newArtists) = aggregatePlayEvents(old)
        val songs = (monthlySongAggregates() + newSongs)
            .groupBy { Triple(it.monthKey, it.songId, it.source) }
            .map { (_, v) -> v.first().copy(plays = v.sumOf { it.plays }, seconds = v.sumOf { it.seconds }) }
        val artists = (monthlyArtistAggregates() + newArtists)
            .groupBy { it.monthKey to it.artistName }
            .map { (_, v) -> v.first().copy(seconds = v.sumOf { it.seconds }) }
        saveAgg(songs, artists)
        saveAll(recent)
        return true
    }

    companion object {
        const val MAX_RAW_EVENTS = 20_000
        const val SOURCE_NETEASE = "NETEASE"
        const val SOURCE_QQ = "QQ"
        const val SOURCE_YOUTUBEMUSIC = "YOUTUBEMUSIC"
        const val SOURCE_LOCAL = "LOCAL"
        const val COMPACT_INTERVAL_MS = 7L * 24 * 3600 * 1000
    }
}

/** 月度歌曲聚合行（Android MonthlySongAgg 同形）。 */
data class MonthlySongAgg(
    val monthKey: Int,
    val songId: Long,
    val source: String,
    val plays: Int,
    val seconds: Long,
)

/** 月度歌手聚合行（Android MonthlyArtistAgg 同形）。 */
data class MonthlyArtistAgg(
    val monthKey: Int,
    val artistName: String,
    val seconds: Long,
)

/** 一批事件 → 月度聚合（Android aggregatePlayEvents 逐字移植，纯函数）。 */
fun aggregatePlayEvents(events: List<PlayEvent>): Pair<List<MonthlySongAgg>, List<MonthlyArtistAgg>> {
    val songs = LinkedHashMap<Triple<Int, Long, String>, MonthlySongAgg>()
    val artists = LinkedHashMap<Pair<Int, String>, MonthlyArtistAgg>()
    for (e in events) {
        val mk = retrospectiveMonthKey(e.playedAtMs)
        val sKey = Triple(mk, e.songId, e.source)
        val cur = songs[sKey]
        songs[sKey] = if (cur == null) {
            MonthlySongAgg(mk, e.songId, e.source, 1, e.playedSeconds)
        } else {
            cur.copy(plays = cur.plays + 1, seconds = cur.seconds + e.playedSeconds)
        }
        for (name in e.artistNames) {
            val aKey = mk to name
            val aCur = artists[aKey]
            artists[aKey] = if (aCur == null) {
                MonthlyArtistAgg(mk, name, e.playedSeconds)
            } else {
                aCur.copy(seconds = aCur.seconds + e.playedSeconds)
            }
        }
    }
    return songs.values.toList() to artists.values.toList()
}

/** 当前月第一天的本地零点毫秒（Android startOfCurrentMonthMs 同口径）。 */
fun startOfCurrentMonthMs(nowMs: Long): Long {
    val cal = java.util.Calendar.getInstance()
    cal.timeInMillis = nowMs
    cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/** 月份键 monthKey = year*12 + (month-1)（Retrospective 同口径，聚合与回顾共用）。 */
fun retrospectiveMonthKey(timeMs: Long): Int {
    val cal = java.util.Calendar.getInstance()
    cal.timeInMillis = timeMs
    return cal.get(java.util.Calendar.YEAR) * 12 + cal.get(java.util.Calendar.MONTH)
}
