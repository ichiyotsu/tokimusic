package com.tokimusic.desktop

import com.tokimusic.desktop.player.DetailPlayButtonState
import com.tokimusic.desktop.player.PlayMode
import com.tokimusic.desktop.player.QueueRowState
import com.tokimusic.desktop.player.detailPlayButtonState
import com.tokimusic.desktop.player.nextIndexForMode
import com.tokimusic.desktop.player.nextModeAfterSingleButtonTap
import com.tokimusic.desktop.player.nextModeAfterTap
import com.tokimusic.desktop.player.nextReverseIndex
import com.tokimusic.desktop.player.nextShuffleIndex
import com.tokimusic.desktop.player.prevReverseIndex
import com.tokimusic.desktop.player.queueModeSegment
import com.tokimusic.desktop.player.queueRowState
import com.tokimusic.desktop.player.shuffleStartIndex
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Play-mode decision functions, ported verbatim from Android
 * player/PlayerController.kt (0135). These lock the Android semantics:
 * RepeatOne always replays the current index, Reverse at the head ends
 * the queue (null), shuffle never returns the current index.
 */
class PlayModesTest {

    @Test fun sequentialAdvancesAndStopsAtTail() {
        assertEquals(1, nextIndexForMode(PlayMode.Sequential, 3, 0))
        assertEquals(2, nextIndexForMode(PlayMode.Sequential, 3, 1))
        assertNull(nextIndexForMode(PlayMode.Sequential, 3, 2))
        assertNull(nextIndexForMode(PlayMode.Sequential, 0, -1))
        assertNull(nextIndexForMode(PlayMode.Sequential, 3, 5))
    }

    @Test fun repeatAllWrapsIncludingSingleSong() {
        assertEquals(0, nextIndexForMode(PlayMode.RepeatAll, 3, 2))
        assertEquals(0, nextIndexForMode(PlayMode.RepeatAll, 1, 0))
        assertNull(nextIndexForMode(PlayMode.RepeatAll, 0, -1))
    }

    @Test fun repeatOneAlwaysReturnsCurrent() {
        assertEquals(0, nextIndexForMode(PlayMode.RepeatOne, 3, 0))
        assertEquals(2, nextIndexForMode(PlayMode.RepeatOne, 3, 2))
        assertNull(nextIndexForMode(PlayMode.RepeatOne, 3, -1))
    }

    @Test fun reverseWalksBackwardsAndEndsAtHead() {
        assertEquals(1, nextIndexForMode(PlayMode.Reverse, 3, 2))
        assertNull(nextIndexForMode(PlayMode.Reverse, 3, 0))
        assertEquals(1, nextReverseIndex(3, 2))
        assertNull(nextReverseIndex(3, 0))
        assertEquals(2, prevReverseIndex(3, 1))
        assertNull(prevReverseIndex(3, 2))
        assertNull(prevReverseIndex(0, -1))
    }

    @Test fun shuffleNeverReturnsCurrentAndNullForSingle() {
        val random = Random(42)
        repeat(50) {
            val next = nextShuffleIndex(5, 2, random)
            assertTrue(next != null && next in 0..4 && next != 2)
        }
        assertNull(nextShuffleIndex(1, 0, random))
        assertNull(nextShuffleIndex(0, -1, random))
        // The mode-level entry uses the same rule.
        val viaMode = nextIndexForMode(PlayMode.Shuffle, 4, 1, Random(7))
        assertTrue(viaMode != null && viaMode != 1)
    }

    @Test fun shuffleStartIndexIsAnyIndex() {
        assertEquals(0, shuffleStartIndex(1, Random(1)))
        // Android: an empty queue yields 0 (callers guard on emptiness).
        assertEquals(0, shuffleStartIndex(0, Random(1)))
        val v = shuffleStartIndex(6, Random(3))
        assertTrue(v != null && v in 0..5)
    }

    @Test fun modeTapCycles() {
        // Tapping the active segment returns to Sequential; others switch.
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.Shuffle, PlayMode.Shuffle))
        assertEquals(PlayMode.RepeatOne, nextModeAfterTap(PlayMode.Sequential, PlayMode.RepeatOne))
        assertEquals(PlayMode.Shuffle, nextModeAfterTap(PlayMode.RepeatOne, PlayMode.Shuffle))
    }

    @Test fun singleButtonTapOnlyTogglesShuffle() {
        assertEquals(PlayMode.Sequential, nextModeAfterSingleButtonTap(PlayMode.Shuffle))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.Sequential))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.RepeatAll))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.RepeatOne))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.Reverse))
    }

    @Test fun queueSegmentsMapModes() {
        assertEquals(0, queueModeSegment(PlayMode.Sequential))
        assertEquals(0, queueModeSegment(PlayMode.RepeatAll))
        assertEquals(0, queueModeSegment(PlayMode.Reverse))
        assertEquals(1, queueModeSegment(PlayMode.Shuffle))
        assertEquals(2, queueModeSegment(PlayMode.RepeatOne))
    }

    @Test fun detailPlayButtonTruthTable() {
        // Different queue → Play (start this list from the top).
        assertEquals(
            DetailPlayButtonState.Play,
            detailPlayButtonState("playlist:1", "playlist:2", isPlaying = true, queueEmpty = false),
        )
        // Same queue + playing → Pause; same queue + paused → Resume.
        assertEquals(
            DetailPlayButtonState.Pause,
            detailPlayButtonState("playlist:1", "playlist:1", isPlaying = true, queueEmpty = false),
        )
        assertEquals(
            DetailPlayButtonState.Resume,
            detailPlayButtonState("playlist:1", "playlist:1", isPlaying = false, queueEmpty = false),
        )
        // Empty queue never matches.
        assertEquals(
            DetailPlayButtonState.Play,
            detailPlayButtonState("playlist:1", "playlist:1", isPlaying = true, queueEmpty = true),
        )
    }

    @Test fun queueRowStates() {
        assertEquals(QueueRowState.Current, queueRowState(2, 2, reverse = false))
        assertEquals(QueueRowState.Played, queueRowState(2, 1, reverse = false))
        assertEquals(QueueRowState.Upcoming, queueRowState(2, 3, reverse = false))
        // Reverse playback: rows BELOW the current one have already played.
        assertEquals(QueueRowState.Played, queueRowState(2, 3, reverse = true))
        assertEquals(QueueRowState.Upcoming, queueRowState(2, 1, reverse = true))
        // No current song: everything is upcoming.
        assertEquals(QueueRowState.Upcoming, queueRowState(-1, 0, reverse = false))
    }
}
