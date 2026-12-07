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
}
