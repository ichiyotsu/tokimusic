package com.tokimusic.app.data.api

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一起听（Listen Together）协议模型与响应解析（本轮 0146）。
 *
 * 接口只认本地上游副本 NeteaseCloudMusicApi 4.32.0 的 module/listentogether_*
 * 与官方主机模式参考页 public/listen_together_host.html，逐项核对过：
 * - 建房 POST /api/listen/together/room/create {refer:"songplay_more"}，
 *   响应 data.roomInfo.roomId（参考页 createRoom 读法）；默认 crypto 为
 *   eapi（上游 request.js：crypto 为空且 APP_CONF.encrypt 时走 eapi）。
 * - 状态 POST /api/listen/together/status/get {}（模块显式 weapi），
 *   响应 data.inRoom + data.roomInfo.roomUsers（参考页 refreshRoom 读法）。
 * - 房间情况 POST /api/listen/together/room/check {roomId}（eapi）。
 * - 接受邀请 POST /api/listen/together/play/invitation/accept
 *   {refer:"inbox_invite", roomId, inviterId}（eapi）。
 * - 结束 POST /api/listen/together/end/v2 {roomId}（eapi），
 *   响应 data.success（参考页 closeRoom 读法）。
 * - 心跳 POST /api/listen/together/heartbeat
 *   {roomId, songId, playStatus, progress}（eapi）；playStatus 取
 *   "PLAY"/"PAUSE"、progress 为毫秒（参考页 playCommand 同款语义）。
 * - 播放指令 POST /api/listen/together/play/command/report
 *   {roomId, commandInfo: JSON 字符串 {commandType, progress, playStatus,
 *   formerSongId, targetSongId, clientSeq}}（eapi）；commandType 取值
 *   "GOTO"/"PLAY"/"PAUSE"/"seek"（参考页 playCommand 实际用值）。
 * - 同步列表 POST /api/listen/together/sync/list/command/report
 *   {roomId, playlistParam: JSON 字符串 {commandType:"REPLACE",
 *   version:[{userId, version}], anchorSongId:"", anchorPosition:-1,
 *   randomList:[字符串 id], displayList:[字符串 id]}}（eapi，参考页
 *   loadPlaylist 读法；模块对 randomList/displayList 做 split(',')，
 *   故数组元素是字符串 id）。
 * - 取房间列表 POST /api/listen/together/sync/playlist/get {roomId}
 *   （eapi），响应 data.playlist.displayList.result = id 数组
 *   （参考页 joinRoom 读法）。
 * - 分享链接（参考页原文格式）：
 *   https://st.music.163.com/listen-together/share/?songId=..&roomId=..&inviterId=..
 *
 * room/check 的响应形状上游未给出（参考页只调用不读字段）：解析按
 * 多路径防御式进行——成员列表与播放状态在 data / data.roomInfo /
 * data.playInfo 等可能位置都找，找不到就返回空，绝不编造字段。
 * 全部解析函数不抛异常。
 */

/** playStatus 上报值（参考页 playingInfo.status）。 */
const val LT_PLAY_STATUS_PLAY = "PLAY"
const val LT_PLAY_STATUS_PAUSE = "PAUSE"

/** 播放指令 commandType（参考页 playCommand 实际用值，注意 seek 小写）。 */
const val LT_CMD_GOTO = "GOTO"
const val LT_CMD_PLAY = "PLAY"
const val LT_CMD_PAUSE = "PAUSE"
const val LT_CMD_SEEK = "seek"

/** 同步列表指令 commandType（参考页 loadPlaylist 实际用值）。 */
const val LT_SYNC_CMD_REPLACE = "REPLACE"

data class LtUser(val userId: Long = 0, val nickname: String = "", val avatarUrl: String = "")

/** 房主发布的播放状态（心跳 / 播放指令的语义载荷）。 */
data class LtPlayState(val songId: Long, val playing: Boolean, val progressMs: Long)

/** status/get 的解析结果：我是否在房、房间成员（形状见参考页）。 */
data class LtStatus(val inRoom: Boolean, val roomId: String? = null, val users: List<LtUser> = emptyList())

/** room/check 的解析结果：成员（若响应带）与房间当前播放状态（若响应带）。 */
data class LtRoomCheck(val users: List<LtUser> = emptyList(), val playState: LtPlayState? = null)

/** 分享链接（参考页原文格式）。songId 为当前网易云歌曲 id，无歌时 0。 */
fun buildLtShareLink(songId: Long, roomId: String, inviterId: Long): String =
    "https://st.music.163.com/listen-together/share/?songId=$songId&roomId=$roomId&inviterId=$inviterId"

/**
 * 从用户粘贴的文本里解析邀请信息：整条分享链接 → (roomId, inviterId)；
 * 纯数字 → 只当 roomId（inviterId 为 null，加入时还需手填）；其余 → null。
 */
fun parseLtInvite(text: String): Pair<String, Long?>? {
    val t = text.trim()
    if (t.isEmpty()) return null
    if (t.all { it.isDigit() }) return t to null
    val room = Regex("[?&]roomId=([0-9]+)").find(t)?.groupValues?.get(1) ?: return null
    val inviter = Regex("[?&]inviterId=([0-9]+)").find(t)?.groupValues?.get(1)?.toLongOrNull()
    return room to inviter
}

private fun JSONObject.optObjOrNull(key: String): JSONObject? =
    if (has(key) && !isNull(key)) optJSONObject(key) else null

/** roomId 在响应里可能是数字也可能是字符串，统一读成 String。 */
private fun roomIdString(o: JSONObject?, key: String = "roomId"): String? {
    if (o == null) return null
    val raw = o.opt(key) ?: return null
    val s = raw.toString().trim()
    return s.takeIf { it.isNotEmpty() && it != "null" && it != "0" }
}

private fun parseLtUser(o: JSONObject): LtUser = LtUser(
    userId = o.optLong("userId", o.optLong("id", 0)),
    nickname = o.optString("nickname", o.optString("name", "")),
    avatarUrl = o.optString("avatarUrl", o.optString("avatar", "")),
)

private fun parseLtUsers(arr: JSONArray?): List<LtUser> {
    if (arr == null) return emptyList()
    val out = ArrayList<LtUser>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val u = parseLtUser(o)
        if (u.userId != 0L || u.nickname.isNotEmpty()) out.add(u)
    }
    return out
}

/** 在若干容器里找成员数组（roomUsers / users 两种键名都认）。 */
private fun findUsers(vararg containers: JSONObject?): List<LtUser> {
    for (c in containers) {
        if (c == null) continue
        for (key in listOf("roomUsers", "users")) {
            val arr = if (c.has(key) && !c.isNull(key)) c.optJSONArray(key) else null
            if (arr != null && arr.length() > 0) return parseLtUsers(arr)
        }
    }
    return emptyList()
}

/** 建房响应 → roomId（参考页：data.roomInfo.roomId；防御式兼读 data.roomId）。 */
fun parseLtCreatedRoomId(body: JSONObject): String? {
    val data = body.optObjOrNull("data") ?: return null
    return roomIdString(data.optObjOrNull("roomInfo")) ?: roomIdString(data)
}

/** status/get 响应（参考页：data.inRoom、data.roomInfo.roomUsers）。 */
fun parseLtStatus(body: JSONObject): LtStatus {
    val data = body.optObjOrNull("data") ?: return LtStatus(inRoom = false)
    val roomInfo = data.optObjOrNull("roomInfo")
    // 参考页以 data.inRoom 为准；字段缺失时以「有 roomInfo 且带 roomId」
    // 兜底判定在房，避免服务端少给字段就误判散房。
    val inRoom = if (data.has("inRoom")) data.optBoolean("inRoom", false)
        else roomInfo != null && roomIdString(roomInfo) != null
    return LtStatus(
        inRoom = inRoom,
        roomId = roomIdString(roomInfo) ?: roomIdString(data),
        users = findUsers(roomInfo, data),
    )
}

/** playStatus 字段的多形态读法："PLAY"/"PAUSE" 字符串、1/0、布尔。 */
private fun parsePlayStatus(o: JSONObject): Boolean? {
    for (key in listOf("playStatus", "status", "playState")) {
        if (!o.has(key) || o.isNull(key)) continue
        val raw = o.opt(key) ?: continue
        val parsed: Boolean? = when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() == 1
            else -> when (raw.toString().trim().uppercase()) {
                LT_PLAY_STATUS_PLAY, "PLAYING", "1", "TRUE" -> true
                LT_PLAY_STATUS_PAUSE, "PAUSED", "0", "FALSE" -> false
                else -> null
            }
        }
        if (parsed != null) return parsed
    }
    if (o.has("playing") && !o.isNull("playing")) return o.optBoolean("playing", false)
    if (o.has("isPlaying") && !o.isNull("isPlaying")) return o.optBoolean("isPlaying", false)
    return null
}

private fun playStateFrom(container: JSONObject?): LtPlayState? {
    if (container == null) return null
    val songId = listOf("songId", "trackId", "currentSongId", "anchorSongId")
        .firstNotNullOfOrNull { key -> if (container.has(key) && !container.isNull(key)) container.optLong(key, 0).takeIf { it > 0 } else null }
        ?: return null
    val playing = parsePlayStatus(container) ?: return null
    val progress = listOf("progress", "currentProgress", "position", "playProgress")
        .firstNotNullOfOrNull { key -> if (container.has(key) && !container.isNull(key)) container.optLong(key, -1).takeIf { it >= 0 } else null }
        ?: 0L
    return LtPlayState(songId, playing, progress)
}

/**
 * room/check 响应（上游未给形状，防御式多路径）：成员在 data /
 * data.roomInfo 的 roomUsers；播放状态在 data / data.roomInfo /
 * data.playInfo / data.roomInfo.playInfo 等位置的平铺字段里找。
 */
fun parseLtRoomCheck(body: JSONObject): LtRoomCheck {
    val data = body.optObjOrNull("data") ?: return LtRoomCheck()
    val roomInfo = data.optObjOrNull("roomInfo")
    val playState = listOf(
        data.optObjOrNull("playInfo"),
        roomInfo?.optObjOrNull("playInfo"),
        data.optObjOrNull("currentPlayInfo"),
        roomInfo,
        data,
    ).firstNotNullOfOrNull { playStateFrom(it) }
    return LtRoomCheck(users = findUsers(roomInfo, data), playState = playState)
}

/** sync/playlist/get 响应（参考页：data.playlist.displayList.result）。 */
fun parseLtSyncPlaylist(body: JSONObject): List<Long> {
    val data = body.optObjOrNull("data") ?: return emptyList()
    val playlist = data.optObjOrNull("playlist") ?: data
    val display = playlist.optObjOrNull("displayList")
    val arr: JSONArray? = when {
        display?.optJSONArray("result") != null -> display.optJSONArray("result")
        playlist.optJSONArray("displayList") != null -> playlist.optJSONArray("displayList")
        data.optJSONArray("displayList") != null -> data.optJSONArray("displayList")
        else -> null
    }
    if (arr == null) return emptyList()
    val out = ArrayList<Long>(arr.length())
    for (i in 0 until arr.length()) {
        val v = arr.opt(i) ?: continue
        val id = when (v) {
            is Number -> v.toLong()
            is JSONObject -> v.optLong("id", 0)
            else -> v.toString().toLongOrNull() ?: 0L
        }
        if (id > 0) out.add(id)
    }
    return out
}

/** end/v2 响应（参考页：code 200 且 data.success 为真才算关房成功）。 */
fun parseLtEndSuccess(body: JSONObject): Boolean {
    if (body.optInt("code", 0) != 200) return false
    val data = body.optObjOrNull("data") ?: return true
    return if (data.has("success")) data.optBoolean("success", false) else true
}
