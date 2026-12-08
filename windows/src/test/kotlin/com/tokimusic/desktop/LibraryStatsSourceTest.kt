package com.tokimusic.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 0141 node 3: Library stats-source resolution (Android
 * resolveLibraryStatsSource) and the scrobble decision (Android
 * scrobbleReportSeconds) — full truth tables.
 */
class LibraryStatsSourceTest {

    @Test
    fun statsSourceTruthTable() {
        // Neither source enabled: local no matter what was requested.
        assertEquals(LibraryStatsSource.LOCAL, resolveLibraryStatsSource(false, false, LibraryStatsSource.BOTH))
        assertEquals(LibraryStatsSource.LOCAL, resolveLibraryStatsSource(false, false, LibraryStatsSource.NETEASE))
        // Exactly one source enabled: that source.
        assertEquals(LibraryStatsSource.NETEASE, resolveLibraryStatsSource(true, false, LibraryStatsSource.BOTH))
        assertEquals(LibraryStatsSource.QQ, resolveLibraryStatsSource(false, true, LibraryStatsSource.BOTH))
        // Both enabled: the requested source comes back verbatim (the
        // BOTH -> LOCAL display mapping lives in the stats UI layer,
        // exactly as on Android).
        assertEquals(LibraryStatsSource.NETEASE, resolveLibraryStatsSource(true, true, LibraryStatsSource.NETEASE))
        assertEquals(LibraryStatsSource.QQ, resolveLibraryStatsSource(true, true, LibraryStatsSource.QQ))
        assertEquals(LibraryStatsSource.LOCAL, resolveLibraryStatsSource(true, true, LibraryStatsSource.LOCAL))
        assertEquals(LibraryStatsSource.BOTH, resolveLibraryStatsSource(true, true, LibraryStatsSource.BOTH))
    }

    @Test
    fun scrobbleThresholdIsFourMinutesOrTrackLength() {
        // Played past the 240s threshold of a longer track: report.
        assertEquals(240, scrobbleReportSeconds(playedMs = 240_000, durationMs = 300_000, reported = false, ended = false))
        // Short track: its own duration is the threshold.
        assertEquals(200, scrobbleReportSeconds(playedMs = 200_000, durationMs = 120_000, reported = false, ended = false))
        // Unknown duration falls back to the 240s threshold.
        assertEquals(240, scrobbleReportSeconds(playedMs = 240_000, durationMs = 0, reported = false, ended = false))
        // Below threshold and still playing: nothing yet.
        assertNull(scrobbleReportSeconds(playedMs = 100_000, durationMs = 300_000, reported = false, ended = false))
    }

    @Test
    fun scrobbleEndedRuleAndAlreadyReported() {
        // Ended with >= 30s played: report the partial play.
        assertEquals(100, scrobbleReportSeconds(playedMs = 100_000, durationMs = 300_000, reported = false, ended = true))
        // Ended under 30s: never reported.
        assertNull(scrobbleReportSeconds(playedMs = 20_000, durationMs = 300_000, reported = false, ended = true))
        // Already reported this play: no duplicate.
        assertNull(scrobbleReportSeconds(playedMs = 240_000, durationMs = 300_000, reported = true, ended = false))
        assertNull(scrobbleReportSeconds(playedMs = 0, durationMs = 300_000, reported = false, ended = true))
    }
}
