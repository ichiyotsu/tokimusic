package com.tokimusic.desktop.data

/**
 * Built-in demo content (ported from the retired Windows skeleton's MockData, expanded
 * so every Pad layout can be eyeballed without a login). Pages fall back to this when
 * the API is unreachable or the user is not logged in — the same pattern the old
 * Windows skeleton used, and the UI labels it as demo data.
 */
object DemoData {
    val artistA = Artist(1, "Toki Demo Band", musicSize = 42, albumSize = 6)
    val artistB = Artist(2, "Demo Singer", musicSize = 18, albumSize = 3)

    val songs: List<Song> = listOf(
        Song(1, "Demo 歌曲 · 晴天练习曲", listOf(artistA), "Demo 专辑", "", 214_000),
        Song(2, "Demo 歌曲 · 抹茶与海", listOf(artistB), "Demo 专辑", "", 187_000),
        Song(3, "Demo 歌曲 · 夜航星", listOf(artistA), "Demo 专辑 II", "", 243_000),
        Song(4, "Demo 歌曲 · 纸飞机", listOf(artistB), "Demo 专辑 II", "", 176_000),
        Song(5, "Demo 歌曲 · 城市雨", listOf(artistA), "Demo 专辑 II", "", 228_000),
        Song(6, "Demo 歌曲 · 白日梦", listOf(artistB), "Demo 专辑", "", 199_000),
    )

    val playlists: List<Playlist> = listOf(
        Playlist(11, "Demo 用户喜欢的音乐", "", 2, "Demo 用户", 10001),
        Playlist(12, "Demo · 清晨通勤", "", 24, "Demo 用户", 10001),
        Playlist(13, "Demo · 收藏的华语精选", "", 50, "其他用户", 20002, subscribed = true),
        Playlist(14, "Demo · 深夜钢琴", "", 18, "Demo 用户", 10001),
        Playlist(15, "Demo · 运动节奏", "", 32, "其他用户", 20002, subscribed = true),
        Playlist(16, "Demo · 周末放松", "", 27, "Demo 用户", 10001),
        Playlist(17, "Demo · 学习专注", "", 41, "其他用户", 20002, subscribed = true),
        Playlist(18, "Demo · 旅行路上", "", 15, "Demo 用户", 10001),
    )

    val profile = UserProfile(10001, "Demo 用户", "", 8, 12, 34, "", createDays = 420, listenSongs = 1234)

    const val demoYrc = "[0,3000](0,600,0)这(600,600,0)是(1200,900,0)逐(2100,900,0)字\n" +
        "[3000,3000](3000,800,0)歌(3800,800,0)词(4600,1400,0)演示"
}
