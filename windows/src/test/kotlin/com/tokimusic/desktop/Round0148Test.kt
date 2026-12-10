package com.tokimusic.desktop

import com.tokimusic.desktop.data.api.QqQimei
import com.tokimusic.desktop.data.api.QqSettings
import com.tokimusic.desktop.data.api.YtAudioFormat
import com.tokimusic.desktop.data.api.parseYtDurationMs
import com.tokimusic.desktop.data.api.parseYtSearchResponse
import com.tokimusic.desktop.data.api.selectYtAudioFormat
import com.tokimusic.desktop.data.local.LocalLibraryStore
import com.tokimusic.desktop.data.local.LocalScanner
import com.tokimusic.desktop.data.local.LocalTrack
import com.tokimusic.desktop.data.localSongId
import com.tokimusic.desktop.data.qqSongId
import com.tokimusic.desktop.data.ytSongId
import com.tokimusic.desktop.player.MonthlySongAgg
import com.tokimusic.desktop.player.PlayEvent
import com.tokimusic.desktop.player.PlayEventLog
import com.tokimusic.desktop.player.Retrospective
import com.tokimusic.desktop.player.aggregatePlayEvents
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.Calendar

/**
 * 0148 任务 3 的新纯函数/存储测试：多源合成 id、回顾聚合与瘦身、
 * 本地时长探测、YT 选流/解析、QIMEI 缓存新鲜度。网络行为不在此测
 * （与 Android 侧同口径：协议纯函数可测，真实接口靠真机验证）。
 */
class Round0148Test {

    // ---- 合成 id（与 Android 同口径：同输入同输出、跨源不撞） ----

    @Test
    fun syntheticIdsAreStableAndDisjoint() {
        assertEquals(qqSongId("004Z8Ihr0JIu5s"), qqSongId("004Z8Ihr0JIu5s"))
        assertNotEquals(qqSongId("004Z8Ihr0JIu5s"), ytSongId("004Z8Ihr0JIu5s"))
        assertNotEquals(qqSongId("x"), localSongId("x"))
        // FNV-1a 的符号不保证（哈希铺满 Long 全域）：身份口径是
        // (source, id) 对——缓存/事件/导航都按源区分，与 Android
        // 同一设计，不靠符号隔离。
    }

    // ---- 回顾 ----

    private fun event(songId: Long, source: String, seconds: Long, atMs: Long) =
        PlayEvent(songId, source, listOf("歌手"), seconds, atMs)

    private fun msOf(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, day, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun retrospectiveMonthKeyAndIds() {
        val key = Retrospective.monthKey(msOf(2026, 10, 15))
        assertEquals(2026, Retrospective.yearOf(key))
        assertEquals(10, Retrospective.monthOf(key))
        assertEquals("OCT'26", Retrospective.coverTitle(key))
        assertEquals("10'26", Retrospective.monthLabel(key))
        assertEquals(key, Retrospective.monthKeyOfPlaylist(Retrospective.playlistId(key)))
        assertNull(Retrospective.monthKeyOfPlaylist(-4L))
        assertNull(Retrospective.monthKeyOfPlaylist(12345L))
    }

    @Test
    fun retrospectiveThresholdAndCurrentMonthExcluded() {
        val now = msOf(2026, 12, 10)
        // 上个月只有 9 首不同歌曲 → 不生成。
        val few = (1L..9L).map { event(it, "NETEASE", 100, msOf(2026, 11, 3)) }
        assertTrue(Retrospective.monthlyTopMerged(few, emptyList(), now).isEmpty())
        // 10 首 → 生成；当月（12 月）再多也不生成。
        val enough = (1L..10L).map { event(it, "NETEASE", 100, msOf(2026, 11, 3)) } +
            (1L..20L).map { event(it, "NETEASE", 100, msOf(2026, 12, 3)) }
        val months = Retrospective.monthlyTopMerged(enough, emptyList(), now)
        assertEquals(1, months.size)
        assertEquals(Retrospective.monthKey(msOf(2026, 11, 1)), months[0].first)
        assertEquals(10, months[0].second.size)
    }

    @Test
    fun retrospectiveMergesAggregatesWithoutDoubleCounting() {
        val now = msOf(2026, 12, 10)
        val novKey = Retrospective.monthKey(msOf(2026, 11, 1))
        // 6 首在原始事件、另 5 首只在聚合里 → 合并后 11 首达标。
        val raw = (1L..6L).map { event(it, "NETEASE", 60, msOf(2026, 11, 5)) }
        val aggs = (7L..11L).map { MonthlySongAgg(novKey, it, "NETEASE", 2, 300) }
        val months = Retrospective.monthlyTopMerged(raw, aggs, now)
        assertEquals(1, months.size)
        assertEquals(11, months[0].second.size)
        // 聚合里的播放次数被带入排序口径。
        val top = Retrospective.monthTopCounts(raw, aggs, novKey)
        assertEquals(2, top.first { it.songId == 7L }.plays)
    }

    @Test
    fun aggregatePlayEventsGroupsByMonthSongArtist() {
        val events = listOf(
            event(1L, "NETEASE", 100, msOf(2026, 11, 2)),
            event(1L, "NETEASE", 50, msOf(2026, 11, 20)),
            event(1L, "QQ", 70, msOf(2026, 11, 20)),
            event(2L, "NETEASE", 30, msOf(2026, 10, 1)),
        )
        val (songs, artists) = aggregatePlayEvents(events)
        assertEquals(3, songs.size)
        val novQq = songs.first { it.source == "QQ" }
        assertEquals(1, novQq.plays)
        assertEquals(70L, novQq.seconds)
        val novNe = songs.first { it.source == "NETEASE" && it.songId == 1L }
        assertEquals(2, novNe.plays)
        assertEquals(150L, novNe.seconds)
        // 歌手聚合按月累计秒数（同一歌手三条事件跨源合并到同一月桶）。
        val novArtist = artists.first { it.monthKey == Retrospective.monthKey(msOf(2026, 11, 1)) }
        assertEquals(220L, novArtist.seconds)
    }

    @Test
    fun compactIfDueFoldsOldEventsIntoAggregates(@TempDir dir: File) {
        val log = PlayEventLog(File(dir, "play-events.json"))
        val now = msOf(2026, 12, 10)
        log.insert(event(1L, "NETEASE", 100, msOf(2026, 10, 3)))
        log.insert(event(2L, "NETEASE", 100, msOf(2026, 12, 3)))
        // 距上次 0ms → 不跑。
        assertTrue(!log.compactIfDue(now, now))
        // 一周前跑过 → 这次折叠：10 月事件进聚合、原始表只剩 12 月。
        assertTrue(log.compactIfDue(now, now - 8L * 24 * 3600 * 1000))
        val remaining = log.recentEvents(100)
        assertEquals(1, remaining.size)
        assertEquals(2L, remaining[0].songId)
        val aggs = log.monthlySongAggregates()
        assertEquals(1, aggs.size)
        assertEquals(1L, aggs[0].songId)
        // 再跑一次不重复折叠（不变量：事件不在两处同时存在）。
        assertTrue(log.compactIfDue(now + 8L * 24 * 3600 * 1000, now))
        assertEquals(1, log.monthlySongAggregates().size)
    }

    // ---- 本地库 ----

    @Test
    fun localStoreRoundTrip(@TempDir dir: File) {
        val store = LocalLibraryStore(File(dir, "local-library.json"))
        store.putAll(
            listOf(
                LocalTrack("/music/b.mp3", "B 歌", "歌手乙", "专辑", 200_000, "mp3"),
                LocalTrack("/music/a.flac", "A 歌", "歌手甲", "", 100_000, "flac", lyrics = "[00:01.00]词"),
            ),
        )
        val songs = store.songs()
        assertEquals(2, songs.size)
        assertEquals("A 歌", songs[0].name) // 按标题排序
        assertEquals(com.tokimusic.desktop.data.MusicSource.LOCAL, songs[0].source)
        assertEquals("/music/a.flac", songs[0].sourceId)
        assertEquals("[00:01.00]词", store.lyricsFor(songs[0]))
        // 增量合并：同路径覆盖、异路径保留。
        store.putAll(listOf(LocalTrack("/music/a.flac", "A 歌改", "歌手甲", "", 100_000, "flac")))
        assertEquals(2, store.all().size)
        assertEquals("A 歌改", store.all().first { it.path == "/music/a.flac" }.title)
        store.remove("/music/a.flac")
        assertEquals(1, store.all().size)
    }

    @Test
    fun flacDurationFromStreamInfo(@TempDir dir: File) {
        // 造一个最小 FLAC 头：fLaC + STREAMINFO(34B)，采样率 44100、总采样 44100*90。
        val f = File(dir, "t.flac")
        val bytes = ByteArray(4 + 4 + 34)
        "fLaC".toByteArray().copyInto(bytes, 0)
        bytes[4] = 0x80.toByte() // last block, type 0 (STREAMINFO)
        bytes[5] = 0; bytes[6] = 0; bytes[7] = 34
        val p = 8 + 10 // STREAMINFO 内采样率字段偏移
        val rate = 44100
        val total = 44100L * 90
        bytes[p] = (rate shr 12).toByte()
        bytes[p + 1] = (rate shr 4).toByte()
        bytes[p + 2] = (((rate and 0xF) shl 4) or ((total shr 32) and 0xF).toInt()).toByte()
        bytes[p + 3] = (total shr 24).toByte()
        bytes[p + 4] = (total shr 16).toByte()
        bytes[p + 5] = (total shr 8).toByte()
        bytes[p + 6] = total.toByte()
        f.writeBytes(bytes)
        assertEquals(90_000L, LocalScanner.probeDurationMs(f))
    }

    @Test
    fun wavDurationFromHeader(@TempDir dir: File) {
        val f = File(dir, "t.wav")
        val byteRate = 44_100 * 2 // 16-bit mono 44.1k
        val dataSize = byteRate * 45
        val out = java.io.ByteArrayOutputStream()
        fun w32le(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF); out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
        }
        fun w16le(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
        }
        out.write("RIFF".toByteArray()); w32le(36 + dataSize); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); w32le(16); w16le(1); w16le(1)
        w32le(44_100); w32le(byteRate); w16le(2); w16le(16)
        out.write("data".toByteArray()); w32le(dataSize)
        out.write(ByteArray(dataSize))
        f.writeBytes(out.toByteArray())
        assertEquals(45_000L, LocalScanner.probeDurationMs(f))
    }

    // ---- YouTubeMusic 纯函数 ----

    @Test
    fun ytSelectFormatPrefers251Then140ThenBitrate() {
        val formats = listOf(
            YtAudioFormat(140, "u140", 128_000, "audio/mp4"),
            YtAudioFormat(251, "u251", 160_000, "audio/webm"),
            YtAudioFormat(249, "u249", 50_000, "audio/webm"),
        )
        assertEquals("u251", selectYtAudioFormat(formats)?.url)
        assertEquals("u140", selectYtAudioFormat(formats.filter { it.itag != 251 })?.url)
        assertEquals("u249", selectYtAudioFormat(listOf(YtAudioFormat(249, "u249", 50_000, "audio/webm")))?.url)
        // 无直链（signatureCipher）与非音频一律不选。
        assertNull(selectYtAudioFormat(listOf(YtAudioFormat(251, "", 160_000, "audio/webm"))))
        assertNull(selectYtAudioFormat(listOf(YtAudioFormat(137, "v", 1_000_000, "video/mp4"))))
    }

    @Test
    fun ytDurationParsing() {
        assertEquals(187_000L, parseYtDurationMs("3:07"))
        assertEquals(3_723_000L, parseYtDurationMs("1:02:03"))
        assertEquals(0L, parseYtDurationMs("abc"))
        assertEquals(0L, parseYtDurationMs(""))
    }

    @Test
    fun ytSearchParsingMapsRenderer() {
        val json = """
        {"contents":{"sectionListRenderer":{"contents":[{"musicShelfRenderer":{"contents":[
          {"musicResponsiveListItemRenderer":{
            "playlistItemData":{"videoId":"abc123XYZ"},
            "flexColumns":[
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"歌名"}]}}},
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[
                {"text":"歌手"},{"text":" • "},{"text":"专辑"},{"text":" • "},{"text":"3:07"}]}}}
            ],
            "thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/vi/x/default.jpg?w60-h60"}]}}}
          }}
        ]}}]}}}
        """.trimIndent()
        val songs = parseYtSearchResponse(JSONObject(json))
        assertEquals(1, songs.size)
        val s = songs[0]
        assertEquals("歌名", s.name)
        assertEquals("歌手", s.artistText)
        assertEquals("专辑", s.albumName)
        assertEquals(187_000L, s.durationMs)
        assertEquals("abc123XYZ", s.sourceId)
        assertEquals(ytSongId("abc123XYZ"), s.id)
    }

    // ---- QIMEI 缓存新鲜度（0145 口径） ----

    private class FakeQqSettings : QqSettings {
        override var qqMusicId = ""
        override var qqMusicKey = ""
        override var qqDeviceId = "guid"
        override var qqDeviceId2 = "guid2"
        override var qqAndroidId = "0123456789abcdef"
        override var qqEncryptUin = ""
        override var neteaseEnabled = true
        override var qqEnabled = true
        override var qqQimei16 = ""
        override var qqQimei36 = ""
        override var qqImei = ""
        override var qqQimeiSavedAtMs = 0L
    }

    @Test
    fun qimeiCacheFreshness() {
        val store = FakeQqSettings()
        val now = 1_700_000_000_000L
        // 没 q36 → 不新鲜。
        assertTrue(!QqQimei.isCacheFresh(store, now))
        // 有 q36 但没有时间戳（存量安装）→ 判过期，首次搜索自动重注册。
        store.qqQimei36 = "q36value"
        assertTrue(!QqQimei.isCacheFresh(store, now))
        // 刚注册 → 新鲜；满 24h → 过期。
        store.qqQimeiSavedAtMs = now - 60_000
        assertTrue(QqQimei.isCacheFresh(store, now))
        store.qqQimeiSavedAtMs = now - QqQimei.CACHE_TTL_MS - 1
        assertTrue(!QqQimei.isCacheFresh(store, now))
        // invalidate 清空。
        store.qqQimeiSavedAtMs = now
        QqQimei.invalidate(store)
        assertTrue(store.qqQimei36.isBlank())
        assertTrue(!QqQimei.isCacheFresh(store, now))
    }

    @Test
    fun qimeiCryptoPrimitives() {
        // md5("") 是已知常量；AES-CBC 加密可解回（自洽性）。
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", QqQimei.md5Hex(""))
        val key = "0123456789abcdef".toByteArray()
        val cipherText = QqQimei.aesCbcBase64(key, key, "hello qimei".toByteArray())
        val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(key, "AES"),
            javax.crypto.spec.IvParameterSpec(key),
        )
        val plain = String(cipher.doFinal(java.util.Base64.getDecoder().decode(cipherText)))
        assertEquals("hello qimei", plain)
        // 设备令牌确定性：同输入同输出。
        assertEquals(QqQimei.deviceToken("android-id"), QqQimei.deviceToken("android-id"))
    }
}
