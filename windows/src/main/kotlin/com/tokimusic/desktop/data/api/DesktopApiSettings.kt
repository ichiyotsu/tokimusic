package com.tokimusic.desktop.data.api

import java.io.File
import java.util.Properties
import kotlin.random.Random

/**
 * Desktop stand-in for the Android client's ApiSettings seam: the login cookie and the
 * persisted device id, stored in a properties file under the user's home directory
 * (~/.tokimusic-desktop/settings.properties). Same trust model as Android's
 * SharedPreferences store (plaintext cookie on the user's own machine).
 */
class DesktopApiSettings(
    private val file: File = File(System.getProperty("user.home"), ".tokimusic-desktop/settings.properties"),
) {
    private val props = Properties()

    init {
        runCatching {
            if (file.exists()) file.inputStream().use { props.load(it) }
        }
    }

    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { props.store(it, "TokiMusic Desktop") }
        }
    }

    var cookie: String
        get() = props.getProperty("cookie", "")
        set(value) {
            props.setProperty("cookie", value)
            persist()
        }

    /** Stable per-install device id (generated once, then persisted). */
    val deviceId: String
        get() {
            props.getProperty("deviceId")?.takeIf { it.isNotBlank() }?.let { return it }
            val generated = ByteArray(16) { Random.nextInt(256).toByte() }
                .joinToString("") { "%02x".format(it) }
            props.setProperty("deviceId", generated)
            persist()
            return generated
        }

    /** Preferred playback quality level (same values as Android's SettingsStore; default "standard"). */
    var audioQuality: String
        get() = props.getProperty("audioQuality", "standard")
        set(value) {
            props.setProperty("audioQuality", value)
            persist()
        }

    /** First-run timestamp (epoch ms), used as the TokiMusic join date for achievements. */
    val firstRunMs: Long
        get() {
            props.getProperty("firstRunMs")?.toLongOrNull()?.let { return it }
            val now = System.currentTimeMillis()
            props.setProperty("firstRunMs", now.toString())
            persist()
            return now
        }

    /** The app data directory (~/.tokimusic-desktop) — the local stores
     *  (play events, level, stats, song cache) live next to this file. */
    val dataDir: File get() = file.parentFile ?: File(System.getProperty("user.home"), ".tokimusic-desktop")

    private fun bool(key: String, default: Boolean): Boolean =
        props.getProperty(key)?.toBooleanStrictOrNull() ?: default

    private fun putBool(key: String, value: Boolean) {
        props.setProperty(key, value.toString())
        persist()
    }

    private fun string(key: String, default: String = ""): String = props.getProperty(key, default)

    private fun putString(key: String, value: String) {
        props.setProperty(key, value)
        persist()
    }

    // --- 通用键值通道（0148：DesktopQqSettings 把 QqSettings 接口的
    // qq* 键映射到同一个 properties 文件——必须走本类的 props 实例，
    // 不能另开一个 Properties 写同一文件，否则整文件覆盖会互相洗掉
    // 对方的键）。 ---
    fun rawString(key: String, default: String = ""): String = props.getProperty(key, default)

    fun putRawString(key: String, value: String) {
        props.setProperty(key, value)
        persist()
    }

    fun rawLong(key: String, default: Long = 0L): Long = props.getProperty(key)?.toLongOrNull() ?: default

    fun putRawLong(key: String, value: Long) {
        props.setProperty(key, value.toString())
        persist()
    }

    fun rawInt(key: String, default: Int = 0): Int = props.getProperty(key)?.toIntOrNull() ?: default

    fun putRawInt(key: String, value: Int) {
        props.setProperty(key, value.toString())
        persist()
    }

    // --- Lyrics (Android SettingsStore keys, same defaults; 0141 node 3:
    // the player/MiniPlayer Pro read these instead of node 2's literals).
    // show_translation=true, show_romaji=false, karaoke_highlight=true,
    // lyric_distance_blur=true, lyric_timing_offset_ms=0 (clamped ±500). ---
    var showTranslation: Boolean
        get() = bool("showTranslation", true)
        set(v) = putBool("showTranslation", v)

    var showRomaji: Boolean
        get() = bool("showRomaji", false)
        set(v) = putBool("showRomaji", v)

    var karaokeHighlight: Boolean
        get() = bool("karaokeHighlight", true)
        set(v) = putBool("karaokeHighlight", v)

    var lyricDistanceBlur: Boolean
        get() = bool("lyricDistanceBlur", true)
        set(v) = putBool("lyricDistanceBlur", v)

    var lyricTimingOffsetMs: Int
        get() = (props.getProperty("lyricTimingOffsetMs")?.toIntOrNull() ?: 0).coerceIn(-500, 500)
        set(v) {
            props.setProperty("lyricTimingOffsetMs", v.coerceIn(-500, 500).toString())
            persist()
        }

    // --- General / audio / design (Android SettingsStore + ThemePreferences). ---
    var scrobbleEnabled: Boolean
        get() = bool("scrobbleEnabled", true)
        set(v) = putBool("scrobbleEnabled", v)

    var algorithmRecommendEnabled: Boolean
        get() = bool("algorithmRecommendEnabled", true)
        set(v) = putBool("algorithmRecommendEnabled", v)

    var checkUpdateOnLaunch: Boolean
        get() = bool("checkUpdateOnLaunch", true)
        set(v) = putBool("checkUpdateOnLaunch", v)

    var spatialAudioEnabled: Boolean
        get() = bool("spatialAudioEnabled", false)
        set(v) = putBool("spatialAudioEnabled", v)

    /** Persisted dark-theme choice (Android ThemePreferences.lightMode is
     *  its inverse; default = dark). */
    var darkTheme: Boolean
        get() = bool("darkTheme", true)
        set(v) = putBool("darkTheme", v)

    var reduceMotion: Boolean
        get() = bool("reduceMotion", false)
        set(v) = putBool("reduceMotion", v)

    /** NetEase source enable switch (Android setSourceEnabled(NETEASE)). */
    var neteaseEnabled: Boolean
        get() = bool("neteaseEnabled", true)
        set(v) = putBool("neteaseEnabled", v)

    // --- 0148 任务 3：多源开关 / QQ 登录态 / 回顾瘦身水位。 ---
    /** QQ source enable switch (Android setSourceEnabled(QQ); default off on Android too). */
    var qqEnabled: Boolean
        get() = bool("qqEnabled", false)
        set(v) = putBool("qqEnabled", v)

    /** YouTubeMusic source enable switch (Android setSourceEnabled(YOUTUBEMUSIC)). */
    var youtubeEnabled: Boolean
        get() = bool("youtubeEnabled", false)
        set(v) = putBool("youtubeEnabled", v)

    /** QQ login cookie blob (JSON of the musickey etc.; same plaintext trust model as [cookie]). */
    var qqCookie: String
        get() = string("qqCookie")
        set(v) = putString("qqCookie", v)

    /** YouTubeMusic anonymous visitorData (cacheable session state, not a credential). */
    var ytVisitorData: String
        get() = string("ytVisitorData")
        set(v) = putString("ytVisitorData", v)

    /** Last PlayEventLog monthly-compaction run (epoch ms; 0 = never). */
    var lastCompactMs: Long
        get() = props.getProperty("lastCompactMs")?.toLongOrNull() ?: 0L
        set(v) {
            props.setProperty("lastCompactMs", v.toString())
            persist()
        }

    // --- Profile customisation (Android 0.1.13 item 18). ---
    var customAvatarPath: String
        get() = string("customAvatarPath")
        set(v) = putString("customAvatarPath", v)

    var customDisplayName: String
        get() = string("customDisplayName")
        set(v) = putString("customDisplayName", v)

    var customUserId: String
        get() = string("customUserId")
        set(v) = putString("customUserId", v)

    /** First successful NetEase login (epoch ms; 0 = never). Android
     *  SettingsStore.firstLoginMs — set once by the login flow, drives the
     *  TokiMusic join-days entry and the default custom ID. */
    var firstLoginMs: Long
        get() = props.getProperty("firstLoginMs")?.toLongOrNull() ?: 0L
        set(v) {
            props.setProperty("firstLoginMs", v.toString())
            persist()
        }

    // --- Artist follow times (Android SettingsStore artistFollowTimeMs /
    // artistFollowSeeded, same key shapes): NetEase has no follow-time
    // field, so the app records locally when the user follows in-app;
    // records backfilled from the first sublist sync are marked seeded
    // (not the real follow moment) and the UI never shows a day count
    // for them (0136 item 4). ---
    fun artistFollowTimeMs(artistId: Long): Long =
        props.getProperty("artist_follow_time_$artistId")?.toLongOrNull() ?: 0L

    fun setArtistFollowTimeMs(artistId: Long, value: Long) {
        props.setProperty("artist_follow_time_$artistId", value.toString())
        persist()
    }

    fun clearArtistFollowTimeMs(artistId: Long) {
        props.remove("artist_follow_time_$artistId")
        persist()
    }

    fun artistFollowSeeded(artistId: Long): Boolean =
        props.getProperty("artist_follow_seeded_$artistId")?.toBooleanStrictOrNull() ?: false

    fun setArtistFollowSeeded(artistId: Long, seeded: Boolean) {
        props.setProperty("artist_follow_seeded_$artistId", seeded.toString())
        persist()
    }

    fun clearArtistFollowSeeded(artistId: Long) {
        props.remove("artist_follow_seeded_$artistId")
        persist()
    }
}
