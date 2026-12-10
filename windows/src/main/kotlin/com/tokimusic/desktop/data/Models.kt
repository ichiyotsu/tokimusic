package com.tokimusic.desktop.data

/** Model subset for the Windows app (mirrors the Android model shapes). */

/**
 * 音乐来源（Android MusicSource 移植，0148 任务 3）：歌曲/歌单都带源；
 * Device（本地文件）是单独类别而非在线源。0141–0147 桌面只有网易云一源，
 * 模型没有源字段；0148 起补齐，与 Android 同一口径（QQ 的 id 用
 * [qqSongId] 合成 Long、真实 mid 存 sourceId）。
 */
enum class MusicSource { NETEASE, QQ, YOUTUBEMUSIC, LOCAL }

/**
 * QQ 歌的合成 Long id（Android qqSongId 逐字移植）：对 "qq:$songmid"
 * 的 UTF-8 字节做 FNV-1a 64。哈希铺满 Long 全域（符号不保证），身份
 * 口径是 (source, id) 对——缓存/事件/导航都按源区分，与 Android
 * 同一设计；真实 mid 保存在 [Song.sourceId]，播放/歌词/详情都按
 * mid 走。歌单 id 另走 [QqPlaylistIds] 的负数段编码。
 */
fun qqSongId(songmid: String): Long {
    var h = -3750763034362895579L // FNV-1a 64 offset basis (0xcbf29ce484222325)
    for (b in "qq:$songmid".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L // FNV-1a 64 prime
    }
    return h
}

/** YouTube Music 歌曲的稳定合成 id（Android ytSongId 逐字移植）：同族 FNV-1a 64，前缀 "yt:" 隔离命名空间；videoId 存 Song.sourceId。 */
fun ytSongId(videoId: String): Long {
    var h = -3750763034362895579L
    for (b in "yt:$videoId".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

/** 本地文件的合成 Long id（Android localSongId 逐字移植）：前缀 "local:" + 绝对路径。 */
fun localSongId(path: String): Long {
    var h = -3750763034362895579L
    for (b in "local:$path".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

/** QQ 歌手的稳定合成 id（Android qqArtistId 逐字移植）：前缀 "qqartist:" 隔离命名空间。 */
fun qqArtistId(singerMid: String): Long {
    var h = -3750763034362895579L
    for (b in "qqartist:$singerMid".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

data class Artist(
    val id: Long,
    val name: String,
    val picUrl: String = "",
    val briefDesc: String = "",
    val musicSize: Int = 0,
    val albumSize: Int = 0,
    val followed: Boolean = false,
    /** QQ 歌手 mid（Android Artist.mid 移植）；网易云歌手为空串。 */
    val mid: String = "",
)

data class Song(
    val id: Long,
    val name: String,
    val artists: List<Artist>,
    val albumName: String = "",
    val picUrl: String = "",
    val durationMs: Long = 0,
    val fee: Int = 0,
    /** Release time (epoch ms) from the source metadata; 0 when the source gives none — never invented. */
    val publishTime: Long = 0,
    /** 来源（Android Song.source 移植）；默认网易云，旧缓存无此字段按网易云读。 */
    val source: MusicSource = MusicSource.NETEASE,
    /** 源内原生 id（QQ songmid / 本地文件绝对路径 / YT videoId）；网易云为空。 */
    val sourceId: String = "",
    /** QQ GetVkey 的文件名依据（media_mid，与 songmid 不同——0147 结论）；其他源为空。 */
    val mediaMid: String = "",
) {
    val artistText: String get() = artists.joinToString(" / ") { it.name }
}

data class Album(
    val id: Long,
    val name: String,
    val coverUrl: String = "",
    val artistText: String = "",
    val trackCount: Int = 0,
    /** QQ 专辑 mid（Android Album.mid 移植）；网易云专辑为空串。 */
    val mid: String = "",
)

/**
 * QQ 歌单的合成负 id（Android QqPlaylistIds 逐字移植）：QQ dissid 与
 * topId 都落在网易云的正数 id 空间里，移进两段不重叠的负数段——
 * diss 歌单 -(dissid + 1e9)、排行榜 -(topId + 1e6)；真实 id 存
 * [Playlist.sourceId]。用 [dissidOf] / [topIdOf] 解码。
 */
object QqPlaylistIds {
    private const val DISS_OFFSET = 1_000_000_000L
    private const val TOP_OFFSET = 1_000_000L
    fun dissPlaylistId(dissid: Long): Long = -(dissid + DISS_OFFSET)
    fun toplistId(topId: Long): Long = -(topId + TOP_OFFSET)
    fun dissidOf(id: Long): Long? = if (id <= -DISS_OFFSET) -id - DISS_OFFSET else null
    fun topIdOf(id: Long): Long? = if (id in (-DISS_OFFSET + 1)..-TOP_OFFSET) -id - TOP_OFFSET else null
}

data class BannerItem(val picUrl: String, val title: String, val targetId: Long = 0)

data class Playlist(
    val id: Long,
    val name: String,
    val coverUrl: String = "",
    val trackCount: Int = 0,
    val creatorName: String = "",
    val creatorId: Long = 0,
    val subscribed: Boolean = false,
    val playCount: Long = 0,
    val description: String = "",
    /** 来源（Android Playlist.source 移植）；QQ 歌单 id 是合成 Long、真实 dissid 存 sourceId。 */
    val source: MusicSource = MusicSource.NETEASE,
    val sourceId: String = "",
)

data class UserProfile(
    val uid: Long,
    val nickname: String,
    val avatarUrl: String = "",
    val level: Int = 0,
    val follows: Int = 0,
    val followeds: Int = 0,
    val signature: String = "",
    /** Server-computed days since registration — the only authoritative join-age field (0136). */
    val createDays: Int = 0,
    /** Cumulative songs listened (a count, not a duration — NetEase has no total-duration field). */
    val listenSongs: Int = 0,
)

data class RecordItem(val song: Song, val playCount: Int, val score: Int = 0)

/** 单个来源的资料库统计（Android AppViewModel.SourceStats）：等级 +
 *  听歌分钟数；minutes 为 null 表示该源没有时长数据，显示 "—"。 */
data class SourceStats(val level: Int, val minutes: Long?)

enum class PlaylistGroup { Liked, Created, Subscribed }

object PlaylistGrouping {
    fun title(g: PlaylistGroup): String = when (g) {
        PlaylistGroup.Liked -> "我喜欢的音乐"
        PlaylistGroup.Created -> "我创建的歌单"
        PlaylistGroup.Subscribed -> "我收藏的歌单"
    }

    fun group(all: List<Playlist>, myUid: Long): Map<PlaylistGroup, List<Playlist>> {
        val liked = all.filter { it.name.contains("喜欢的音乐") }
        val created = all.filter { it !in liked && !it.subscribed && (myUid == 0L || it.creatorId == myUid) }
        val sub = all.filter { it !in liked && it.subscribed }
        return linkedMapOf(
            PlaylistGroup.Liked to liked,
            PlaylistGroup.Created to created,
            PlaylistGroup.Subscribed to sub,
        )
    }
}
