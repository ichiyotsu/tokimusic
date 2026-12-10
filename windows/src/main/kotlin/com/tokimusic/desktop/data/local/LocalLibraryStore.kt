package com.tokimusic.desktop.data.local

import com.tokimusic.desktop.data.Artist
import com.tokimusic.desktop.data.MusicSource
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.data.localSongId
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 已导入本地文件的一条登记（桌面版；Android LocalTrack 的路径形态）：
 * 桌面没有 MediaStore/SAF，登记的身份就是文件的绝对路径；标题/歌手/
 * 专辑来自文件标签（[AudioTags]），封面导入时从嵌入图提取落盘，
 * 歌词（内嵌 USLT/LYRICS 或旁挂 .lrc）随登记存文本。
 */
data class LocalTrack(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    /** mp3 / flac / wav / ogg / m4a / aac。 */
    val format: String,
    /** 提取落盘的封面绝对路径；没有为空串。 */
    val coverPath: String = "",
    /** 内嵌/旁挂歌词原文（多为 LRC 文本）；没有为空串。 */
    val lyrics: String = "",
)

/**
 * 本地音乐库登记表（桌面版）：数据目录里的 JSON 文件，条目按绝对
 * 路径去重，putAll 增量合并（重扫不冲已有条目）。导入写入、资料库
 * 「本地」分区展示、本地歌词查询三处共用。
 */
class LocalLibraryStore(
    private val file: File = File(
        System.getProperty("user.home"), ".tokimusic-desktop/local-library.json",
    ),
) {
    @Synchronized
    fun all(): List<LocalTrack> {
        val raw = runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val path = o.optString("path", "")
                if (path.isBlank()) return@mapNotNull null
                LocalTrack(
                    path = path,
                    title = o.optString("title", ""),
                    artist = o.optString("artist", ""),
                    album = o.optString("album", ""),
                    durationMs = o.optLong("durationMs", 0),
                    format = o.optString("format", ""),
                    coverPath = o.optString("coverPath", ""),
                    lyrics = o.optString("lyrics", ""),
                )
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun putAll(tracks: List<LocalTrack>) {
        if (tracks.isEmpty()) return
        val byPath = LinkedHashMap<String, LocalTrack>()
        for (t in all()) byPath[t.path] = t
        for (t in tracks) byPath[t.path] = t
        save(byPath.values.toList())
    }

    @Synchronized
    fun remove(path: String) {
        save(all().filterNot { it.path == path })
    }

    private fun save(tracks: List<LocalTrack>) {
        val arr = JSONArray()
        for (t in tracks) {
            arr.put(
                JSONObject()
                    .put("path", t.path)
                    .put("title", t.title)
                    .put("artist", t.artist)
                    .put("album", t.album)
                    .put("durationMs", t.durationMs)
                    .put("format", t.format)
                    .put("coverPath", t.coverPath)
                    .put("lyrics", t.lyrics),
            )
        }
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(arr.toString())
        }
    }

    /** 登记条目 → 可播放的本地 Song（sourceId = 绝对路径，播放解析直接给 file: URI）。 */
    fun toSong(track: LocalTrack): Song = Song(
        id = localSongId(track.path),
        name = track.title.ifBlank { File(track.path).nameWithoutExtension.ifBlank { "未知歌曲" } },
        artists = track.artist.split(" / ").filter { it.isNotBlank() }.map { Artist(0, it) },
        albumName = track.album,
        picUrl = if (track.coverPath.isNotBlank()) File(track.coverPath).toURI().toString() else "",
        durationMs = track.durationMs,
        source = MusicSource.LOCAL,
        sourceId = track.path,
    )

    /** 全部本地歌曲（按标题排序，与 Android MediaStore 扫描的 TITLE 序同口径）。 */
    fun songs(): List<Song> = all().map { toSong(it) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /** 本地歌的歌词（登记时存下的内嵌/旁挂歌词）；没有返回 null。 */
    fun lyricsFor(song: Song): String? {
        if (song.source != MusicSource.LOCAL) return null
        return all().firstOrNull { it.path == song.sourceId }?.lyrics?.takeIf { it.isNotBlank() }
    }

    /** 封面落盘目录（数据目录下 local-covers/）。 */
    fun coverDir(): File = File(file.parentFile, "local-covers")
}
