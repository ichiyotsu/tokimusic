package com.tokimusic.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** 0.1.13 第 24 项：关注歌手 id 集合的增删（纯函数）。 */
class FollowedArtistsTest {

    @Test
    fun toggleAddsAndRemoves() {
        val empty = emptySet<Long>()
        assertEquals(setOf(42L), toggleFollowedIds(empty, 42L))
        assertEquals(emptySet<Long>(), toggleFollowedIds(setOf(42L), 42L))
        assertEquals(setOf(1L, 2L), toggleFollowedIds(setOf(1L), 2L))
        assertEquals(setOf(2L), toggleFollowedIds(setOf(1L, 2L), 1L))
    }

    // 本轮（0136）第 4 条：补记批次识别——共享同一时间戳（>0）的
    // 记录判为补记；单例与 0（无记录）不判。
    @Test
    fun backfilledFollowIdsFindsSharedTimestamps() {
        val times = mapOf(
            1L to 1_700_000_000_000L, // 补记批次（三人同毫秒）
            2L to 1_700_000_000_000L,
            3L to 1_700_000_000_000L,
            4L to 1_700_500_000_000L, // App 内单独关注（单例）
            5L to 0L, // 无记录
        )
        assertEquals(setOf(1L, 2L, 3L), backfilledFollowIds(times))
        assertEquals(emptySet<Long>(), backfilledFollowIds(emptyMap()))
        assertEquals(emptySet<Long>(), backfilledFollowIds(mapOf(9L to 5L)))
    }

    // 0.1.18 第 21 项：关注天数按日历天算——关注当天 1 天，之后每个
    // 日历天 +1（不满 24 小时跨天也 +1）；未来时间按 1 天算。
    @Test
    fun followDaysCountsCalendarDays() {
        val utc = java.time.ZoneId.of("UTC")
        val follow = java.time.Instant.parse("2026-11-20T10:00:00Z").toEpochMilli()
        assertEquals(1, com.tokimusic.app.ui.artist.followDays(follow, follow, utc))
        // 次日早上（未满 24 小时，但已跨日历天）→ 2 天。
        val nextMorning = java.time.Instant.parse("2026-11-21T09:00:00Z").toEpochMilli()
        assertEquals(2, com.tokimusic.app.ui.artist.followDays(follow, nextMorning, utc))
        val fiveDaysLater = java.time.Instant.parse("2026-11-25T10:00:00Z").toEpochMilli()
        assertEquals(6, com.tokimusic.app.ui.artist.followDays(follow, fiveDaysLater, utc))
        // 记录时间在未来（时钟偏差）→ 1 天。
        assertEquals(1, com.tokimusic.app.ui.artist.followDays(fiveDaysLater, follow, utc))
    }
}
