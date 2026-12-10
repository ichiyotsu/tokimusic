package com.tokimusic.app.data.api

import com.tokimusic.app.data.ApiSettings
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.URLDecoder

/**
 * 一起听接口的请求形状（本轮 0146）：路径、crypto 路线与载荷字段对着
 * 上游 module/listentogether_* 锁死——eapi 载荷解密后逐字段核对，
 * status 走 weapi 只核路径（weapi 载荷不可直读，与既有测试同例）。
 */
class ListenTogetherClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: NeteaseClient

    private class FakeSettings : ApiSettings {
        override var cookie: String = ""
        override var deviceId: String = "A1B2C3D4E5F6A1B2C3D4E5F6A1B2C3D4E5F6A1B2"
        override var audioQuality: String = "standard"
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val settings = FakeSettings()
        settings.cookie = "MUSIC_A=anon123; MUSIC_U=fake-login"
        val base = server.url("/").toString().trimEnd('/')
        client = NeteaseClient(settings, NeteaseHosts(base, base))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String): MockResponse =
        MockResponse().setBody(body).addHeader("Content-Type", "application/json")

    /** 解密一条 eapi 请求：(上游 uri, 明文 JSON)。与 NeteaseClientTest 同法。 */
    private fun eapiPayload(request: RecordedRequest): Pair<String, JSONObject> {
        val raw = request.body.readUtf8()
        val encoded = raw.split("&").first { it.startsWith("params=") }.substringAfter("=")
        val plain = NeteaseCrypto.aesDecryptEcbHex(
            URLDecoder.decode(encoded, "UTF-8"),
            NeteaseCrypto.EAPI_KEY,
        )
        val parts = plain.split("-36cd479b6b5-")
        assertEquals(3, parts.size)
        return parts[0] to JSONObject(parts[1])
    }

    @Test fun createRoomPostsReferAndParsesRoomId() = runBlocking {
        server.enqueue(json("""{"code":200,"data":{"roomInfo":{"roomId":987654321}}}"""))
        val roomId = client.listenTogetherCreate()
        assertEquals("987654321", roomId)
        val req = server.takeRequest()
        assertEquals("/eapi/listen/together/room/create", req.path)
        val (_, payload) = eapiPayload(req)
        assertEquals("songplay_more", payload.getString("refer"))
    }

    @Test fun createRoomFailureSurfacesServerMessage() = runBlocking {
        server.enqueue(json("""{"code":400,"message":"创建失败啦"}"""))
        try {
            client.listenTogetherCreate()
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals("创建失败啦", e.message)
        }
    }

    @Test fun statusUsesWeapiPath() = runBlocking {
        server.enqueue(json("""{"code":200,"data":{"inRoom":true,"roomInfo":{"roomUsers":[{"userId":7,"nickname":"甲"}]}}}"""))
        val st = client.listenTogetherStatus()
        assertTrue(st.inRoom)
        assertEquals(1, st.users.size)
        assertEquals("/weapi/listen/together/status/get", server.takeRequest().path)
    }

    @Test fun acceptPostsReferRoomAndInviter() = runBlocking {
        server.enqueue(json("""{"code":200}"""))
        client.listenTogetherAccept("12345", 678L)
        val req = server.takeRequest()
        assertEquals("/eapi/listen/together/play/invitation/accept", req.path)
        val (_, payload) = eapiPayload(req)
        assertEquals("inbox_invite", payload.getString("refer"))
        assertEquals("12345", payload.getString("roomId"))
        assertEquals(678L, payload.getLong("inviterId"))
    }

    @Test fun heartbeatCarriesPlayState() = runBlocking {
        server.enqueue(json("""{"code":200}"""))
        client.listenTogetherHeartbeat("12345", 555L, playing = true, progressMs = 12_000L)
        val req = server.takeRequest()
        assertEquals("/eapi/listen/together/heartbeat", req.path)
        val (_, payload) = eapiPayload(req)
        assertEquals(555L, payload.getLong("songId"))
        assertEquals("PLAY", payload.getString("playStatus"))
        assertEquals(12_000L, payload.getLong("progress"))
    }

    @Test fun playCommandInfoIsJsonString() = runBlocking {
        server.enqueue(json("""{"code":200}"""))
        client.listenTogetherPlayCommand("12345", LT_CMD_GOTO, playing = true, progressMs = 0L, formerSongId = "-1", targetSongId = 555L, clientSeq = 3L)
        val req = server.takeRequest()
        assertEquals("/eapi/listen/together/play/command/report", req.path)
        val (_, payload) = eapiPayload(req)
        val info = JSONObject(payload.getString("commandInfo"))
        assertEquals("GOTO", info.getString("commandType"))
        assertEquals("PLAY", info.getString("playStatus"))
        assertEquals("-1", info.getString("formerSongId"))
        assertEquals(555L, info.getLong("targetSongId"))
        assertEquals(3L, info.getLong("clientSeq"))
    }

    @Test fun syncListParamShape() = runBlocking {
        server.enqueue(json("""{"code":200}"""))
        client.listenTogetherSyncList("12345", userId = 42L, version = 9L, displayIds = listOf(111L, 222L))
        val req = server.takeRequest()
        assertEquals("/eapi/listen/together/sync/list/command/report", req.path)
        val (_, payload) = eapiPayload(req)
        val param = JSONObject(payload.getString("playlistParam"))
        assertEquals("REPLACE", param.getString("commandType"))
        val version = param.getJSONArray("version").getJSONObject(0)
        assertEquals(42L, version.getLong("userId"))
        assertEquals(9L, version.getLong("version"))
        assertEquals(-1, param.getInt("anchorPosition"))
        // 上游模块对两个列表做 split(',')，元素必须是字符串 id。
        assertEquals("111", param.getJSONArray("displayList").getString(0))
        assertEquals("222", param.getJSONArray("randomList").getString(1))
    }

    @Test fun syncPlaylistParsesIds() = runBlocking {
        server.enqueue(json("""{"code":200,"data":{"playlist":{"displayList":{"result":[111,222]}}}}"""))
        assertEquals(listOf(111L, 222L), client.listenTogetherSyncPlaylist("12345"))
        assertEquals("/eapi/listen/together/sync/playlist/get", server.takeRequest().path)
    }

    @Test fun endParsesSuccess() = runBlocking {
        server.enqueue(json("""{"code":200,"data":{"success":true}}"""))
        assertTrue(client.listenTogetherEnd("12345"))
        assertEquals("/eapi/listen/together/end/v2", server.takeRequest().path)
    }
}
