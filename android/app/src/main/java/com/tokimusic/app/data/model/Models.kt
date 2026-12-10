package com.tokimusic.app.data.model
/** Music source (sixth round, item 19/20 + QQ playback + local player): the two login sources, plus LOCAL (device files, no network). */
enum class MusicSource { NETEASE, QQ, YOUTUBEMUSIC, LOCAL }

/** Stable 64-bit id for a QQ song: QQ songmids are strings, but the app keys songs by Long id (queue, mediaId, url cache). FNV-1a 64 over "qq:$songmid" — deterministic across restarts, collision odds negligible; QQ songs never go through NetEase id-based APIs, so a synthetic id is safe. */
fun qqSongId(songmid: String): Long {
    var h = -3750763034362895579L // FNV-1a 64 offset basis (0xcbf29ce484222325)
    for (b in "qq:$songmid".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L // FNV-1a 64 prime
    }
    return h
}

/** YouTube Music 歌曲的稳定合成 id（本轮 0124 第 19 项）：与 [qqSongId] 同族 FNV-1a 64，前缀 "yt:" 隔离命名空间；videoId 本身存 Song.sourceId。 */
fun ytSongId(videoId: String): Long {
    var h = -3750763034362895579L
    for (b in "yt:$videoId".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

/** Local-file song id (sixth round, batch 2, item 20): same FNV-1a 64 family as [qqSongId], different "local:" prefix so the two namespaces never collide. */
fun localSongId(contentUri: String): Long {
    var h = -3750763034362895579L
    for (b in "local:$contentUri".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

/** Stable 64-bit id for a QQ singer: same FNV-1a 64 family as [qqSongId], different "qqartist:" prefix so the namespaces never collide. */
fun qqArtistId(singerMid: String): Long {
    var h = -3750763034362895579L
    for (b in "qqartist:$singerMid".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

/** Stable 64-bit id for a QQ album: same FNV-1a 64 family, "qqalbum:" prefix (cover-color cache key for QQ album pages). */
fun qqAlbumId(albumMid: String): Long {
    var h = -3750763034362895579L
    for (b in "qqalbum:$albumMid".toByteArray(Charsets.UTF_8)) {
        h = h xor (b.toLong() and 0xFF)
        h *= 1099511628211L
    }
    return h
}

data class Artist(val id: Long, val name: String, val picUrl: String = "", val briefDesc: String = "", val musicSize: Int = 0, val albumSize: Int = 0, /** QQ singer mid (0.1.15 第 2 项：QQ 歌手页按 mid 路由；网易云歌手留空）。 */ val mid: String = "")
data class Album(val id: Long, val name: String, val coverUrl: String = "", val artistText: String = "", val trackCount: Int = 0, /** QQ album mid (0.1.15 第 2 项：QQ 专辑页按 mid 路由；网易云专辑留空）。 */ val mid: String = "")
data class Song(val id: Long, val name: String, val artists: List<Artist>, val albumName: String = "", val picUrl: String = "", val durationMs: Long = 0, val fee: Int = 0, /** Which backend serves this song (sixth round, QQ playback). NetEase songs keep their real numeric id; QQ songs carry a synthetic id from [qqSongId] and the real songmid in [sourceId]. */ val source: MusicSource = MusicSource.NETEASE, val sourceId: String = "", /** 发行时间（epoch ms；0.1.21 第 8 项）：网易云取歌曲元数据的 publishTime、QQ 取 time_public，都是源端真实字段；源端没给时为 0，UI 只显示来源不显示日期，绝不编造。 */ val publishTime: Long = 0, /** QQ 媒体文件 mid（file.media_mid，0147 轮）：GetVkey 的文件名按它拼（L-1124 主分支），与 songmid 几乎总是不同（0147 探针 30/30 首皆不同）；其他源与旧数据为空，取链时回退 songmid 双写。 */ val mediaMid: String = "") {
    val artistText: String get() = artists.joinToString(" / ") { it.name }
}
data class Playlist(val id: Long, val name: String, val coverUrl: String = "", val trackCount: Int = 0, val creatorName: String = "", val creatorId: Long = 0, val subscribed: Boolean = false, val playCount: Long = 0, val description: String = "", /** Which backend serves this playlist (sixth round, batch 2): NetEase playlists keep their real numeric id; QQ playlists carry a synthetic negative id from [QqPlaylistIds] and the real dissid/topId in [sourceId]. */ val source: MusicSource = MusicSource.NETEASE, val sourceId: String = "")

/**
 * Synthetic negative ids for QQ playlists, following the existing -1/-2
 * virtual-playlist pattern (daily -1 / radar -2). QQ dissids and topIds
 * live in NetEase's positive id space, so they are shifted into two
 * non-overlapping negative ranges instead of threading a second id
 * through navigation: diss playlists at -(dissid + 1e9), toplists at
 * -(topId + 1e6). Decode with [dissidOf]/[topIdOf]; anything else is a
 * NetEase id (or -1/-2 virtual).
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
data class UserProfile(val uid: Long, val nickname: String, val avatarUrl: String = "", val level: Int = 0, val follows: Int = 0, val followeds: Int = 0, val signature: String = "", /** 注册天数（/api/v1/user/detail 顶层 createDays；-1 = 未知）。第五轮第 24 项。 */ val createDays: Int = -1, /** 累计听歌首数（profile.listenSongs；-1 = 未知）。本轮（0128）第 12 条：听歌报告页用它标注估算总时长的覆盖范围（接口无权威总时长字段）。 */ val listenSongs: Int = -1)
data class RecordItem(val song: Song, val playCount: Int, val score: Int = 0)
enum class PlaylistGroup(val title: String) { Liked("我喜欢的音乐"), Created("我创建的歌单"), Subscribed("我收藏的歌单") }
fun groupPlaylists(all: List<Playlist>, myUid: Long): Map<PlaylistGroup, List<Playlist>> {
    val liked = all.filter { it.name.contains("喜欢的音乐") }
    // 0.1.15 资料库同步：QQ 自建歌单的 creatorId 是 QQ musicid，永远
    // 不等于网易云 uid——不特殊处理会在双登录时从三个分组全漏掉。
    val created = all.filter { it !in liked && !it.subscribed && (it.source == MusicSource.QQ || myUid == 0L || it.creatorId == myUid) }
    val sub = all.filter { it !in liked && it.subscribed }
    return linkedMapOf(PlaylistGroup.Liked to liked, PlaylistGroup.Created to created, PlaylistGroup.Subscribed to sub)
}
