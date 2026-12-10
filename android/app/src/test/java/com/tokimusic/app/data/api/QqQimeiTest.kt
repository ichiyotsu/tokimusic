package com.tokimusic.app.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import kotlin.random.Random

/** 0.1.20 第 12 项：QIMEI 注册的纯函数部分（md5/AES 已知向量、beacon 结构、IMEI、响应解析）。
 * 0145 轮加：缓存 TTL（isCacheFresh）与 invalidate。 */
class QqQimeiTest {

    /** 只关心 QIMEI 字段的最小假存储（其余成员给占位值）。 */
    private class FakeStore : QqSettings {
        override var qqMusicId: String = ""
        override var qqMusicKey: String = ""
        override var qqDeviceId: String = "d1"
        override var qqDeviceId2: String = "d2"
        override var qqAndroidId: String = "a1"
        override var qqEncryptUin: String = ""
        override var neteaseEnabled: Boolean = true
        override var qqEnabled: Boolean = false
        override var qqQimei16: String = ""
        override var qqQimei36: String = ""
        override var qqImei: String = ""
        override var qqQimeiSavedAtMs: Long = 0L
    }

    @Test
    fun cacheFreshWithinTtl() {
        val store = FakeStore()
        store.qqQimei36 = "q36"
        store.qqQimeiSavedAtMs = 1_000_000L
        assertTrue(QqQimei.isCacheFresh(store, 1_000_000L + QqQimei.CACHE_TTL_MS - 1))
    }

    @Test
    fun cacheStaleAtAndBeyondTtl() {
        val store = FakeStore()
        store.qqQimei36 = "q36"
        store.qqQimeiSavedAtMs = 1_000_000L
        assertFalse(QqQimei.isCacheFresh(store, 1_000_000L + QqQimei.CACHE_TTL_MS))
        assertFalse(QqQimei.isCacheFresh(store, 1_000_000L + QqQimei.CACHE_TTL_MS * 30))
    }

    @Test
    fun cacheStaleWhenTimestampMissingOrQ36Blank() {
        // 存量安装：只有 q36、没有注册时间戳（0145 之前落库的形态）。
        val legacy = FakeStore()
        legacy.qqQimei36 = "q36"
        legacy.qqQimeiSavedAtMs = 0L
        assertFalse(QqQimei.isCacheFresh(legacy, System.currentTimeMillis()))
        val blank = FakeStore()
        blank.qqQimeiSavedAtMs = System.currentTimeMillis()
        assertFalse(QqQimei.isCacheFresh(blank, System.currentTimeMillis()))
    }

    @Test
    fun invalidateClearsCacheAndTimestamp() {
        val store = FakeStore()
        store.qqQimei16 = "q16"
        store.qqQimei36 = "q36"
        store.qqQimeiSavedAtMs = 123L
        QqQimei.invalidate(store)
        assertEquals("", store.qqQimei16)
        assertEquals("", store.qqQimei36)
        assertEquals(0L, store.qqQimeiSavedAtMs)
        assertFalse(QqQimei.isCacheFresh(store, System.currentTimeMillis()))
    }

    @Test
    fun md5KnownVector() {
        assertEquals("900150983cd24fb0d6963f7d28e17f72", QqQimei.md5Hex("abc"))
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", QqQimei.md5Hex(""))
    }

    @Test
    fun aesCbcKnownVector() {
        // AES-128 全零 key/iv 加密全零块的标准向量（首块）。
        val out = Base64.getDecoder().decode(
            QqQimei.aesCbcBase64(ByteArray(16), ByteArray(16), ByteArray(16)),
        )
        val firstBlock = out.copyOf(16).joinToString("") { "%02x".format(it) }
        assertEquals("66e94bd4ef8a2c3b884cfa59ca342b2e", firstBlock)
    }

    @Test
    fun deviceTokenIsDeterministic() {
        assertEquals(QqQimei.deviceToken("abc123"), QqQimei.deviceToken("abc123"))
    }

    @Test
    fun beaconIdHas40SegmentsAndFixedK3() {
        val beacon = QqQimei.beaconIdSrc(1762000000000L, Random(42))
        val segments = beacon.split(";").filter { it.isNotEmpty() }
        assertEquals(40, segments.size)
        assertTrue(segments[0].startsWith("k1:"))
        assertEquals("k3:0000000000000000", segments[2])
        assertTrue(segments[3].startsWith("k4:"))
    }

    @Test
    fun imeiIs15DigitsWithValidLuhn() {
        val imei = QqQimei.generateImei(Random(7))
        assertEquals(15, imei.length)
        assertTrue(imei.all { it.isDigit() })
        var sum = 0
        imei.forEachIndexed { i, ch ->
            var d = ch.digitToInt()
            if (i % 2 == 1) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        assertEquals(0, sum % 10)
    }

    @Test
    fun parseResponseHandlesNestedShapes() {
        // 探针实测形状：外层 data 是 JSON 字符串，内层 data 再套一层。
        val nested = """{"code":0,"data":"{\"code\":0,\"data\":{\"q16\":\"aaa\",\"q36\":\"bbb\"}}"}"""
        assertEquals("aaa" to "bbb", QqQimei.parseResponse(nested))
        val stringInner = """{"data":"{\"data\":\"{\\\"q16\\\":\\\"x\\\",\\\"q36\\\":\\\"y\\\"}\"}"}"""
        assertEquals("x" to "y", QqQimei.parseResponse(stringInner))
        assertNull(QqQimei.parseResponse("""{"code":1}"""))
        assertNull(QqQimei.parseResponse("not json"))
        assertNotNull(QqQimei.parseResponse(nested))
    }
}
