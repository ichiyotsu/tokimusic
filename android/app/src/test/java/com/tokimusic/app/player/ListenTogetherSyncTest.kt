package com.tokimusic.app.player

import com.tokimusic.app.data.api.LT_CMD_GOTO
import com.tokimusic.app.data.api.LT_CMD_PAUSE
import com.tokimusic.app.data.api.LT_CMD_PLAY
import com.tokimusic.app.data.api.LT_CMD_SEEK
import com.tokimusic.app.data.api.LtPlayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 一起听同步决策（本轮 0146）：访客跟随与房主发布的纯函数口径。 */
class ListenTogetherSyncTest {

    private fun remote(songId: Long, playing: Boolean, progress: Long, fetchedAt: Long) =
        LtRemoteState(LtPlayState(songId, playing, progress), fetchedAt)

    // ---------- 访客跟随 ----------

    @Test fun guestNoActionWithinTolerance() {
        // 房主 10s 处播放中，1 秒后取回 → 期望 11s；本地 10.8s，漂移 0.2s。
        val actions = decideGuestFollow(remote(100, true, 10_000, 1_000), 100, true, 10_800, 2_000)
        assertTrue(actions.isEmpty())
    }

    @Test fun guestSeeksWhenDriftTooBig() {
        val actions = decideGuestFollow(remote(100, true, 10_000, 1_000), 100, true, 5_000, 2_000)
        assertEquals(listOf(LtFollowAction.SeekTo(11_000)), actions)
    }

    @Test fun guestSwitchesSong() {
        val actions = decideGuestFollow(remote(100, true, 10_000, 1_000), 99, true, 0, 2_000)
        assertEquals(listOf(LtFollowAction.SwitchSong(100, 11_000, true)), actions)
    }

    @Test fun guestSwitchToPausedSongStops() {
        val actions = decideGuestFollow(remote(100, false, 30_000, 1_000), 99, true, 0, 2_000)
        assertEquals(
            listOf(LtFollowAction.SwitchSong(100, 30_000, false), LtFollowAction.SetPlaying(false)),
            actions,
        )
    }

    @Test fun guestPausedRemoteProgressNotCompensated() {
        // 房主暂停在 30s：取回再晚期望位置仍是 30s；本地在播 → 先停。
        val actions = decideGuestFollow(remote(100, false, 30_000, 1_000), 100, true, 30_100, 9_000)
        assertEquals(listOf(LtFollowAction.SetPlaying(false)), actions)
    }

    @Test fun guestResumesWhenRemotePlays() {
        val actions = decideGuestFollow(remote(100, true, 10_000, 1_000), 100, false, 10_900, 2_000)
        assertEquals(listOf(LtFollowAction.SetPlaying(true)), actions)
    }

    @Test fun guestIgnoresEmptyRemote() {
        assertTrue(decideGuestFollow(remote(0, true, 0, 0), 100, true, 0, 0).isEmpty())
        assertTrue(decideGuestFollow(remote(100, true, 0, 0), null, false, 0, 0)
            .first() is LtFollowAction.SwitchSong)
    }

    // ---------- 房主发布 ----------

    private fun snap(songId: Long, playing: Boolean, pos: Long, queue: List<Long> = listOf(100, 101)) =
        LtHostSnapshot(songId, playing, pos, queue)

    @Test fun hostFirstFramePublishesAll() {
        val actions = decideHostPublish(null, snap(100, true, 5_000), 0, 1_000, 0)
        assertEquals(3, actions.size)
        val cmd = actions[0] as LtHostAction.PlayCommand
        assertEquals(LT_CMD_GOTO, cmd.commandType)
        assertEquals("-1", cmd.formerSongId)
        assertEquals(100L, cmd.targetSongId)
        assertTrue(actions[1] is LtHostAction.SyncList)
        assertTrue(actions[2] is LtHostAction.Heartbeat)
    }

    @Test fun hostSongChangeSendsGoto() {
        val actions = decideHostPublish(snap(100, true, 5_000), snap(101, true, 0), 0, 1_000, 1_000)
        assertEquals(1, actions.size)
        val cmd = actions[0] as LtHostAction.PlayCommand
        assertEquals(LT_CMD_GOTO, cmd.commandType)
        assertEquals("100", cmd.formerSongId)
        assertEquals(101L, cmd.targetSongId)
    }

    @Test fun hostPauseSendsPauseCommand() {
        val actions = decideHostPublish(snap(100, true, 5_000), snap(100, false, 5_000), 0, 1_000, 1_000)
        assertEquals(1, actions.size)
        assertEquals(LT_CMD_PAUSE, (actions[0] as LtHostAction.PlayCommand).commandType)
    }

    @Test fun hostPlaySendsPlayCommand() {
        val actions = decideHostPublish(snap(100, false, 5_000), snap(100, true, 5_000), 0, 1_000, 1_000)
        assertEquals(1, actions.size)
        assertEquals(LT_CMD_PLAY, (actions[0] as LtHostAction.PlayCommand).commandType)
    }

    @Test fun hostSeekDetected() {
        // 1 秒自然流逝后期望 11s，实际跳到 40s → seek。
        val actions = decideHostPublish(snap(100, true, 10_000), snap(100, true, 40_000), 0, 1_000, 1_000)
        assertEquals(1, actions.size)
        val cmd = actions[0] as LtHostAction.PlayCommand
        assertEquals(LT_CMD_SEEK, cmd.commandType)
        assertEquals(40_000L, cmd.progressMs)
    }

    @Test fun hostNaturalProgressIsNotSeek() {
        val actions = decideHostPublish(snap(100, true, 10_000), snap(100, true, 11_050), 0, 1_000, 1_000)
        assertTrue(actions.isEmpty())
    }

    @Test fun hostHeartbeatWhenDue() {
        val actions = decideHostPublish(snap(100, true, 10_000), snap(100, true, 11_000), 0, 1_000, -20_000)
        assertEquals(listOf(LtHostAction.Heartbeat(100, true, 11_000)), actions)
    }

    @Test fun hostQueueChangeSyncsList() {
        val actions = decideHostPublish(
            snap(100, true, 10_000, listOf(100, 101)),
            snap(100, true, 11_000, listOf(100, 101, 102)),
            0, 1_000, 1_000,
        )
        assertEquals(listOf(LtHostAction.SyncList(listOf(100L, 101L, 102L))), actions)
    }

    @Test fun hostNonNeteasePublishesNothing() {
        val silent = LtHostSnapshot(songId = -1, playing = false, positionMs = 0, queueIds = emptyList())
        assertTrue(decideHostPublish(snap(100, true, 5_000), silent, 0, 1_000, 0).isEmpty())
    }
}
