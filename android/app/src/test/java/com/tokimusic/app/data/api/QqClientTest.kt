package com.tokimusic.app.data.api

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import com.tokimusic.app.data.model.Song
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * QQ direct-connection regression tests (sixth round, item 1). MockWebServer
 * stands in for the QQ hosts; the tests assert the exact request shapes
 * L-1124 sends (SMS SendPhoneAuthCode / phone_authorize -> QQLogin, the
 * MobileQr Login exchange, the ANDROID CGI comm) — a wrong byte in the
 * port looks exactly like "QQ is down" at runtime.
 *
 * NOT covered here (needs a real person + real device): whether the
 * QQLogin CGI call actually succeeds without QIMEI36, and the
 * GetLoginUserInfo profile key names (parsed defensively).
 *
 * 0.1.18 第 12 项：QQ 扫码登录已删除（ptqrshow / ptqrlogin /
 * check_sig → authorize 链随功能删），本文件不再覆盖扫码登录。
 */
class QqClientTest {
    private lateinit var server: MockWebServer
    private lateinit var settings: FakeQqSettings
    private lateinit var client: QqClient

    private class FakeQqSettings : QqSettings {
        override var qqMusicId: String = ""
        override var qqMusicKey: String = ""
        override var qqEncryptUin: String = ""
        override var qqDeviceId: String = "0123456789abcdef0123456789abcdef"
        override var qqDeviceId2: String = "fedcba9876543210fedcba9876543210"
        override var qqAndroidId: String = "a1b2c3d4e5f6a1b2"
        override var neteaseEnabled: Boolean = true
        override var qqEnabled: Boolean = false
        // 0145：QIMEI 字段用真实后备字段（接口默认实现是空读/空写，
        // TTL 与自愈测试需要预置并断言落库结果）。
        override var qqQimei16: String = ""
        override var qqQimei36: String = ""
        override var qqImei: String = ""
        override var qqQimeiSavedAtMs: Long = 0L
        // 0147：刷新材料与过期字段用真实后备字段（落库/刷新用例要断言）。
        override var qqStrMusicId: String = ""
        override var qqOpenId: String = ""
        override var qqAccessToken: String = ""
        override var qqRefreshToken: String = ""
        override var qqRefreshKey: String = ""
        override var qqUnionId: String = ""
        override var qqExpiredAtSec: Long = 0L
        override var qqMusickeyCreateTimeSec: Long = 0L
        override var qqKeyExpiresInSec: Long = 0L
        override var qqLoginType: Int = 0
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        settings = FakeQqSettings()
        val base = server.url("/").toString().trimEnd('/')
        // 0145：QIMEI 端点也指向 MockWebServer——搜索前的懒注册不再
        // 真打 api.tencentmusic.com（readDispatcher 对非 musicu 路径
        // 回 404，注册优雅降级，不影响既有搜索用例）。
        client = QqClient(settings, QqHosts(base, base, base))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String): MockResponse =
        MockResponse().setBody(body).addHeader("Content-Type", "application/json")

    @Test
    fun getLoginUserInfoParsesProfile() = runBlocking {
        settings.qqMusicId = "123456"
        settings.qqMusicKey = "KEY123"
        var seenComm: JSONObject? = null
        var seenCookie: String? = null
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = JSONObject(request.body.readUtf8())
                seenComm = body.getJSONObject("comm")
                seenCookie = request.getHeader("Cookie")
                return json(
                    """{"code":0,"req_0":{"code":0,"data":{"NickName":"测试","Avatar":"https://x/avatar.jpg"}}}""",
                )
            }
        }
        val profile = client.getLoginUserInfo()
        assertEquals("测试", profile?.nickname)
        assertEquals("https://x/avatar.jpg", profile?.avatarUrl)
        assertEquals("123456", profile?.musicId)
        // Credential rides as comm qq/authst + cookies (L-1124 executor).
        assertEquals("123456", seenComm!!.getString("qq"))
        assertEquals("KEY123", seenComm!!.getString("authst"))
        assertTrue(seenCookie!!.contains("qm_keyst=KEY123"))
    }

    @Test
    fun getLoginUserInfoReturnsNullOnDeadCredential() = runBlocking {
        settings.qqMusicId = "123456"
        settings.qqMusicKey = "KEY123"
        // 先回 GetSession（登录态下 cgi() 的预取），再回真正的
        // GetLoginUserInfo（凭证已死，code 1000）。
        server.enqueue(json(sessionResponse()))
        server.enqueue(json("""{"code":0,"req_0":{"code":1000,"data":{}}}"""))
        assertNull(client.getLoginUserInfo())
    }

    @Test
    fun getLoginUserInfoReturnsNullWithoutCredential() = runBlocking {
        assertNull(client.getLoginUserInfo())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun clearSessionClearsCredential() {
        settings.qqMusicId = "123456"
        settings.qqMusicKey = "KEY123"
        client.clearSession()
        assertEquals("", settings.qqMusicId)
        assertEquals("", settings.qqMusicKey)
    }

    // ---- QQ playback (sixth round, QQ playback) ----

    @Test
    fun qqFileTiersForQualityMapping() {
        assertEquals("M500", qqFileTiersForQuality("standard").first().first)
        assertEquals("M800", qqFileTiersForQuality("higher").first().first)
        assertEquals("M800", qqFileTiersForQuality("exhigh").first().first)
        assertEquals("F000", qqFileTiersForQuality("lossless").first().first)
        assertEquals(".flac", qqFileTiersForQuality("lossless").first().second)
        assertEquals(3, qqFileTiersForQuality("lossless").size)
    }

    private fun loggedIn() {
        settings.qqMusicId = "123456"
        settings.qqMusicKey = "KEY123"
    }

    /** Fake GetVkey response: result + purl + sip, exactly the shape the Q0 spike saw. */
    private fun vkeyResponse(result: Int, purl: String, sip: List<String> = listOf("https://cdn.example.com/")): String {
        val sipJson = sip.joinToString(",", "[", "]") { "\"$it\"" }
        return """{"code":0,"req_0":{"code":0,"data":{"uin":"123456","sip":$sipJson,"midurlinfo":[{"songmid":"0039MnYb0qxYhV","filename":"M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3","purl":"$purl","vkey":"VK1","result":$result}]}}}"""
    }

    private fun musicuDispatcher(handler: (JSONObject) -> MockResponse): Dispatcher = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            if (!request.path!!.startsWith("/cgi-bin/musicu.fcg")) return MockResponse().setResponseCode(404)
            val body = JSONObject(request.body.readUtf8())
            // 0.1.14 第 9 条：登录态下 cgi() 会先取一次 GetSession（之后
            // 缓存），dispatcher 直接回合法 session，不进业务 handler。
            if (body.getJSONObject("req_0").getString("method") == "GetSession") return json(sessionResponse())
            return handler(body)
        }
    }

    @Test
    fun songUrlReturnsFullUrlOnSuccess() = runBlocking {
        loggedIn()
        val seenParams = mutableListOf<JSONObject>()
        server.dispatcher = musicuDispatcher { body ->
            seenParams.add(body.getJSONObject("req_0").getJSONObject("param"))
            json(vkeyResponse(0, "/M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK1&guid=G"))
        }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(
            QqSongUrlResult.Url("https://cdn.example.com/M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK1&guid=G"),
            result,
        )
        assertEquals(2, server.requestCount) // GetSession 预取（缓存一次）+ GetVkey
        val param = seenParams.single()
        // L-1124 get_song_urls param shape: uin = str_musicid, filename =
        // {prefix}{mid}{mid}{ext}, guid, songmid, songtype [0], ctx 0.
        assertEquals("123456", param.getString("uin"))
        assertEquals("M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3", param.getJSONArray("filename").getString(0))
        assertEquals("0039MnYb0qxYhV", param.getJSONArray("songmid").getString(0))
        assertEquals(0, param.getJSONArray("songtype").getInt(0))
        assertEquals(0, param.getInt("ctx"))
    }

    @Test
    fun songUrlReturnsNoPermissionOn104003() = runBlocking {
        loggedIn()
        server.dispatcher = musicuDispatcher { json(vkeyResponse(104003, "")) }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(QqSongUrlResult.NoPermission, result)
        // standard tries both tiers (M500, M800) before giving up.
        assertEquals(3, server.requestCount) // GetSession 预取 + 2 次 GetVkey
    }

    @Test
    fun songUrlFallsBackToLowerTier() = runBlocking {
        loggedIn()
        val filenames = mutableListOf<String>()
        server.dispatcher = musicuDispatcher { body ->
            val filename = body.getJSONObject("req_0").getJSONObject("param").getJSONArray("filename").getString(0)
            filenames.add(filename)
            if (filename.startsWith("F000")) json(vkeyResponse(104003, ""))
            else json(vkeyResponse(0, "/M8000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK2"))
        }
        val result = client.songUrl("0039MnYb0qxYhV", "lossless")
        assertEquals(
            QqSongUrlResult.Url("https://cdn.example.com/M8000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK2"),
            result,
        )
        assertEquals(listOf("F0000039MnYb0qxYhV0039MnYb0qxYhV.flac", "M8000039MnYb0qxYhV0039MnYb0qxYhV.mp3"), filenames)
    }

    @Test
    fun songUrlReturnsUnavailableOnEmptyPurl() = runBlocking {
        loggedIn()
        server.dispatcher = musicuDispatcher { json(vkeyResponse(0, "")) }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(QqSongUrlResult.Unavailable(0), result)
    }

    @Test
    fun songUrlReturnsNotLoggedInWithoutCredential() = runBlocking {
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(QqSongUrlResult.NotLoggedIn, result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun songUrlUsesCdnDispatchWhenSipEmpty() = runBlocking {
        loggedIn()
        server.dispatcher = musicuDispatcher { body ->
            when (body.getJSONObject("req_0").getString("module")) {
                "music.vkey.GetVkey" -> json(vkeyResponse(0, "/M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK1", sip = emptyList()))
                "music.audioCdnDispatch.cdnDispatch" -> json(
                    """{"code":0,"req_0":{"code":0,"data":{"sip":["https://dispatch.example.com/"]}}}""",
                )
                else -> MockResponse().setResponseCode(404)
            }
        }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(
            QqSongUrlResult.Url("https://dispatch.example.com/M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK1"),
            result,
        )
        assertEquals(3, server.requestCount) // GetSession 预取 + GetVkey + CdnDispatch
    }

    // ---- 0147：播放不了修复（media_mid 文件名 / 凭证刷新 / 过期归类） ----

    @Test
    fun qqFilenameForUsesMediaMidWhenPresent() {
        // L-1124 主分支：有 media_mid 用它；0147 探针 30/30 首歌皆有且不同于 songmid。
        assertEquals("M500003Qui1q2u1Zho.mp3", qqFilenameFor("M500", ".mp3", "0039MnYb0qxYhV", "003Qui1q2u1Zho"))
        assertEquals("F000003Qui1q2u1Zho.flac", qqFilenameFor("F000", ".flac", "0039MnYb0qxYhV", "003Qui1q2u1Zho"))
        // 无 media_mid 才回退双写（L-1124 回退分支）。
        assertEquals("M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3", qqFilenameFor("M500", ".mp3", "0039MnYb0qxYhV", ""))
    }

    @Test
    fun parseQqSongCapturesMediaMid() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.search.SearchCgiService/DoSearchForQQMusicMobile" to
                    cgiOk("""{"body":{"item_song":[${qqSongJson()}]}}"""),
            ),
        )
        val songs = client.searchSongs("晴天")
        assertEquals(1, songs.size)
        assertEquals("003Qui1q2u1Zho", songs[0].mediaMid)
    }

    @Test
    fun songUrlUsesMediaMidFilenameAndStrMusicIdUin() = runBlocking {
        loggedIn()
        settings.qqStrMusicId = "0123456"
        val seenParams = mutableListOf<JSONObject>()
        server.dispatcher = musicuDispatcher { body ->
            seenParams.add(body.getJSONObject("req_0").getJSONObject("param"))
            json(vkeyResponse(0, "/M500003Qui1q2u1Zho.mp3?vkey=VK1"))
        }
        val result = client.songUrl("0039MnYb0qxYhV", "standard", mediaMid = "003Qui1q2u1Zho")
        assertTrue(result is QqSongUrlResult.Url)
        val param = seenParams.single()
        assertEquals("M500003Qui1q2u1Zho.mp3", param.getJSONArray("filename").getString(0))
        // L-1124：uin = str_musicid（落库后取落库值，不再回退 musicid）。
        assertEquals("0123456", param.getString("uin"))
    }

    @Test
    fun qqCredentialExpiredPureBoundaries() {
        val unknown = QqCredential("1", "K")
        assertEquals(false, qqCredentialExpired(unknown, Long.MAX_VALUE / 1000))
        val cred = QqCredential("1", "K", musickeyCreateTimeSec = 1_000, keyExpiresInSec = 100)
        assertEquals(false, qqCredentialExpired(cred, 1_099))
        assertEquals(true, qqCredentialExpired(cred, 1_100))
        assertEquals(true, qqCredentialExpired(cred, 2_000))
    }

    @Test
    fun qqRefreshParamBranches() {
        // 无材料 → null（存量登录只能重登补存）。
        assertNull(qqRefreshParam(QqCredential("123456", "KEY123")))
        val base = QqCredential(
            "123456", "KEY123", strMusicId = "0123456", openId = "OID", accessToken = "AT",
            refreshToken = "RT", refreshKey = "RK", unionId = "UID", expiredAtSec = 999,
        )
        val qq = qqRefreshParam(base.copy(loginType = 2))!!
        assertEquals(2, qq.getInt("loginMode"))
        assertEquals(123456L, qq.getLong("musicid"))
        assertEquals(999L, qq.getLong("expired_in"))
        assertEquals("AT", qq.getString("access_token"))
        assertTrue(!qq.has("str_musicid"))
        val wx = qqRefreshParam(base.copy(loginType = 1))!!
        assertEquals("0123456", wx.getString("str_musicid"))
        assertTrue(!wx.has("access_token"))
        val other = qqRefreshParam(base.copy(loginType = 0))!!
        assertTrue(other.has("str_musicid") && other.has("access_token") && other.has("musicid"))
    }

    @Test
    fun qqInferLoginTypeRules() {
        assertEquals(5, qqInferLoginType("KEY", 5))
        assertEquals(1, qqInferLoginType("W_X_ABC", 0))
        assertEquals(2, qqInferLoginType("KEY123", 0))
    }

    /** 让下一次 UrlGetVkey 先回鉴权过期码、刷新成功、第二次取链成功。 */
    @Test
    fun songUrlRefreshesAndRetriesOnAuthExpiredCode() = runBlocking {
        loggedIn()
        settings.qqRefreshKey = "RK1"
        settings.qqRefreshToken = "RT1"
        settings.qqOpenId = "OID1"
        settings.qqLoginType = 2
        var vkeyCalls = 0
        var refreshParam: JSONObject? = null
        var refreshComm: JSONObject? = null
        server.dispatcher = musicuDispatcher { body ->
            val req0 = body.getJSONObject("req_0")
            when (req0.getString("method")) {
                "UrlGetVkey" -> {
                    vkeyCalls++
                    if (vkeyCalls == 1) json("""{"code":0,"req_0":{"code":1000,"data":{}}}""")
                    else json(vkeyResponse(0, "/M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK9"))
                }
                "Login" -> {
                    refreshParam = req0.getJSONObject("param")
                    refreshComm = body.getJSONObject("comm")
                    json("""{"code":0,"req_0":{"code":0,"data":{"musicid":123456,"musickey":"KEY999","str_musicid":"123456","refresh_key":"RK2","musickeyCreateTime":1000,"keyExpiresIn":3600}}}""")
                }
                else -> MockResponse().setResponseCode(404)
            }
        }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(
            QqSongUrlResult.Url("https://cdn.example.com/M5000039MnYb0qxYhV0039MnYb0qxYhV.mp3?vkey=VK9"),
            result,
        )
        assertEquals(2, vkeyCalls)
        // 刷新请求形状：loginMode=2 + comm tmeLoginType=loginType。
        assertEquals(2, refreshParam!!.getInt("loginMode"))
        assertEquals("RK1", refreshParam!!.getString("refresh_key"))
        assertEquals(2, refreshComm!!.getInt("tmeLoginType"))
        // 新凭证全量落库。
        assertEquals("KEY999", settings.qqMusicKey)
        assertEquals("RK2", settings.qqRefreshKey)
        assertEquals(1000L, settings.qqMusickeyCreateTimeSec)
        assertEquals(3600L, settings.qqKeyExpiresInSec)
    }

    @Test
    fun songUrlReturnsCredentialExpiredWhenRefreshRejected() = runBlocking {
        loggedIn()
        settings.qqRefreshKey = "RK1"
        settings.qqLoginType = 2
        server.dispatcher = musicuDispatcher { body ->
            when (body.getJSONObject("req_0").getString("method")) {
                "UrlGetVkey" -> json("""{"code":0,"req_0":{"code":104401,"data":{}}}""")
                "Login" -> json("""{"code":0,"req_0":{"code":1000,"data":{}}}""")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(QqSongUrlResult.CredentialExpired, result)
    }

    @Test
    fun songUrlReturnsCredentialExpiredWithoutRefreshMaterial() = runBlocking {
        loggedIn() // 存量登录：只有 musicid/musickey，无刷新材料
        var loginCalls = 0
        server.dispatcher = musicuDispatcher { body ->
            when (body.getJSONObject("req_0").getString("method")) {
                "UrlGetVkey" -> json("""{"code":0,"req_0":{"code":1000,"data":{}}}""")
                "Login" -> { loginCalls++; MockResponse().setResponseCode(404) }
                else -> MockResponse().setResponseCode(404)
            }
        }
        val result = client.songUrl("0039MnYb0qxYhV", "standard")
        assertEquals(QqSongUrlResult.CredentialExpired, result)
        assertEquals(0, loginCalls) // 无材料不发刷新请求，直接归类过期
    }

    @Test
    fun credentialDeadReadsBusinessCode() = runBlocking {
        loggedIn()
        server.enqueue(json(sessionResponse()))
        server.enqueue(json("""{"code":0,"req_0":{"code":1000,"data":{}}}"""))
        assertEquals(true, client.credentialDead())
        // GetSession 在 client 内已缓存，第二次只发 GetLoginUserInfo 一条。
        server.enqueue(json("""{"code":0,"req_0":{"code":0,"data":{}}}"""))
        assertEquals(false, client.credentialDead())
    }

    @Test
    fun phoneAuthorizePersistsRefreshMaterial() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (!request.path!!.startsWith("/cgi-bin/musicu.fcg")) return MockResponse().setResponseCode(404)
                return json(
                    """{"code":0,"req_0":{"code":0,"data":{"musicid":123456,"musickey":"KEY123","str_musicid":"123456","openid":"OID9","access_token":"AT9","refresh_token":"RT9","refresh_key":"RK9","unionid":"UID9","expired_at":2000000000,"musickeyCreateTime":1900000000,"keyExpiresIn":86400,"loginType":2}}}""",
                )
            }
        }
        client.phoneAuthorize("13812345678", "123456")
        assertEquals("OID9", settings.qqOpenId)
        assertEquals("AT9", settings.qqAccessToken)
        assertEquals("RT9", settings.qqRefreshToken)
        assertEquals("RK9", settings.qqRefreshKey)
        assertEquals("UID9", settings.qqUnionId)
        assertEquals("123456", settings.qqStrMusicId)
        assertEquals(2000000000L, settings.qqExpiredAtSec)
        assertEquals(1900000000L, settings.qqMusickeyCreateTimeSec)
        assertEquals(86400L, settings.qqKeyExpiresInSec)
        assertEquals(2, settings.qqLoginType)
    }

    @Test
    fun lyricCgiDecryptsLyricTransRoma() = runBlocking {
        // 0.1.15, item 5: CGI 首选，lyric/trans/roma 三个加密 hex 字段
        // 各自解密。手头只有晴天 qrc=0 这一份真实密文，trans/roma
        // 也用同一份密文，只为证明三字段都走了解密 + 路由（中文歌
        // 的 trans/roma 本来就是空串）。0129 起请求参数 qrc=1，但
        // 本夹具解密后是明文 LRC——正好同时覆盖内容嗅探回退路径
        // （服务端无 QRC 的歌同样走这里进 lrc）。
        val hex = javaClass.classLoader!!.getResourceAsStream("qq-lyric-qrc0-hex.txt")!!
            .bufferedReader(Charsets.UTF_8).readText().trim()
        val cgiBody = JSONObject().put("code", 0).put(
            "req_0",
            JSONObject().put("code", 0).put(
                "data",
                JSONObject().put("lyric", hex).put("trans", hex).put("roma", hex),
            ),
        ).toString()
        server.enqueue(json(cgiBody))
        val payload = client.lyric("0039MnYb0qxYhV")
        assertTrue(payload.lrc!!.startsWith("[ti:晴天]"))
        assertEquals(1388, payload.lrc!!.length)
        assertEquals(payload.lrc, payload.tlyric)
        assertEquals(payload.lrc, payload.romalrc)
        assertNull(payload.qrc)
        assertEquals(1, server.requestCount) // CGI 命中，不走网页回退
        val req = server.takeRequest()
        assertTrue(req.path!!.startsWith("/cgi-bin/musicu.fcg"))
        val req0 = JSONObject(req.body.readUtf8()).getJSONObject("req_0")
        assertEquals("music.musichallSong.PlayLyricInfo", req0.getString("module"))
        assertEquals("GetPlayLyricInfo", req0.getString("method"))
        val param = req0.getJSONObject("param")
        assertEquals(1, param.getInt("crypt"))
        assertEquals(1, param.getInt("qrc"))
        assertEquals(1, param.getInt("roma"))
        assertEquals(1, param.getInt("trans"))
        assertEquals(1, param.getInt("type"))
        assertEquals("0039MnYb0qxYhV", param.getString("songMid"))
    }

    @Test
    fun lyricCgiQrc1LandsInQrcField() = runBlocking {
        // 本轮（0129）：qrc=1 的真实密文（晴天 QRC）解密后是 QRC
        // XML，按嗅探进 payload.qrc、lrc 保持 null；trans/roma 同
        // 密文只为证明三字段各自解密、roma 原样透传 XML。
        val hex = javaClass.classLoader!!.getResourceAsStream("qq-lyric-qrc1-hex.txt")!!
            .bufferedReader(Charsets.UTF_8).readText().trim()
        val cgiBody = JSONObject().put("code", 0).put(
            "req_0",
            JSONObject().put("code", 0).put(
                "data",
                JSONObject().put("lyric", hex).put("trans", hex).put("roma", hex),
            ),
        ).toString()
        server.enqueue(json(cgiBody))
        val payload = client.lyric("0039MnYb0qxYhV")
        assertNull(payload.lrc)
        assertTrue(payload.qrc!!.startsWith("<?xml"))
        assertTrue(payload.qrc!!.contains("LyricContent"))
        assertEquals(payload.qrc, payload.tlyric)
        assertEquals(payload.qrc, payload.romalrc)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun lyricFallsBackToWebGetWhenCgiFails() = runBlocking {
        // CGI 业务码非 0 → 回退网页 GET（明文 base64 LRC + trans 进 tlyric）。
        server.enqueue(json("""{"code":0,"req_0":{"code":1000,"data":{}}}"""))
        val lrc = "[00:00.00]晴天 - 周杰伦\n[00:02.25]词：周杰伦\n"
        val tr = "[00:00.00]Sunny Day\n"
        val b64 = java.util.Base64.getEncoder().encodeToString(lrc.toByteArray(Charsets.UTF_8))
        val b64tr = java.util.Base64.getEncoder().encodeToString(tr.toByteArray(Charsets.UTF_8))
        server.enqueue(json("""{"retcode":0,"code":0,"subcode":0,"lyric":"$b64","trans":"$b64tr"}"""))
        val payload = client.lyric("0039MnYb0qxYhV")
        assertEquals(lrc, payload.lrc)
        assertEquals(tr, payload.tlyric)
        assertNull(payload.yrc)
        assertEquals(2, server.requestCount)
        val cgiReq = server.takeRequest()
        assertTrue(cgiReq.path!!.startsWith("/cgi-bin/musicu.fcg"))
        val webReq = server.takeRequest()
        assertTrue(webReq.path!!.startsWith("/lyric/fcgi-bin/fcg_query_lyric_new.fcg?"))
        assertTrue(webReq.path!!.contains("songmid=0039MnYb0qxYhV"))
        assertTrue(webReq.path!!.contains("format=json"))
        assertTrue(webReq.path!!.contains("nobase64=0"))
    }

    @Test
    fun lyricFallsBackToWebGetWhenCgiLyricEmpty() = runBlocking {
        // CGI code 0 但 lyric 字段为空 → 回退网页 GET；网页也无歌词 → 空 payload。
        server.enqueue(json("""{"code":0,"req_0":{"code":0,"data":{"lyric":"","trans":"","roma":""}}}"""))
        server.enqueue(json("""{"retcode":-1,"code":0,"subcode":0,"lyric":"","trans":""}"""))
        val payload = client.lyric("0039MnYb0qxYhV")
        assertNull(payload.lrc)
        assertNull(payload.yrc)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun lyricDecodesBase64Lrc() = runBlocking {
        // 0.1.15 前的行为仍在：CGI 失败时网页 GET 的 base64 LRC 照常解码。
        server.enqueue(json("""{"code":0,"req_0":{"code":1000,"data":{}}}"""))
        val lrc = "[00:00.00]晴天 - 周杰伦\n[00:02.25]词：周杰伦\n"
        val b64 = java.util.Base64.getEncoder().encodeToString(lrc.toByteArray(Charsets.UTF_8))
        server.enqueue(json("""{"retcode":0,"code":0,"subcode":0,"lyric":"$b64","trans":""}"""))
        val payload = client.lyric("0039MnYb0qxYhV")
        assertEquals(lrc, payload.lrc)
        assertNull(payload.yrc)
        server.takeRequest() // CGI
        val req = server.takeRequest()
        assertTrue(req.path!!.startsWith("/lyric/fcgi-bin/fcg_query_lyric_new.fcg?"))
        assertTrue(req.path!!.contains("songmid=0039MnYb0qxYhV"))
        assertTrue(req.path!!.contains("format=json"))
        assertTrue(req.path!!.contains("nobase64=0"))
    }

    @Test
    fun lyricReturnsEmptyPayloadWhenNoLyric() = runBlocking {
        server.enqueue(json("""{"code":0,"req_0":{"code":0,"data":{"lyric":"","trans":"","roma":""}}}"""))
        server.enqueue(json("""{"retcode":-1,"code":0,"subcode":0,"lyric":"","trans":""}"""))
        val payload = client.lyric("0039MnYb0qxYhV")
        assertNull(payload.lrc)
        assertNull(payload.yrc)
    }

    // ---- read APIs (sixth round, batch 2: dual-source display) ----

    private fun qqSongJson(mid: String = "0039MnYb0qxYhV", name: String = "晴天", singerMid: String = "0025NhlN2yWrP4"): String =
        """{"songmid":"$mid","songname":"$name","singer":[{"id":4721,"mid":"$singerMid","name":"周杰伦"}],"album":{"mid":"002eFUFm2XYZ7z","name":"叶惠美"},"interval":269,"file":{"media_mid":"003Qui1q2u1Zho"}}"""

    /** Routes musicu.fcg calls by module/method to canned responses; records the last req_0. */
    private fun readDispatcher(responses: Map<String, String>, seen: MutableList<JSONObject> = mutableListOf()): Dispatcher =
        object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (!request.path!!.startsWith("/cgi-bin/musicu.fcg")) return MockResponse().setResponseCode(404)
                val req0 = JSONObject(request.body.readUtf8()).getJSONObject("req_0")
                val key = req0.getString("module") + "/" + req0.getString("method")
                // 0.1.14 第 9 条：登录态下 cgi() 会先取一次 GetSession（之后
                // 缓存），直接回合法 session，不记入 seen。
                if (key == "music.getSession.session/GetSession") return json(sessionResponse())
                seen += req0
                val body = responses[key] ?: return MockResponse().setResponseCode(404)
                return json(body)
            }
        }

    private fun cgiOk(dataJson: String): String = """{"code":0,"req_0":{"code":0,"data":$dataJson}}"""

    /** GetSession 的合法响应：data.session.uid/sid（cgiRaw 返回 req_0）。 */
    private fun sessionResponse(): String = cgiOk("""{"session":{"uid":"UID123","sid":"SID123"}}""")

    @Test
    fun searchSongsParsesItemSongAndSendsType0() = runBlocking {
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.search.SearchCgiService/DoSearchForQQMusicMobile" to
                    cgiOk("""{"body":{"item_song":[${qqSongJson()}]}}"""),
            ),
            seen,
        )
        val songs = client.searchSongs("晴天")
        assertEquals(1, songs.size)
        val song = songs[0]
        assertEquals("晴天", song.name)
        assertEquals("周杰伦", song.artistText)
        assertEquals("叶惠美", song.albumName)
        assertEquals(269_000L, song.durationMs)
        assertEquals(com.tokimusic.app.data.model.MusicSource.QQ, song.source)
        assertEquals("0039MnYb0qxYhV", song.sourceId)
        assertTrue(song.picUrl.contains("002eFUFm2XYZ7z"))
        val req0 = seen.single()
        assertEquals("music.search.SearchCgiService", req0.getString("module"))
        assertEquals("DoSearchForQQMusicMobile", req0.getString("method"))
        val param = req0.getJSONObject("param")
        assertEquals("晴天", param.getString("query"))
        assertEquals(0, param.getInt("search_type"))
        assertTrue(param.getString("searchid").startsWith("QQMusicSearch"))
    }

    @Test
    fun searchArtistsParsesSingerList() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.search.SearchCgiService/DoSearchForQQMusicMobile" to
                    cgiOk("""{"body":{"singer":[{"mid":"0025NhlN2yWrP4","name":"周杰伦","singerPic":"https://example.com/singer.jpg"}]}}"""),
            ),
        )
        val artists = client.searchArtists("周杰伦")
        assertEquals(1, artists.size)
        assertEquals("0025NhlN2yWrP4", artists[0].mid)
        assertEquals("周杰伦", artists[0].name)
        assertEquals("https://example.com/singer.jpg", artists[0].picUrl)
    }

    @Test
    fun searchPlaylistsParsesItemSonglistWithSyntheticId() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.search.SearchCgiService/DoSearchForQQMusicMobile" to
                    cgiOk("""{"body":{"item_songlist":[{"dissid":7039749142,"dissname":"华语流行","imgurl":"https://example.com/cover.jpg","song_cnt":50}]}}"""),
            ),
        )
        val playlists = client.searchPlaylists("华语")
        assertEquals(1, playlists.size)
        val pl = playlists[0]
        assertEquals("华语流行", pl.name)
        assertEquals("https://example.com/cover.jpg", pl.coverUrl)
        assertEquals(50, pl.trackCount)
        assertEquals(com.tokimusic.app.data.model.MusicSource.QQ, pl.source)
        assertEquals("7039749142", pl.sourceId)
        assertEquals(com.tokimusic.app.data.model.QqPlaylistIds.dissPlaylistId(7039749142L), pl.id)
        assertTrue(pl.id < 0)
    }

    // ---- 0145: QIMEI TTL + 搜索 2001 自愈 ----
    //
    // 探针实测（2026-12-10，本机机房 IP）：新鲜 q36 搜歌 code 0 出
    // 结果；无效 q36 搜歌 code 2001、零结果——旧实现丢弃业务码，
    // 2001 被吞成「成功但零结果」，且 q36 永不刷新，QQ 歌曲搜索
    // 自此永久归零。下面四个用例锁住修复行为。

    /** QIMEI 注册成功响应（parseResponse 的实测形状：外层 data 是 JSON 字符串）。 */
    private fun qimeiOkBody(q16: String, q36: String): String {
        val inner = JSONObject().put("q16", q16).put("q36", q36)
        val mid = JSONObject().put("code", 0).put("data", inner)
        return JSONObject().put("code", 0).put("data", mid.toString()).toString()
    }

    @Test
    fun searchSongsSelfHealsOnRiskControl2001() = runBlocking {
        // q36 在 TTL 内（排除过期路径），但服务端已作废它：首搜 2001。
        settings.qqQimei36 = "STALE_Q36"
        settings.qqQimeiSavedAtMs = System.currentTimeMillis()
        var qimeiHits = 0
        val searchQimeis = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.startsWith("/tme/trpc/proxy")) {
                    qimeiHits++
                    return json(qimeiOkBody("NEW16", "NEW36"))
                }
                val comm = JSONObject(request.body.readUtf8()).getJSONObject("comm")
                val q36 = comm.optString("QIMEI36")
                searchQimeis += q36
                return if (q36 == "NEW36") {
                    json(cgiOk("""{"body":{"item_song":[${qqSongJson()}]}}"""))
                } else {
                    json("""{"code":0,"req_0":{"code":2001,"data":{"body":{}}}}""")
                }
            }
        }
        val songs = client.searchSongs("晴天")
        assertEquals(1, songs.size)
        assertEquals("NEW36", settings.qqQimei36)
        assertEquals(1, qimeiHits)
        assertEquals(listOf("STALE_Q36", "NEW36"), searchQimeis)
    }

    @Test
    fun searchSongsThrowsApiCodeOnPersistentRiskControl() = runBlocking {
        settings.qqQimei36 = "STALE_Q36"
        settings.qqQimeiSavedAtMs = System.currentTimeMillis()
        var searchHits = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.startsWith("/tme/trpc/proxy")) {
                    return json(qimeiOkBody("NEW16", "NEW36"))
                }
                searchHits++
                return json("""{"code":0,"req_0":{"code":2001,"data":{"body":{}}}}""")
            }
        }
        try {
            client.searchSongs("晴天")
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(2001, e.apiCode)
        }
        // 初试 + 自愈重试一次就停，不无限循环。
        assertEquals(2, searchHits)
    }

    @Test
    fun searchSongsSkipsRegistrationWhileQimeiFresh() = runBlocking {
        settings.qqQimei36 = "FRESH_Q36"
        settings.qqQimeiSavedAtMs = System.currentTimeMillis()
        var qimeiHits = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.startsWith("/tme/trpc/proxy")) {
                    qimeiHits++
                    return json(qimeiOkBody("NEW16", "NEW36"))
                }
                return json(cgiOk("""{"body":{"item_song":[${qqSongJson()}]}}"""))
            }
        }
        val songs = client.searchSongs("晴天")
        assertEquals(1, songs.size)
        assertEquals(0, qimeiHits)
        assertEquals("FRESH_Q36", settings.qqQimei36)
    }

    @Test
    fun searchSongsReregistersWhenQimeiCacheStale() = runBlocking {
        // 存量用户形态：有 q36 但注册已超过 TTL（或根本没有时间戳）。
        settings.qqQimei36 = "OLD_Q36"
        settings.qqQimeiSavedAtMs = System.currentTimeMillis() - QqQimei.CACHE_TTL_MS - 1
        var qimeiHits = 0
        val searchQimeis = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.startsWith("/tme/trpc/proxy")) {
                    qimeiHits++
                    return json(qimeiOkBody("NEW16", "NEW36"))
                }
                val comm = JSONObject(request.body.readUtf8()).getJSONObject("comm")
                searchQimeis += comm.optString("QIMEI36")
                return json(cgiOk("""{"body":{"item_song":[${qqSongJson()}]}}"""))
            }
        }
        val songs = client.searchSongs("晴天")
        assertEquals(1, songs.size)
        assertEquals(1, qimeiHits)
        // 首次搜索发出前就已完成重注册，请求带的是新 q36。
        assertEquals(listOf("NEW36"), searchQimeis)
    }

    @Test
    fun toplistFlattensGroups() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musicToplist.Toplist/GetAll" to cgiOk(
                    """{"group":[{"groupId":1,"groupName":"巅峰榜","toplist":[{"topId":4,"title":"巅峰榜·流行指数","frontPicUrl":"https://example.com/top.jpg","totalNum":100}]},{"groupId":2,"groupName":"地区榜","toplist":[{"topId":26,"title":"巅峰榜·热歌","frontPicUrl":"https://example.com/top2.jpg","totalNum":50}]}]}""",
                ),
            ),
        )
        val lists = client.toplist()
        assertEquals(2, lists.size)
        assertEquals("巅峰榜·流行指数", lists[0].name)
        assertEquals(com.tokimusic.app.data.model.QqPlaylistIds.toplistId(4L), lists[0].id)
        assertEquals("巅峰榜·热歌", lists[1].name)
        assertEquals(com.tokimusic.app.data.model.QqPlaylistIds.toplistId(26L), lists[1].id)
    }

    @Test
    fun toplistDetailReadsSongInfoList() = runBlocking {
        val body = """{"code":0,"req_0":{"code":0,"data":{"topId":4,"title":"巅峰榜·流行指数"},"songInfoList":[${qqSongJson()}]}}"""
        server.dispatcher = readDispatcher(
            mapOf("music.musicToplist.Toplist/GetDetail" to body),
        )
        val (title, songs) = client.toplistDetail(4L)
        assertEquals("巅峰榜·流行指数", title)
        assertEquals(1, songs.size)
        assertEquals("晴天", songs[0].name)
    }

    @Test
    fun recommendPlaylistsReadsListPlaylistBasic() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.playlist.PlaylistSquare/GetRecommendFeed" to cgiOk(
                    """{"List":[{"Playlist":{"basic":{"dissid":7039749142,"dissname":"华语流行","cover":{"default_url":"https://example.com/cover.jpg"},"song_cnt":50,"creator":{"nick":"QQ音乐"}}}}]}""",
                ),
            ),
        )
        val playlists = client.recommendPlaylists()
        assertEquals(1, playlists.size)
        assertEquals("华语流行", playlists[0].name)
        assertEquals("https://example.com/cover.jpg", playlists[0].coverUrl)
        assertEquals("QQ音乐", playlists[0].creatorName)
        assertEquals(50, playlists[0].trackCount)
    }

    @Test
    fun recommendPlaylistsReadsTidAsId() = runBlocking {
        // 0.1.14 第 9 条：推荐歌单 basic 里的歌单 id 键是 tid（实测
        // basic.tid=7572223780，无 dissid/id），之前只认 dissid/id，
        // 25 条推荐歌单全被丢弃，主页 QQ 歌单区一直是空的。
        server.dispatcher = readDispatcher(
            mapOf(
                "music.playlist.PlaylistSquare/GetRecommendFeed" to cgiOk(
                    """{"List":[{"Playlist":{"basic":{"tid":7572223780,"title":"抖音热歌","cover":{"default_url":"https://example.com/cover.jpg"},"song_cnt":543,"creator":{"nick":"今晚打老虎"}}}}]}""",
                ),
            ),
        )
        val playlists = client.recommendPlaylists()
        assertEquals(1, playlists.size)
        assertEquals("抖音热歌", playlists[0].name)
        assertEquals("7572223780", playlists[0].sourceId)
        assertEquals("https://example.com/cover.jpg", playlists[0].coverUrl)
        assertEquals(543, playlists[0].trackCount)
    }

    @Test
    fun contentCallsAttachStoredCredentialAndSession() = runBlocking {
        // 0.1.14 第 9 条：L-1124 给每次 CGI 调用都带 session（uid/sid）
        // 与登录凭证（comm qq/authst + Cookie），之前内容请求全是匿名
        // 的。登录态下推荐请求应带上凭证与 session，且 session 只取一次
        // （第二次调用不再发 GetSession）。
        loggedIn()
        val comms = mutableListOf<JSONObject>()
        val cookies = mutableListOf<String?>()
        val methods = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (!request.path!!.startsWith("/cgi-bin/musicu.fcg")) return MockResponse().setResponseCode(404)
                val root = JSONObject(request.body.readUtf8())
                val req0 = root.getJSONObject("req_0")
                comms += root.getJSONObject("comm")
                cookies += request.getHeader("Cookie")
                methods += req0.getString("method")
                return when (req0.getString("method")) {
                    "GetSession" -> json(cgiOk("""{"session":{"uid":"UID123","sid":"SID123"}}"""))
                    "GetRecommendFeed" -> json(cgiOk("""{"List":[{"Playlist":{"basic":{"tid":7572223780,"title":"抖音热歌","cover":{"default_url":"https://example.com/c.jpg"},"song_cnt":1,"creator":{"nick":"x"}}}}]}"""))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        val first = client.recommendPlaylists()
        val second = client.recommendPlaylists()
        assertEquals(1, first.size)
        assertEquals(1, second.size)
        assertEquals(1, methods.count { it == "GetSession" })
        assertEquals(2, methods.count { it == "GetRecommendFeed" })
        val sessionComm = comms[0]
        assertTrue(!sessionComm.has("qq"))
        val contentComm = comms[1]
        assertEquals("123456", contentComm.getString("qq"))
        assertEquals("KEY123", contentComm.getString("authst"))
        assertEquals("UID123", contentComm.getString("uid"))
        assertEquals("SID123", contentComm.getString("sid"))
        assertTrue(cookies[1]!!.contains("qm_keyst=KEY123"))
        assertTrue(cookies[1]!!.contains("qqmusic_key=KEY123"))
    }

    @Test
    fun loginExchangeDoesNotAttachStoredCredential() = runBlocking {
        // 0.1.14 第 9 条：登录换凭证走全新 scope，不带旧凭证——否则
        // 已登录时重新登录会把失效的旧凭证发给 LoginServer。
        loggedIn()
        var comm: JSONObject? = null
        server.dispatcher = musicuDispatcher { body ->
            comm = body.getJSONObject("comm")
            json("""{"code":0,"req_0":{"code":0,"data":{}}}""")
        }
        client.sendPhoneAuthCode("13812345678")
        assertTrue(!comm!!.has("qq"))
        assertTrue(!comm!!.has("authst"))
    }

    @Test
    fun recommendNewSongsReadsSonglist() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "newsong.NewSongServer/get_new_song_info" to cgiOk("""{"songlist":[${qqSongJson()}] }"""),
            ),
        )
        val songs = client.recommendNewSongs()
        assertEquals(1, songs.size)
        assertEquals("晴天", songs[0].name)
        assertEquals(com.tokimusic.app.data.model.MusicSource.QQ, songs[0].source)
    }

    @Test
    fun playlistDetailReadsDirinfoAndSonglist() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.srfDissInfo.DissInfo/CgiGetDiss" to cgiOk(
                    """{"dirinfo":{"dissname":"华语流行","creator":{"nick":"QQ音乐"}},"songlist":[${qqSongJson()}] ,"songlist_size":1,"total_song_num":100,"hasmore":1}""",
                ),
            ),
        )
        val (playlist, songs) = client.playlistDetail(7039749142L)
        assertEquals("华语流行", playlist.name)
        assertEquals("QQ音乐", playlist.creatorName)
        assertEquals(100, playlist.trackCount)
        assertEquals(1, songs.size)
        assertEquals("晴天", songs[0].name)
    }

    @Test
    fun parseQqSongSkipsRowsWithoutMid() {
        assertNull(client.parseQqSong(JSONObject("""{"songname":"无 mid"}""")))
        assertTrue(client.parseQqSong(JSONObject(qqSongJson())) != null)
    }

    // ---- 0.1.12：手机号短信登录 + QQ音乐 App 扫码登录 ----

    @Test
    fun isValidCnPhoneAcceptsOnly11DigitNumbersStartingWith1() {
        assertTrue(isValidCnPhone("13812345678"))
        assertTrue(!isValidCnPhone("1381234567")) // 10 位
        assertTrue(!isValidCnPhone("138123456789")) // 12 位
        assertTrue(!isValidCnPhone("23812345678")) // 非 1 开头
        assertTrue(!isValidCnPhone("1381234567a")) // 含字母
        assertTrue(!isValidCnPhone(""))
    }

    @Test
    fun qqLoginCodeMessageMapsKnownCodes() {
        assertNull(qqLoginCodeMessage(0))
        assertEquals("验证码错误", qqLoginCodeMessage(20271))
        assertEquals("账号已被封禁", qqLoginCodeMessage(20450))
        assertEquals("登录设备数量超限", qqLoginCodeMessage(20279))
        assertEquals("操作过于频繁，请稍后再试", qqLoginCodeMessage(104604))
        assertNull(qqLoginCodeMessage(999999))
    }

    @Test
    fun sendPhoneAuthCodeReturnsSentOnCode0() = runBlocking {
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf("music.login.LoginServer/SendPhoneAuthCode" to """{"code":0,"req_0":{"code":0,"data":{}}}"""),
            seen,
        )
        assertEquals(QqPhoneAuthResult.Sent, client.sendPhoneAuthCode("13812345678"))
        val req0 = seen.single()
        assertEquals("SendPhoneAuthCode", req0.getString("method"))
        val param = req0.getJSONObject("param")
        assertEquals("qqmusic", param.getString("tmeAppid"))
        assertEquals("86", param.getString("areaCode"))
        assertEquals("13812345678", param.getString("phoneNo"))
        // comm 由 musicuDispatcher 的 body 断言：tmeLoginMethod=3（见 sendPhoneAuthCodeRequestCarriesLoginMethod3）。
    }

    @Test
    fun sendPhoneAuthCodeRequestCarriesLoginMethod3() = runBlocking {
        var comm: JSONObject? = null
        server.dispatcher = musicuDispatcher { body ->
            comm = body.getJSONObject("comm")
            json("""{"code":0,"req_0":{"code":0,"data":{}}}""")
        }
        client.sendPhoneAuthCode("13812345678")
        assertEquals(3, comm!!.getInt("tmeLoginMethod"))
    }

    @Test
    fun sendPhoneAuthCodeReturnsCaptchaWithSecurityUrl() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.login.LoginServer/SendPhoneAuthCode" to
                    """{"code":0,"req_0":{"code":20276,"data":{"securityURL":"https://x.example.com/captcha"}}}""",
            ),
        )
        val result = client.sendPhoneAuthCode("13812345678")
        assertEquals(QqPhoneAuthResult.Captcha("https://x.example.com/captcha"), result)
    }

    @Test
    fun sendPhoneAuthCodeReturnsFrequencyOn100001() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.login.LoginServer/SendPhoneAuthCode" to
                    """{"code":0,"req_0":{"code":100001,"data":{}}}""",
            ),
        )
        assertEquals(QqPhoneAuthResult.Frequency, client.sendPhoneAuthCode("13812345678"))
    }

    @Test
    fun sendPhoneAuthCodeThrowsOnOtherCode() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.login.LoginServer/SendPhoneAuthCode" to
                    """{"code":0,"req_0":{"code":20261,"data":{}}}""",
            ),
        )
        val failure = runCatching { client.sendPhoneAuthCode("13812345678") }.exceptionOrNull()
        assertTrue(failure is ApiException)
        assertTrue(failure!!.message!!.contains("20261"))
    }

    @Test
    fun phoneAuthorizePersistsCredential() = runBlocking {
        val seen = mutableListOf<JSONObject>()
        val seenComms = mutableListOf<JSONObject>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (!request.path!!.startsWith("/cgi-bin/musicu.fcg")) return MockResponse().setResponseCode(404)
                val body = JSONObject(request.body.readUtf8())
                seen += body.getJSONObject("req_0")
                seenComms += body.getJSONObject("comm")
                return json("""{"code":0,"req_0":{"code":0,"data":{"musicid":123456,"musickey":"KEY123","str_musicid":"123456"}}}""")
            }
        }
        val credential = client.phoneAuthorize("13812345678", "123456")
        assertEquals("123456", credential.musicId)
        assertEquals("KEY123", credential.musicKey)
        assertEquals("123456", settings.qqMusicId)
        assertEquals("KEY123", settings.qqMusicKey)
        val req0 = seen.single()
        assertEquals("Login", req0.getString("method"))
        val param = req0.getJSONObject("param")
        assertEquals("123456", param.getString("code"))
        assertEquals(1, param.getInt("loginMode"))
        assertEquals("13812345678", param.getString("phoneNo"))
        val comm = seenComms.single()
        assertEquals(3, comm.getInt("tmeLoginMethod"))
        assertEquals(0, comm.getInt("tmeLoginType"))
    }

    @Test
    fun phoneAuthorizeMapsWrongCode() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.login.LoginServer/Login" to
                    """{"code":0,"req_0":{"code":20271,"data":{}}}""",
            ),
        )
        val failure = runCatching { client.phoneAuthorize("13812345678", "000000") }.exceptionOrNull()
        assertTrue(failure is ApiException)
        assertTrue(failure!!.message!!.contains("验证码错误"))
    }

    @Test
    fun exchangeMobileQrLoginSendsMusicidAsNumber() = runBlocking {
        val seen = mutableListOf<JSONObject>()
        val seenComms = mutableListOf<JSONObject>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (!request.path!!.startsWith("/cgi-bin/musicu.fcg")) return MockResponse().setResponseCode(404)
                val body = JSONObject(request.body.readUtf8())
                seen += body.getJSONObject("req_0")
                seenComms += body.getJSONObject("comm")
                return json("""{"code":0,"req_0":{"code":0,"data":{"musicid":987654,"musickey":"KEY987","str_musicid":"987654"}}}""")
            }
        }
        val credential = client.exchangeMobileQrLogin("QRID123", "987654", "TOKENABC")
        assertEquals("987654", credential.musicId)
        assertEquals("KEY987", credential.musicKey)
        assertEquals("987654", settings.qqMusicId)
        assertEquals("KEY987", settings.qqMusicKey)
        val param = seen.single().getJSONObject("param")
        // L-1124 传 int(uin)：musicid 是数字，不是字符串。
        assertEquals(987654L, param.getLong("musicid"))
        assertEquals("QRID123", param.getString("qrCodeID"))
        assertEquals("TOKENABC", param.getString("token"))
        assertEquals(6, seenComms.single().getInt("tmeLoginType"))
    }

    // 0.1.15 第 15 项：QQ 私人雷达（GetRadarSong）——VecSongs 里的
    // Track 与 parseQqSong 同形（mid / name / singer[含 mid] /
    // album / interval），歌手 mid 要存进 Artist.mid（歌手页路由用）。
    @Test
    fun recommendRadarParsesVecSongsTracks() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.recommend.TrackRelationServer/GetRadarSong" to cgiOk(
                    """{"VecSongs":[{"Track":{"id":1,"mid":"001Qu4I30eVFYb","name":"演员","singer":[{"id":5062,"mid":"002J4UUk29y8BY","name":"薛之谦"}],"album":{"id":989994,"mid":"003y8dsH2wBHlo","name":"绅士"},"interval":261}},{"Track":{"id":2,"mid":"0027oMO61wWi55","name":"发如雪","singer":[{"id":4558,"mid":"0025NhlN2yWrP4","name":"周杰伦"}],"album":{"id":60671,"mid":"0024bjiL2aocxT","name":"十一月的萧邦"},"interval":312}}]}""",
                ),
            ),
        )
        val songs = client.recommendRadar()
        assertEquals(2, songs.size)
        assertEquals("演员", songs[0].name)
        assertEquals("001Qu4I30eVFYb", songs[0].sourceId)
        assertEquals(261_000L, songs[0].durationMs)
        assertEquals("002J4UUk29y8BY", songs[0].artists[0].mid)
        assertEquals("绅士", songs[0].albumName)
        assertEquals("0025NhlN2yWrP4", songs[1].artists[0].mid)
    }

    @Test
    fun recommendRadarReturnsEmptyOnNonZeroCode() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.recommend.TrackRelationServer/GetRadarSong" to
                    """{"code":0,"req_0":{"code":2000,"data":{}}}""",
            ),
        )
        assertTrue(client.recommendRadar().isEmpty())
    }

    // 0.1.15 第 15 项：QQ 每日推荐（get_radio_track）——data.tracks
    // 是 Song 列表（L-1124 GuessRecommendResponse：songs 别名 tracks）；
    // 匿名态 code 1000 时返回空列表（主页不显示该卡片）。
    @Test
    fun recommendDailyParsesTracks() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.radioProxy.MbTrackRadioSvr/get_radio_track" to cgiOk(
                    """{"id":99,"name":"猜你喜欢","tracks":[${qqSongJson("0039MnYb0qxYhV", "晴天")}]}""",
                ),
            ),
        )
        val songs = client.recommendDaily()
        assertEquals(1, songs.size)
        assertEquals("晴天", songs[0].name)
    }

    @Test
    fun recommendDailyReturnsEmptyOnCode1000() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.radioProxy.MbTrackRadioSvr/get_radio_track" to
                    """{"code":0,"req_0":{"code":1000,"data":{"id":99,"name":"猜你喜欢","tracks":null}}}""",
            ),
        )
        assertTrue(client.recommendDaily().isEmpty())
    }

    // 0.1.15 第 2 项：QQ 歌手详情——歌手头（Info.Singer.Name /
    // BaseInfo.Avatar / FansNum.Num）+ 歌曲列表（songList 元素的歌在
    // songInfo 子对象里，totalNum 是全部歌曲数）+ 专辑列表。
    @Test
    fun qqSingerDetailParsesHeaderSongsAndAlbums() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.UnifiedHomepage.UnifiedHomepageSrv/GetHomepageHeader" to cgiOk(
                    """{"Info":{"Singer":{"SingerID":4558,"SingerMid":"0025NhlN2yWrP4","Name":"周杰伦"},"BaseInfo":{"Name":"周杰伦","Avatar":"https://y.qq.com/music/photo_new/T001R300x300M0000025NhlN2yWrP4_10.jpg"},"FansNum":{"Num":51056470}}}""",
                ),
                "musichall.song_list_server/GetSingerSongList" to cgiOk(
                    """{"singerMid":"0025NhlN2yWrP4","totalNum":1012,"songList":[{"songInfo":${qqSongJson("0027oMO61wWi55", "发如雪")}},{"songInfo":${qqSongJson("0039MnYb0qxYhV", "晴天")}}]}""",
                ),
                "music.musichallAlbum.AlbumListServer/GetAlbumList" to cgiOk(
                    """{"singerMid":"0025NhlN2yWrP4","total":5,"albumList":[{"albumID":60671,"albumMid":"0024bjiL2aocxT","albumName":"十一月的萧邦","total_num":12}]}""",
                ),
            ),
        )
        val detail = client.qqSingerDetail("0025NhlN2yWrP4")
        assertEquals("周杰伦", detail?.name)
        assertEquals("https://y.qq.com/music/photo_new/T001R300x300M0000025NhlN2yWrP4_10.jpg", detail?.picUrl)
        assertEquals(51056470L, detail?.fans)
        assertEquals(1012, detail?.totalSongs)
        assertEquals(2, detail?.songs?.size)
        assertEquals("发如雪", detail?.songs?.get(0)?.name)
        assertEquals("0025NhlN2yWrP4", detail?.songs?.get(0)?.artists?.get(0)?.mid)
        assertEquals(1, detail?.albums?.size)
        assertEquals("十一月的萧邦", detail?.albums?.get(0)?.name)
        assertEquals("0024bjiL2aocxT", detail?.albums?.get(0)?.mid)
        assertEquals(12, detail?.albums?.get(0)?.trackCount)
    }

    // 0.1.15 第 2 项：专辑列表匿名态报 104403（推测需登录凭证）时，
    // 歌手详情仍返回，专辑列表为空（不影响歌曲与歌手头）。
    @Test
    fun qqSingerDetailAlbumsEmptyOn104403() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.UnifiedHomepage.UnifiedHomepageSrv/GetHomepageHeader" to cgiOk(
                    """{"Info":{"Singer":{"Name":"周杰伦"},"BaseInfo":{"Avatar":"https://example.com/a.jpg"},"FansNum":{"Num":1}}}""",
                ),
                "musichall.song_list_server/GetSingerSongList" to cgiOk(
                    """{"singerMid":"0025NhlN2yWrP4","totalNum":1,"songList":[{"songInfo":${qqSongJson()}}]}""",
                ),
                "music.musichallAlbum.AlbumListServer/GetAlbumList" to
                    """{"code":0,"req_0":{"code":104403,"data":{"singerMid":"0025NhlN2yWrP4","albumList":[],"total":0}}}""",
            ),
        )
        val detail = client.qqSingerDetail("0025NhlN2yWrP4")
        assertEquals("周杰伦", detail?.name)
        assertEquals(1, detail?.songs?.size)
        assertTrue(detail?.albums.isNullOrEmpty())
    }

    @Test
    fun qqSingerDetailReturnsNullOnHeaderFailure() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.UnifiedHomepage.UnifiedHomepageSrv/GetHomepageHeader" to
                    """{"code":0,"req_0":{"code":500003,"data":{}}}""",
            ),
        )
        assertNull(client.qqSingerDetail("0025NhlN2yWrP4"))
    }

    // 0.1.15 第 2 项：QQ 专辑详情——专辑头（basicInfo.albumName /
    // albumID + singer.singerList[0]）+ 歌曲列表（songInfo 子对象）。
    @Test
    fun qqAlbumDetailParsesDetailAndSongs() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musichallAlbum.AlbumInfoServer/GetAlbumDetail" to cgiOk(
                    """{"basicInfo":{"albumMid":"003y8dsH2wBHlo","albumName":"绅士","albumID":989994,"publishDate":"2015-06-05"},"singer":{"singerList":[{"mid":"002J4UUk29y8BY","name":"薛之谦"}]}}""",
                ),
                "music.musichallAlbum.AlbumSongList/GetAlbumSongList" to cgiOk(
                    """{"albumMid":"003y8dsH2wBHlo","totalNum":3,"songList":[{"songInfo":{"songmid":"001Qu4I30eVFYb","songname":"演员","singer":[{"id":5062,"mid":"002J4UUk29y8BY","name":"薛之谦"}],"album":{"mid":"003y8dsH2wBHlo","name":"绅士"},"interval":261}}]}""",
                ),
            ),
        )
        val detail = client.qqAlbumDetail("003y8dsH2wBHlo")
        assertEquals("绅士", detail?.album?.name)
        assertEquals(989994L, detail?.album?.id)
        assertEquals("薛之谦", detail?.album?.artistText)
        assertEquals("003y8dsH2wBHlo", detail?.album?.mid)
        assertTrue(detail?.album?.coverUrl?.contains("003y8dsH2wBHlo") == true)
        assertEquals("002J4UUk29y8BY", detail?.singerMid)
        assertEquals(3, detail?.album?.trackCount)
        assertEquals(1, detail?.songs?.size)
        assertEquals("演员", detail?.songs?.get(0)?.name)
    }

    // 0.1.15 第 2 项：专辑歌曲列表匿名态报 104403 时，专辑头仍返回，
    // 歌曲列表为空（登录态是否出歌待真机验证）。
    @Test
    fun qqAlbumDetailSongsEmptyOn104403() = runBlocking {
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musichallAlbum.AlbumInfoServer/GetAlbumDetail" to cgiOk(
                    """{"basicInfo":{"albumMid":"003y8dsH2wBHlo","albumName":"绅士","albumID":989994},"singer":{"singerList":[]}}""",
                ),
                "music.musichallAlbum.AlbumSongList/GetAlbumSongList" to
                    """{"code":0,"req_0":{"code":104403,"data":{"albumMid":"003y8dsH2wBHlo","totalNum":0,"songList":[]}}}""",
            ),
        )
        val detail = client.qqAlbumDetail("003y8dsH2wBHlo")
        assertEquals("绅士", detail?.album?.name)
        assertTrue(detail?.songs.isNullOrEmpty())
        assertEquals("", detail?.singerMid)
    }

    // ---- QQ library sync (0.1.15 第 2 项补做) ----
    //
    // Mock 形状只采信 L-1124 源码能佐证的部分：
    // - GetPlaylistByUin: modules/user.py get_created_songlist，
    //   param {uin}，data.v_playlist[*]（UserPlaylistSummary extends
    //   SongList：id/tid/dissid、title、picurl、songnum、uin、nick）。
    // - CgiGetPlaylistFavInfo: get_fav_songlist，param {uin: euin,
    //   offset, size}，data.v_list（UserFavSonglistItem extends SongList）。
    // - CgiGetDiss（喜欢的歌曲）: get_fav_song，param {disstid 0,
    //   dirid 201, tag, song_begin, song_num, userinfo, orderlist,
    //   enc_host_uin}，data.songlist + total_song_num（同
    //   GetSonglistDetailResponse）。
    // - GetFollowSingerList: get_follow_singers，param {HostUin: euin,
    //   From, Size}，data.List[*]（RelationUser：MID/EncUin/Name/
    //   Desc/AvatarUrl/FanNum/IsFollow）+ Total/HasMore。
    // - euin 来源：L-1124 本版没有 get_euin 方法，测试夹具直接注入
    //   ENCRYPT_UIN；本实现从 QQLogin / GetLoginUserInfo 响应里
    //   抓 encryptUin，抓不到再用明文 UIN 探 GetHomepageHeader
    //   （data.Info.BaseInfo.EncryptedUin，见 UserHomepageBaseInfo）。

    @Test
    fun createdPlaylistsUsePlainUin() = runBlocking {
        loggedIn()
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musicasset.PlaylistBaseRead/GetPlaylistByUin" to cgiOk(
                    """{"total":1,"v_playlist":[{"tid":8812345678,"title":"我建的歌单","picurl":"https://example.com/p.jpg","songnum":12,"uin":"123456","nick":"我","createTime":1700000000,"updateTime":1700000001}],"v_delTid":[],"bFinish":true}""",
                ),
            ),
            seen,
        )
        val playlists = client.qqLibraryPlaylists()
        assertEquals(1, playlists.size)
        assertEquals("我建的歌单", playlists[0].name)
        assertEquals(12, playlists[0].trackCount)
        assertEquals("https://example.com/p.jpg", playlists[0].coverUrl)
        assertEquals("我", playlists[0].creatorName)
        assertEquals(123456L, playlists[0].creatorId)
        assertEquals(false, playlists[0].subscribed)
        assertEquals(com.tokimusic.app.data.model.MusicSource.QQ, playlists[0].source)
        assertEquals("8812345678", playlists[0].sourceId)
        // 自建歌单只用明文 UIN，不等 euin；euin 拿不到时不调收藏接口。
        val methods = seen.map { it.getString("method") }
        assertTrue(methods.contains("GetPlaylistByUin"))
        assertTrue(!methods.contains("CgiGetPlaylistFavInfo"))
        val param = seen.first { it.getString("method") == "GetPlaylistByUin" }.getJSONObject("param")
        assertEquals("123456", param.getString("uin"))
    }

    @Test
    fun favPlaylistsUseEuin() = runBlocking {
        loggedIn()
        settings.qqEncryptUin = "EUIN123"
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musicasset.PlaylistBaseRead/GetPlaylistByUin" to cgiOk(
                    """{"total":0,"v_playlist":[],"v_delTid":[],"bFinish":true}""",
                ),
                "music.musicasset.PlaylistFavRead/CgiGetPlaylistFavInfo" to cgiOk(
                    """{"number":1,"total":1,"hasmore":0,"hide":false,"v_list":[{"id":7123456789,"title":"收藏的歌单","picurl":"https://example.com/f.jpg","songnum":30,"uin":"999888","nickname":"别人","createtime":1700000000,"updateTime":1700000001}],"v_delTids":[],"v_failTids":[]}""",
                ),
            ),
            seen,
        )
        val playlists = client.qqLibraryPlaylists()
        assertEquals(1, playlists.size)
        assertEquals("收藏的歌单", playlists[0].name)
        assertEquals(30, playlists[0].trackCount)
        assertEquals("别人", playlists[0].creatorName)
        assertEquals(999888L, playlists[0].creatorId)
        assertEquals(true, playlists[0].subscribed)
        assertEquals("7123456789", playlists[0].sourceId)
        val param = seen.first { it.getString("method") == "CgiGetPlaylistFavInfo" }.getJSONObject("param")
        assertEquals("EUIN123", param.getString("uin"))
        assertEquals(0, param.getInt("offset"))
        assertEquals(50, param.getInt("size"))
    }

    @Test
    fun favSongsUseEncHostUin() = runBlocking {
        loggedIn()
        settings.qqEncryptUin = "EUIN123"
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.srfDissInfo.DissInfo/CgiGetDiss" to cgiOk(
                    """{"dirinfo":{"dissname":"我喜欢的音乐"},"songlist":[${qqSongJson()}],"total_song_num":1,"songlist_size":1,"hasmore":0}""",
                ),
            ),
            seen,
        )
        val songs = client.qqFavSongs()
        assertEquals(1, songs.size)
        assertEquals("晴天", songs[0].name)
        assertEquals(com.tokimusic.app.data.model.MusicSource.QQ, songs[0].source)
        val param = seen.single().getJSONObject("param")
        assertEquals(0, param.getInt("disstid"))
        assertEquals(201, param.getInt("dirid"))
        assertEquals("EUIN123", param.getString("enc_host_uin"))
        assertEquals(100, param.getInt("song_num"))
    }

    @Test
    fun followSingersParseList() = runBlocking {
        loggedIn()
        settings.qqEncryptUin = "EUIN123"
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.concern.RelationList/GetFollowSingerList" to cgiOk(
                    """{"Total":1,"List":[{"MID":"0025NhlN2yWrP4","EncUin":"E2","Name":"周杰伦","Desc":"华语流行","AvatarUrl":"https://example.com/a.jpg","FanNum":123456,"IsFollow":true}],"HasMore":false,"LastPos":""}""",
                ),
            ),
            seen,
        )
        val artists = client.qqFollowSingers()
        assertEquals(1, artists.size)
        assertEquals("周杰伦", artists[0].name)
        assertEquals("0025NhlN2yWrP4", artists[0].mid)
        assertEquals(com.tokimusic.app.data.model.qqArtistId("0025NhlN2yWrP4"), artists[0].id)
        assertEquals("https://example.com/a.jpg", artists[0].picUrl)
        val param = seen.single().getJSONObject("param")
        assertEquals("EUIN123", param.getString("HostUin"))
        assertEquals(0, param.getInt("From"))
        assertEquals(50, param.getInt("Size"))
    }

    @Test
    fun libraryReturnsNullWhenLoggedOut() = runBlocking {
        // 本轮（0128）第 13 条：无凭据返回 null（不再是空对象）——
        // 调用方据此不当成功缓存、后续切源/进分区会重试。
        val library = client.qqLibrary()
        assertNull(library)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun libraryCreatedOnlyWhenNoEuin() = runBlocking {
        // euin 三路都落空：GetLoginUserInfo 报 1000、主页探针回包里
        // 没有 EncryptedUin——自建歌单仍能同步，喜欢的歌曲与关注
        // 歌手为空，且不调那两个 euin 接口。
        loggedIn()
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musicasset.PlaylistBaseRead/GetPlaylistByUin" to cgiOk(
                    """{"total":1,"v_playlist":[{"tid":8812345678,"title":"我建的歌单","picurl":"https://example.com/p.jpg","songnum":12,"uin":"123456","nick":"我"}],"v_delTid":[],"bFinish":true}""",
                ),
                "music.UserInfo.userInfoServer/GetLoginUserInfo" to
                    """{"code":0,"req_0":{"code":1000,"data":{}}}""",
                "music.UnifiedHomepage.UnifiedHomepageSrv/GetHomepageHeader" to cgiOk(
                    """{"Info":{"BaseInfo":{"Name":"我","Avatar":"https://example.com/a.jpg"}}}""",
                ),
            ),
            seen,
        )
        val library = client.qqLibrary() ?: throw AssertionError("已登录应返回资料库")
        assertEquals(1, library.playlists.size)
        assertEquals("我建的歌单", library.playlists[0].name)
        assertTrue(library.favSongs.isEmpty())
        assertTrue(library.followedArtists.isEmpty())
        val methods = seen.map { it.getString("method") }
        assertTrue(!methods.contains("CgiGetDiss"))
        assertTrue(!methods.contains("GetFollowSingerList"))
    }

    @Test
    fun phoneAuthorizeCapturesEncryptUin() = runBlocking {
        server.dispatcher = musicuDispatcher { _ ->
            json("""{"code":0,"req_0":{"code":0,"data":{"musicid":123456,"musickey":"KEY123","str_musicid":"123456","encryptUin":"EUIN_LOGIN"}}}""")
        }
        val credential = client.phoneAuthorize("13812345678", "123456")
        assertEquals("123456", credential.musicId)
        assertEquals("EUIN_LOGIN", settings.qqEncryptUin)
    }

    @Test
    fun getLoginUserInfoCapturesEncryptUin() = runBlocking {
        loggedIn()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.UserInfo.userInfoServer/GetLoginUserInfo" to cgiOk(
                    """{"NickName":"测试","EncryptUin":"EUIN_PROFILE"}""",
                ),
            ),
        )
        val profile = client.getLoginUserInfo()
        assertEquals("测试", profile?.nickname)
        assertEquals("EUIN_PROFILE", settings.qqEncryptUin)
    }

    @Test
    fun resolveEuinPrefersStoredValue() = runBlocking {
        loggedIn()
        settings.qqEncryptUin = "EUIN_STORED"
        assertEquals("EUIN_STORED", client.resolveEuin())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun resolveEuinProbesHomepageWithPlainUin() = runBlocking {
        // 前两路落空（GetLoginUserInfo 回包无 euin），主页探针用明文
        // UIN 当 uin 参数、回包里带 EncryptedUin——该行为未经真机证实，
        // 单测只锁定“探针确实这么发、回包确实这么读”。
        loggedIn()
        val seen = mutableListOf<JSONObject>()
        server.dispatcher = readDispatcher(
            mapOf(
                "music.UserInfo.userInfoServer/GetLoginUserInfo" to cgiOk(
                    """{"NickName":"测试"}""",
                ),
                "music.UnifiedHomepage.UnifiedHomepageSrv/GetHomepageHeader" to cgiOk(
                    """{"Info":{"BaseInfo":{"EncryptedUin":"EUIN_PROBE","Name":"我","Avatar":"https://example.com/a.jpg"}}}""",
                ),
            ),
            seen,
        )
        assertEquals("EUIN_PROBE", client.resolveEuin())
        assertEquals("EUIN_PROBE", settings.qqEncryptUin)
        val probe = seen.first { it.getString("method") == "GetHomepageHeader" }.getJSONObject("param")
        assertEquals("123456", probe.getString("uin"))
        assertEquals(1, probe.getInt("IsQueryTabDetail"))
    }

    @Test
    fun qqLibraryCombinesAllThree() = runBlocking {
        loggedIn()
        settings.qqEncryptUin = "EUIN123"
        server.dispatcher = readDispatcher(
            mapOf(
                "music.musicasset.PlaylistBaseRead/GetPlaylistByUin" to cgiOk(
                    """{"total":1,"v_playlist":[{"tid":8812345678,"title":"我建的歌单","picurl":"https://example.com/p.jpg","songnum":12,"uin":"123456","nick":"我"}],"v_delTid":[],"bFinish":true}""",
                ),
                "music.musicasset.PlaylistFavRead/CgiGetPlaylistFavInfo" to cgiOk(
                    """{"number":1,"total":1,"hasmore":0,"hide":false,"v_list":[{"id":7123456789,"title":"收藏的歌单","picurl":"https://example.com/f.jpg","songnum":30,"uin":"999888","nickname":"别人"}],"v_delTids":[],"v_failTids":[]}""",
                ),
                "music.srfDissInfo.DissInfo/CgiGetDiss" to cgiOk(
                    """{"dirinfo":{"dissname":"我喜欢的音乐"},"songlist":[${qqSongJson()}],"total_song_num":1,"songlist_size":1,"hasmore":0}""",
                ),
                "music.concern.RelationList/GetFollowSingerList" to cgiOk(
                    """{"Total":1,"List":[{"MID":"0025NhlN2yWrP4","EncUin":"E2","Name":"周杰伦","Desc":"","AvatarUrl":"https://example.com/a.jpg","FanNum":1,"IsFollow":true}],"HasMore":false,"LastPos":""}""",
                ),
            ),
        )
        val library = client.qqLibrary() ?: throw AssertionError("已登录应返回资料库")
        assertEquals(2, library.playlists.size)
        assertEquals("我建的歌单", library.playlists[0].name)
        assertEquals("收藏的歌单", library.playlists[1].name)
        assertEquals(1, library.favSongs.size)
        assertEquals("晴天", library.favSongs[0].name)
        assertEquals(1, library.followedArtists.size)
        assertEquals("周杰伦", library.followedArtists[0].name)
    }

    // ---- 0.1.18 第 8 项：分页合并（纯函数，桩数据）----

    private fun recSong(id: Long, mid: String) = Song(id, "歌$mid", emptyList(), sourceId = mid)

    @Test
    fun mergeRecommendPagesKeepsPageOrder() {
        val merged = mergeRecommendPages(
            listOf(listOf(recSong(1, "m1"), recSong(2, "m2")), listOf(recSong(3, "m3"))),
            target = 30,
        )
        assertEquals(listOf("m1", "m2", "m3"), merged.map { it.sourceId })
    }

    @Test
    fun mergeRecommendPagesDedupesAcrossPages() {
        val merged = mergeRecommendPages(
            listOf(listOf(recSong(1, "m1"), recSong(2, "m2")), listOf(recSong(2, "m2"), recSong(3, "m3"))),
            target = 30,
        )
        assertEquals(listOf("m1", "m2", "m3"), merged.map { it.sourceId })
    }

    @Test
    fun mergeRecommendPagesTruncatesAtTarget() {
        val merged = mergeRecommendPages(
            listOf(listOf(recSong(1, "m1"), recSong(2, "m2"), recSong(3, "m3")), listOf(recSong(4, "m4"))),
            target = 2,
        )
        assertEquals(listOf("m1", "m2"), merged.map { it.sourceId })
    }

    @Test
    fun mergeRecommendPagesDropsBlankSourceId() {
        val merged = mergeRecommendPages(
            listOf(listOf(recSong(1, ""), recSong(2, "m2"))),
            target = 30,
        )
        assertEquals(listOf("m2"), merged.map { it.sourceId })
    }

    @Test
    fun mergeRecommendPagesEmptyPagesReturnEmpty() {
        assertTrue(mergeRecommendPages(listOf(emptyList(), emptyList()), target = 30).isEmpty())
        assertTrue(mergeRecommendPages(emptyList(), target = 30).isEmpty())
    }

    // 0.1.21 第 8 项：QQ time_public（源端真实发行日期）解析——
    // 有就转 epoch ms，没有/格式错一律 0（UI 只显示来源、不编造日期）。
    @Test
    fun qqTimePublicParsesRealDates() {
        // 2021-03-05T00:00:00Z。
        assertEquals(1614902400000L, qqTimePublicToMs("2021-03-05"))
        assertEquals(0L, qqTimePublicToMs(""))
        assertEquals(0L, qqTimePublicToMs(null))
        assertEquals(0L, qqTimePublicToMs("not-a-date"))
        assertEquals(0L, qqTimePublicToMs("2021-13-40"))
    }

    @Test
    fun qqSongParsesTimePublicIntoPublishTime() {
        val song = client.parseQqSong(
            JSONObject("""{"songmid":"abc123","songname":"歌","singer":[{"id":1,"name":"手"}],"album":{"mid":"m1","name":"辑"},"interval":200,"time_public":"2020-11-26"}"""),
        )
        assertEquals(1606348800000L, song?.publishTime)
        val noDate = client.parseQqSong(
            JSONObject("""{"songmid":"abc124","songname":"歌","singer":[],"album":{"mid":"m1","name":"辑"},"interval":200}"""),
        )
        assertEquals(0L, noDate?.publishTime)
    }
}
