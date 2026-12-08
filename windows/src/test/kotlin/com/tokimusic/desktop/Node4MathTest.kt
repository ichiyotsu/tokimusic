package com.tokimusic.desktop

import com.tokimusic.desktop.data.api.ApiErrorKind
import com.tokimusic.desktop.data.api.ApiException
import com.tokimusic.desktop.data.api.QrLoginPolicy
import com.tokimusic.desktop.ui.components.daysSince
import com.tokimusic.desktop.ui.components.formatTimingOffset
import com.tokimusic.desktop.ui.screens.JoinedDayEntry
import com.tokimusic.desktop.ui.screens.achievementDetail
import com.tokimusic.desktop.ui.screens.followDays
import com.tokimusic.desktop.ui.screens.formatJoinDate
import com.tokimusic.desktop.ui.screens.joinedDaysEntries
import java.io.IOException
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 0141 node 4 pure-function coverage: artist follow days + follow-set
 * helpers (Android AppViewModel/ArtistScreen), QR login poll policy
 * (Android QrLoginPolicy), the More panel's timing-offset label, and
 * the achievements join-days math (Android joinedDaysEntries /
 * formatJoinDate / achievementDetail). daysSince coverage moved here
 * from the deleted LayoutMath.JoinDates shim.
 */
class Node4MathTest {

    private val utc: ZoneId = ZoneId.of("UTC")
    private val dayMs = 86_400_000L

    // ---- followDays (calendar days, follow day counts as 1) ----

    @Test fun followDaysSameDayIsOne() {
        val follow = 1_767_268_800_000L // 2026-01-01T12:00Z
        assertEquals(1, followDays(follow, follow + 11 * 3_600_000L, utc))
    }

    @Test fun followDaysNextCalendarDayIsTwo() {
        val follow = 1_767_268_800_000L // 2026-01-01T12:00Z
        // 2026-01-02T00:30Z — only 12.5h later, but a new calendar day.
        assertEquals(2, followDays(follow, follow + 12 * 3_600_000L + 1_800_000L, utc))
    }

    @Test fun followDaysFutureTimestampClampsToOne() {
        val now = 1_767_268_800_000L
        assertEquals(1, followDays(now + 3 * dayMs, now, utc))
    }

    @Test fun followDaysCountsCalendarDays() {
        val follow = 1_767_268_800_000L
        assertEquals(31, followDays(follow, follow + 30 * dayMs, utc))
    }

    // ---- toggleFollowedIds / backfilledFollowIds ----

    @Test fun toggleFollowedIdsAddsAndRemoves() {
        assertEquals(setOf(7L), toggleFollowedIds(emptySet(), 7L))
        assertEquals(setOf(3L), toggleFollowedIds(setOf(3L, 7L), 7L))
    }

    @Test fun backfilledFollowIdsFindsSharedTimestamps() {
        // Two artists stamped with the same first-sync instant are the
        // backfilled batch; a singleton timestamp is a real in-app
        // follow and stays untouched; zero means "no record".
        val times = mapOf(1L to 5_000L, 2L to 5_000L, 3L to 9_000L, 4L to 0L)
        assertEquals(setOf(1L, 2L), backfilledFollowIds(times))
        assertEquals(emptySet(), backfilledFollowIds(mapOf(1L to 5_000L)))
        assertEquals(emptySet(), backfilledFollowIds(emptyMap()))
    }

    // ---- QrLoginPolicy ----

    @Test fun qrPollingStopsAtFailureCap() {
        assertTrue(QrLoginPolicy.shouldContinuePolling(0))
        assertTrue(QrLoginPolicy.shouldContinuePolling(QrLoginPolicy.MAX_CONSECUTIVE_POLL_FAILURES - 1))
        assertFalse(QrLoginPolicy.shouldContinuePolling(QrLoginPolicy.MAX_CONSECUTIVE_POLL_FAILURES))
    }

    @Test fun qrTransientFailureKinds() {
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.Unreachable)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.RateLimited)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.HttpStatus)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.Unknown)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(IOException("boom")))
        assertFalse(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.NotLoggedIn)))
        assertFalse(QrLoginPolicy.isTransientPollFailure(IllegalStateException("boom")))
    }

    // ---- formatTimingOffset ----

    @Test fun timingOffsetLabel() {
        assertEquals("0ms", formatTimingOffset(0))
        assertEquals("+250ms", formatTimingOffset(250))
        assertEquals("-500ms", formatTimingOffset(-500))
    }

    // ---- achievements join-days math ----

    @Test fun joinDateFormatsUtc() {
        assertEquals("1970-01-01", formatJoinDate(0L))
        assertEquals("2026-01-01", formatJoinDate(1_767_225_600_000L))
    }

    @Test fun joinedDaysEntriesGating() {
        val now = 1_767_225_600_000L
        // Nothing known: no rows at all.
        assertEquals(emptyList(), joinedDaysEntries(0L, null, now))
        // TokiMusic only.
        val tokiOnly = joinedDaysEntries(now - 9 * dayMs, null, now)
        assertEquals(1, tokiOnly.size)
        assertEquals("TokiMusic", tokiOnly[0].label)
        assertEquals(9, tokiOnly[0].days)
        assertEquals(formatJoinDate(now - 9 * dayMs), tokiOnly[0].joinedDateText)
        // NeteaseMusic with unknown createDays: row exists, days unknown.
        val unknown = joinedDaysEntries(0L, -1, now)
        assertEquals(1, unknown.size)
        assertNull(unknown[0].days)
        assertNull(unknown[0].joinedDateText)
        // NeteaseMusic with createDays: days are the server value, the
        // list date is back-computed from it.
        val known = joinedDaysEntries(0L, 10, now)
        assertEquals(10, known[0].days)
        assertEquals(formatJoinDate(now - 10 * dayMs), known[0].joinedDateText)
    }

    @Test fun achievementDetailTexts() {
        val toki = achievementDetail(JoinedDayEntry("TokiMusic", 42))
        assertEquals("TokiMusic 陪伴", toki.title)
        assertEquals("已加入 42 天", toki.progressText)
        assertEquals("已达成", toki.statusText)
        val neteaseUnknown = achievementDetail(JoinedDayEntry("NeteaseMusic", null))
        assertEquals("NeteaseMusic 陪伴", neteaseUnknown.title)
        assertEquals("已加入 — 天", neteaseUnknown.progressText)
        assertEquals("已达成（天数未知）", neteaseUnknown.statusText)
    }

    // ---- daysSince (moved from the deleted JoinDates shim coverage) ----

    @Test fun daysSinceFloorsAtZero() {
        val now = 1_767_225_600_000L
        assertEquals(0L, daysSince(now, now))
        assertEquals(3L, daysSince(now - 3 * dayMs - 1_000L, now))
        assertEquals(0L, daysSince(now + dayMs, now))
    }
}
