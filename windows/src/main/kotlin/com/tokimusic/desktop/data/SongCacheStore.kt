package com.tokimusic.desktop.data

import org.json.JSONObject
import java.io.File

/**
 * 歌曲元数据本地缓存（Android data/SongCacheStore.kt 的桌面最小版）：
 * 播放过的歌曲在 finishPlayEvent 时登记进来，资料库「歌曲」（本地
 * 最近播放）据此把 PlayEventLog 的事件解析回 Song——缓存缺失的网易云
 * 歌再走 songDetail 兜底（与 Android resolveLocalRecent 同口径）。
 * 存储 = 数据目录里的 JSON 文件，键 "SOURCE:id"。
 */
class SongCacheStore(
    private val file: File = File(
        System.getProperty("user.home"), ".tokimusic-desktop/song-cache.json",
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

    private fun key(source: String, id: Long): String = "$source:$id"

    private fun songToJson(song: Song): JSONObject {
        val artists = org.json.JSONArray()
        for (a in song.artists) {
            artists.put(
                JSONObject()
                    .put("id", a.id)
                    .put("name", a.name)
                    .put("picUrl", a.picUrl),
            )
        }
        return JSONObject()
            .put("id", song.id)
            .put("name", song.name)
            .put("artists", artists)
            .put("albumName", song.albumName)
            .put("picUrl", song.picUrl)
            .put("durationMs", song.durationMs)
            .put("fee", song.fee)
            .put("publishTime", song.publishTime)
            // 0148：源字段落盘——QQ/本地歌的 sourceId（mid/路径）丢了就
            // 无法再播，最近播放/回顾解析必须靠它还原。
            .put("source", song.source.name)
            .put("sourceId", song.sourceId)
            .put("mediaMid", song.mediaMid)
    }

    private fun songFromJson(o: JSONObject): Song {
        val arr = o.optJSONArray("artists") ?: org.json.JSONArray()
        val artists = (0 until arr.length()).map { i ->
            val a = arr.getJSONObject(i)
            Artist(
                id = a.optLong("id"),
                name = a.optString("name"),
                picUrl = a.optString("picUrl"),
            )
        }
        return Song(
            id = o.optLong("id"),
            name = o.optString("name"),
            artists = artists,
            albumName = o.optString("albumName"),
            picUrl = o.optString("picUrl"),
            durationMs = o.optLong("durationMs"),
            fee = o.optInt("fee"),
            publishTime = o.optLong("publishTime"),
            source = runCatching { MusicSource.valueOf(o.optString("source", "NETEASE")) }
                .getOrDefault(MusicSource.NETEASE),
            sourceId = o.optString("sourceId"),
            mediaMid = o.optString("mediaMid"),
        )
    }

    @Synchronized
    fun put(song: Song, source: String = song.source.name) {
        val o = load()
        o.put(key(source, song.id), songToJson(song))
        save(o)
    }

    @Synchronized
    fun get(source: String, id: Long): Song? {
        val o = load()
        val entry = o.optJSONObject(key(source, id)) ?: return null
        return runCatching { songFromJson(entry) }.getOrNull()
    }

    @Synchronized
    fun all(): Map<Pair<String, Long>, Song> {
        val o = load()
        val out = LinkedHashMap<Pair<String, Long>, Song>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val sep = k.lastIndexOf(':')
            if (sep <= 0) continue
            val id = k.substring(sep + 1).toLongOrNull() ?: continue
            val entry = o.optJSONObject(k) ?: continue
            runCatching { songFromJson(entry) }.getOrNull()?.let { out[k.substring(0, sep) to id] = it }
        }
        return out
    }
}
