package com.tokimusic.desktop.data.api

import kotlin.random.Random

/**
 * [QqSettings] 的桌面实现（0148 任务 3 ⑥）：QQ 客户端要的全部键都
 * 落到 [DesktopApiSettings] 的同一个 properties 文件（qq 前缀键），
 * 与网易云 cookie 同一信任模型（本机明文）。设备身份三件套
 * （guid / OpenUDID2 / android_id）首次读取时生成并落盘，之后稳定
 * 复用——与 Android SettingsStore 的生成口径一致（随机 hex）。
 */
class DesktopQqSettings(private val settings: DesktopApiSettings) : QqSettings {

    override var qqMusicId: String
        get() = settings.rawString("qqMusicId")
        set(v) = settings.putRawString("qqMusicId", v)

    override var qqMusicKey: String
        get() = settings.rawString("qqMusicKey")
        set(v) = settings.putRawString("qqMusicKey", v)

    override var qqDeviceId: String
        get() = stableId("qqDeviceId") { randomHex(32) }
        set(v) = settings.putRawString("qqDeviceId", v)

    override var qqDeviceId2: String
        get() = stableId("qqDeviceId2") { randomHex(32) }
        set(v) = settings.putRawString("qqDeviceId2", v)

    override var qqAndroidId: String
        get() = stableId("qqAndroidId") { randomHex(16) }
        set(v) = settings.putRawString("qqAndroidId", v)

    override var qqEncryptUin: String
        get() = settings.rawString("qqEncryptUin")
        set(v) = settings.putRawString("qqEncryptUin", v)

    override var neteaseEnabled: Boolean
        get() = settings.neteaseEnabled
        set(v) {
            settings.neteaseEnabled = v
        }

    override var qqEnabled: Boolean
        get() = settings.qqEnabled
        set(v) {
            settings.qqEnabled = v
        }

    override var qqQimei16: String
        get() = settings.rawString("qqQimei16")
        set(v) = settings.putRawString("qqQimei16", v)

    override var qqQimei36: String
        get() = settings.rawString("qqQimei36")
        set(v) = settings.putRawString("qqQimei36", v)

    override var qqImei: String
        get() = settings.rawString("qqImei")
        set(v) = settings.putRawString("qqImei", v)

    override var qqQimeiSavedAtMs: Long
        get() = settings.rawLong("qqQimeiSavedAtMs")
        set(v) = settings.putRawLong("qqQimeiSavedAtMs", v)

    override var qqStrMusicId: String
        get() = settings.rawString("qqStrMusicId")
        set(v) = settings.putRawString("qqStrMusicId", v)

    override var qqOpenId: String
        get() = settings.rawString("qqOpenId")
        set(v) = settings.putRawString("qqOpenId", v)

    override var qqAccessToken: String
        get() = settings.rawString("qqAccessToken")
        set(v) = settings.putRawString("qqAccessToken", v)

    override var qqRefreshToken: String
        get() = settings.rawString("qqRefreshToken")
        set(v) = settings.putRawString("qqRefreshToken", v)

    override var qqRefreshKey: String
        get() = settings.rawString("qqRefreshKey")
        set(v) = settings.putRawString("qqRefreshKey", v)

    override var qqUnionId: String
        get() = settings.rawString("qqUnionId")
        set(v) = settings.putRawString("qqUnionId", v)

    override var qqExpiredAtSec: Long
        get() = settings.rawLong("qqExpiredAtSec")
        set(v) = settings.putRawLong("qqExpiredAtSec", v)

    override var qqMusickeyCreateTimeSec: Long
        get() = settings.rawLong("qqMusickeyCreateTimeSec")
        set(v) = settings.putRawLong("qqMusickeyCreateTimeSec", v)

    override var qqKeyExpiresInSec: Long
        get() = settings.rawLong("qqKeyExpiresInSec")
        set(v) = settings.putRawLong("qqKeyExpiresInSec", v)

    override var qqLoginType: Int
        get() = settings.rawInt("qqLoginType")
        set(v) = settings.putRawInt("qqLoginType", v)

    private fun stableId(key: String, generate: () -> String): String {
        settings.rawString(key).takeIf { it.isNotBlank() }?.let { return it }
        val generated = generate()
        settings.putRawString(key, generated)
        return generated
    }

    private fun randomHex(n: Int): String {
        val hex = "0123456789abcdef"
        return (1..n).map { hex[Random.nextInt(hex.length)] }.joinToString("")
    }
}
