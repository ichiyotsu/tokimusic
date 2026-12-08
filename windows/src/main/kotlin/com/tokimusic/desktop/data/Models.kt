package com.tokimusic.desktop.data

/** NetEase-only model subset for the Windows app (mirrors the Android model shapes). */
data class Artist(
    val id: Long,
    val name: String,
    val picUrl: String = "",
    val briefDesc: String = "",
    val musicSize: Int = 0,
    val albumSize: Int = 0,
    val followed: Boolean = false,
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
) {
    val artistText: String get() = artists.joinToString(" / ") { it.name }
}

data class Album(
    val id: Long,
    val name: String,
    val coverUrl: String = "",
    val artistText: String = "",
    val trackCount: Int = 0,
)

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
