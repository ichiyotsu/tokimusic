package com.tokimusic.desktop

import com.tokimusic.desktop.player.PlayEvent
import com.tokimusic.desktop.player.PlayEventLog
import com.tokimusic.desktop.player.PlaybackStatsStore
import com.tokimusic.desktop.player.recentDistinct
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 0141 node 3: the local listening-data stores (Android PlaybackStatsStore
 * / PlayEventLog) — bucket accounting, ordering, dedupe and the raw cap.
 */
class PlaybackStoresTest {

    @Test
    fun statsBucketsAccumulate() {
        val dir = createTempDir("stats-test")
        try {
            val file = File(dir, "stats.json")
            val today = LocalDate.of(2026, 12, 7)
            val store = PlaybackStatsStore(file)
            store.addPlayed(90_000, today)
            store.addPlayed(30_000, today)
            assertEquals(120_000L, store.totalMillis())
            assertEquals(2L, store.totalMinutes())
            assertEquals(120_000L, store.dayMillis(today))
            assertEquals(120_000L, store.monthMillis(2026, 12))
            assertEquals(listOf(today to 120_000L), store.monthDays(2026, 12))
            assertEquals(120_000L, store.yearMillis(2026))
            assertEquals(listOf(12 to 120_000L), store.yearMonths(2026))

            val reopened = PlaybackStatsStore(file)
            assertEquals(120_000L, reopened.totalMillis())
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun event(id: Long, atMs: Long, source: String = "NETEASE") = PlayEvent(
        songId = id, source = source, artistNames = listOf("a"), playedSeconds = 30, playedAtMs = atMs,
    )

    @Test
    fun eventLogOrdersNewestFirst() {
        val dir = createTempDir("events-test")
        try {
            val log = PlayEventLog(File(dir, "events.json"))
            log.insert(event(1, atMs = 1_000))
            log.insert(event(2, atMs = 2_000))
            val recent = log.recentEvents(10)
            assertEquals(listOf(2L, 1L), recent.map { it.songId })
            assertEquals(listOf(2_000L, 1_000L), recent.map { it.playedAtMs })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun recentDistinctKeepsNewestPerSong() {
        val events = listOf(event(1, 300), event(2, 200), event(1, 100), event(3, 50))
        assertEquals(listOf(1L, 2L, 3L), recentDistinct(events, 10).map { it.songId })
        assertEquals(300L, recentDistinct(events, 10).first().playedAtMs)
        assertEquals(2, recentDistinct(events, 2).size)
        // Same id under another source is a different song.
        val mixed = listOf(event(1, 300), event(1, 200, source = "QQ"))
        assertEquals(2, recentDistinct(mixed, 10).size)
    }

    @Test
    fun eventLogCapTrimsOldest() {
        val dir = createTempDir("events-cap")
        try {
            // Seed a full log directly in the on-disk format (a bare JSON
            // array) — inserting 20k events one by one would rewrite the
            // file 20k times.
            val file = File(dir, "events.json")
            val sb = StringBuilder("[")
            for (i in 1..PlayEventLog.MAX_RAW_EVENTS) {
                if (i > 1) sb.append(',')
                sb.append("{\"songId\":").append(i)
                    .append(",\"source\":\"NETEASE\",\"artists\":[\"a\"],\"playedSeconds\":1,\"playedAtMs\":")
                    .append(i).append('}')
            }
            sb.append(']')
            file.writeText(sb.toString())

            val log = PlayEventLog(file)
            log.insert(event(777, atMs = 99_999))
            val all = log.recentEvents(PlayEventLog.MAX_RAW_EVENTS + 10)
            assertEquals(PlayEventLog.MAX_RAW_EVENTS, all.size)
            assertEquals(777L, all.first().songId)
            assertTrue(all.none { it.songId == 1L }) // oldest trimmed away
        } finally {
            dir.deleteRecursively()
        }
    }
}
