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

    companion object {
        const val MAX_RAW_EVENTS = 20_000
        const val SOURCE_NETEASE = "NETEASE"
    }
}
