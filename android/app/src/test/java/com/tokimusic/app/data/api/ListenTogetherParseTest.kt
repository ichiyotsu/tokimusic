package com.tokimusic.app.data.api

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 一起听响应解析（本轮 0146）：形状依据上游官方主机参考页
 * listen_together_host.html 的实际读法；room/check 上游未给形状，
 * 解析按防御式多路径，测试锁住已支持的几种形态与「读不到不编造」。
 */
class ListenTogetherParseTest {

    @Test fun createdRoomIdFromRoomInfo() {
        val body = JSONObject("""{"code":200,"data":{"roomInfo":{"roomId":987654321}}}""")
        assertEquals("987654321", parseLtCreatedRoomId(body))
    }

    @Test fun createdRoomIdStringForm() {
        val body = JSONObject("""{"code":200,"data":{"roomInfo":{"roomId":"123456"}}}""")
        assertEquals("123456", parseLtCreatedRoomId(body))
    }

    @Test fun createdRoomIdMissing() {
        assertNull(parseLtCreatedRoomId(JSONObject("""{"code":200,"data":{}}""")))
        assertNull(parseLtCreatedRoomId(JSONObject("""{}""")))
    }

    @Test fun statusInRoomWithUsers() {
        // 参考页 refreshRoom 读法：data.inRoom + data.roomInfo.roomUsers。
        val body = JSONObject(
            """{"code":200,"data":{"inRoom":true,"roomInfo":{"roomId":555,"roomUsers":[
                {"userId":7,"nickname":"甲","avatarUrl":"http://a/1.png"},
                {"userId":8,"nickname":"乙","avatarUrl":"http://a/2.png"}]}}}""",
        )
        val st = parseLtStatus(body)
        assertTrue(st.inRoom)
        assertEquals("555", st.roomId)
        assertEquals(2, st.users.size)
        assertEquals(7L, st.users[0].userId)
        assertEquals("甲", st.users[0].nickname)
        assertEquals("http://a/1.png", st.users[0].avatarUrl)
    }

    @Test fun statusNotInRoom() {
        val st = parseLtStatus(JSONObject("""{"code":200,"data":{"inRoom":false}}"""))
        assertFalse(st.inRoom)
        assertTrue(st.users.isEmpty())
    }

    @Test fun roomCheckPlayInfoNested() {
        val body = JSONObject(
            """{"code":200,"data":{
                "roomInfo":{"roomUsers":[{"userId":1,"nickname":"A"}]},
                "playInfo":{"songId":555,"playStatus":"PLAY","progress":12000}}}""",
        )
        val check = parseLtRoomCheck(body)
        assertEquals(1, check.users.size)
        assertEquals(LtPlayState(555L, true, 12_000L), check.playState)
    }

    @Test fun roomCheckFlatOnRoomInfo() {
        val body = JSONObject(
            """{"code":200,"data":{"roomInfo":{"songId":556,"playStatus":"PAUSE","progress":3000}}}""",
        )
        val check = parseLtRoomCheck(body)
        assertEquals(LtPlayState(556L, false, 3_000L), check.playState)
    }

    @Test fun roomCheckNoPlayStateAnywhere() {
        val check = parseLtRoomCheck(JSONObject("""{"code":200,"data":{"roomInfo":{"roomUsers":[]}}}"""))
        assertNull(check.playState)
        assertTrue(check.users.isEmpty())
        assertNull(parseLtRoomCheck(JSONObject("""{}""")).playState)
    }

    @Test fun syncPlaylistReferenceShape() {
        // 参考页 joinRoom 读法：data.playlist.displayList.result。
        val body = JSONObject("""{"code":200,"data":{"playlist":{"displayList":{"result":[111,222,"333"]}}}}""")
        assertEquals(listOf(111L, 222L, 333L), parseLtSyncPlaylist(body))
    }

    @Test fun syncPlaylistEmptyOnGarbage() {
        assertTrue(parseLtSyncPlaylist(JSONObject("""{"code":200,"data":{}}""")).isEmpty())
        assertTrue(parseLtSyncPlaylist(JSONObject("""{}""")).isEmpty())
    }

    @Test fun endSuccess() {
        assertTrue(parseLtEndSuccess(JSONObject("""{"code":200,"data":{"success":true}}""")))
        assertFalse(parseLtEndSuccess(JSONObject("""{"code":200,"data":{"success":false}}""")))
        assertFalse(parseLtEndSuccess(JSONObject("""{"code":500,"data":{"success":true}}""")))
    }

    @Test fun inviteFromShareLink() {
        val link = "https://st.music.163.com/listen-together/share/?songId=1372188635&roomId=12345&inviterId=678"
        assertEquals("12345" to 678L, parseLtInvite(link))
    }

    @Test fun inviteBareRoomCode() {
        assertEquals("12345", parseLtInvite(" 12345 ")?.first)
        assertNull(parseLtInvite("12345")?.second)
    }

    @Test fun inviteGarbage() {
        assertNull(parseLtInvite("hello"))
        assertNull(parseLtInvite(""))
    }

    @Test fun shareLinkFormat() {
        // 与参考页分享链接逐字一致的格式。
        assertEquals(
            "https://st.music.163.com/listen-together/share/?songId=1372188635&roomId=12345&inviterId=678",
            buildLtShareLink(1372188635L, "12345", 678L),
        )
    }
}
