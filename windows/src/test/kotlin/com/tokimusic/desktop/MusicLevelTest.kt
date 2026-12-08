package com.tokimusic.desktop

import com.tokimusic.desktop.player.LevelEarningLabels
import com.tokimusic.desktop.player.MusicLevel
import com.tokimusic.desktop.player.MusicLevelStore
import com.tokimusic.desktop.player.formatPointCount
import com.tokimusic.desktop.player.levelEarningRows
import java.io.File
import java.util.Calendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 0141 node 3: the music-level port (Android data/MusicLevel.kt) — the
 * pure rules against their Android anchors, and the store's day-cap /
 * rollover behaviour against explicit timestamps.
 */
class MusicLevelTest {

    @Test
    fun levelFloorAnchors() {
        assertEquals(0, MusicLevel.levelFloor(1))
        assertEquals(240, MusicLevel.levelFloor(2))
        assertEquals(540, MusicLevel.levelFloor(3))
        assertEquals(37_500, MusicLevel.levelFloor(25))
        assertEquals(540, MusicLevel.nextLevelFloor(2))
        assertEquals(null, MusicLevel.nextLevelFloor(25))
    }

    @Test
    fun levelForPointsBoundaries() {
        assertEquals(1, MusicLevel.levelForPoints(0))
        assertEquals(1, MusicLevel.levelForPoints(239))
        assertEquals(2, MusicLevel.levelForPoints(240))
        assertEquals(2, MusicLevel.levelForPoints(539))
        assertEquals(3, MusicLevel.levelForPoints(540))
        assertEquals(25, MusicLevel.levelForPoints(37_500))
        assertEquals(25, MusicLevel.levelForPoints(1_000_000_000))
    }

    @Test
    fun progressInLevelValues() {
        assertEquals(0f, MusicLevel.progressInLevel(0))
        // Level 2 spans 240..540: 300 is 60/300 of the way.
        assertEquals(0.2f, MusicLevel.progressInLevel(300), 0.0001f)
        assertEquals(1f, MusicLevel.progressInLevel(37_500))
    }

    @Test
    fun rawPointsAndCompletion() {
        assertEquals(5, MusicLevel.rawPoints(180, completed = true))
        assertEquals(3, MusicLevel.rawPoints(180, completed = false))
        assertEquals(2, MusicLevel.rawPoints(0, completed = true))
        assertTrue(MusicLevel.isCompleted(9, 10_000))
        assertFalse(MusicLevel.isCompleted(8, 10_000))
        assertFalse(MusicLevel.isCompleted(9, 0))
        assertFalse(MusicLevel.isCompleted(0, 10_000))
    }

    @Test
    fun cappedGainClampsToDailyCap() {
        assertEquals(10, MusicLevel.cappedGain(10, todayPoints = 0))
        assertEquals(5, MusicLevel.cappedGain(10, todayPoints = 130))
        assertEquals(0, MusicLevel.cappedGain(10, todayPoints = 135))
        assertEquals(0, MusicLevel.cappedGain(-1, todayPoints = 0))
    }

    @Test
    fun formatPointCountGroups() {
        assertEquals("0", formatPointCount(0))
        assertEquals("999", formatPointCount(999))
        assertEquals("1,234", formatPointCount(1234))
        assertEquals("37,500", formatPointCount(37_500))
    }

    private fun at(year: Int, month0: Int, day: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            set(year, month0, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun storeRecordDayCapAndRollover() {
        val dir = createTempDir("music-level-test")
        try {
            val file = File(dir, "level.json")
            val store = MusicLevelStore(file)
            val day1 = at(2026, Calendar.DECEMBER, 7, 10)
            val day2 = at(2026, Calendar.DECEMBER, 8, 10)

            // One full hour + completion: 60 minutes + 2 bonus = 62.
            assertEquals(62, store.record(playedSeconds = 3600, completed = true, nowMs = day1))
            var snap = store.snapshot(day1)
            assertEquals(62, snap.totalPoints)
            assertEquals(62, snap.todayPoints)
            assertEquals(60, snap.todayMinutePoints)
            assertEquals(1, snap.todayCompletions)
            assertEquals(1, snap.level)

            assertEquals(62, store.record(playedSeconds = 3600, completed = true, nowMs = day1))
            assertEquals(124, store.snapshot(day1).totalPoints)

            // Third hour would earn 62 but only 11 remain under the cap.
            assertEquals(11, store.record(playedSeconds = 3600, completed = true, nowMs = day1))
            snap = store.snapshot(day1)
            assertEquals(135, snap.todayPoints)
            assertEquals(135, snap.totalPoints)

            // Cap reached: further plays earn nothing today.
            assertEquals(0, store.record(playedSeconds = 3600, completed = true, nowMs = day1))

            // Next day: counters reset, total keeps accumulating.
            assertEquals(1, store.record(playedSeconds = 60, completed = false, nowMs = day2))
            snap = store.snapshot(day2)
            assertEquals(136, snap.totalPoints)
            assertEquals(1, snap.todayPoints)
            assertEquals(1, snap.todayMinutePoints)
            assertEquals(0, snap.todayCompletions)

            // Snapshot on a later day presents today's counters as 0
            // without touching the stored total.
            val day3 = at(2026, Calendar.DECEMBER, 9, 10)
            val snap3 = store.snapshot(day3)
            assertEquals(136, snap3.totalPoints)
            assertEquals(0, snap3.todayPoints)

            // Persistence: a fresh store over the same file sees the same totals.
            assertEquals(136, MusicLevelStore(file).snapshot(day2).totalPoints)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun earningRowsMirrorTodayCounters() {
        val dir = createTempDir("music-level-rows")
        try {
            val store = MusicLevelStore(File(dir, "level.json"))
            val now = at(2026, Calendar.DECEMBER, 7, 10)
            store.record(playedSeconds = 600, completed = true, nowMs = now)
            store.record(playedSeconds = 0, completed = true, nowMs = now)
            val snap = store.snapshot(now)
            assertEquals(10, snap.todayMinutePoints)
            assertEquals(2, snap.todayCompletions)
            assertEquals(14, snap.todayPoints)

            val rows = levelEarningRows(snap, LevelEarningLabels())
            assertEquals(2, rows.size)
            assertEquals("听歌时长", rows[0].title)
            assertEquals("今日已得 10 分", rows[0].progressText)
            assertEquals(10f / 135f, rows[0].fraction, 0.0001f)
            assertEquals("整首听完奖励", rows[1].title)
            assertEquals("今日已完成 2 首 · +4 分", rows[1].progressText)
            assertEquals(14f / 135f, rows[1].fraction, 0.0001f)
        } finally {
            dir.deleteRecursively()
        }
    }
}
