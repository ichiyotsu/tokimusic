package com.tokimusic.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 0.1.12 播放器升级：播放模式切换、随机下一首、随机起始下标。 */
class PlayModeTest {

    @Test
    fun tappingInactivePillActivatesIt() {
        assertEquals(PlayMode.Shuffle, nextModeAfterTap(PlayMode.Sequential, PlayMode.Shuffle))
        assertEquals(PlayMode.Reverse, nextModeAfterTap(PlayMode.Sequential, PlayMode.Reverse))
        assertEquals(PlayMode.RepeatAll, nextModeAfterTap(PlayMode.Shuffle, PlayMode.RepeatAll))
        assertEquals(PlayMode.RepeatOne, nextModeAfterTap(PlayMode.RepeatAll, PlayMode.RepeatOne))
    }

    @Test
    fun tappingActivePillReturnsToSequential() {
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.Shuffle, PlayMode.Shuffle))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.Reverse, PlayMode.Reverse))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.RepeatAll, PlayMode.RepeatAll))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.RepeatOne, PlayMode.RepeatOne))
    }

    @Test
    fun queueSegmentAlwaysSelectsExactlyOne() {
        // 0124 第 5 项 + 本轮（0135）：三段 = 顺序 / 随机 / 循环
        // （RepeatOne）；RepeatAll 与 Reverse 已无顶栏入口，归顺序段
        // ——任何状态下恰有一段选中。
        assertEquals(0, queueModeSegment(PlayMode.Sequential))
        assertEquals(1, queueModeSegment(PlayMode.Shuffle))
        assertEquals(2, queueModeSegment(PlayMode.RepeatOne))
        assertEquals(0, queueModeSegment(PlayMode.RepeatAll))
        assertEquals(0, queueModeSegment(PlayMode.Reverse))
    }

    @Test
    fun singleButtonTogglesSequentialAndShuffle() {
        // 0.1.14 第 7 项：歌单页单按钮位是“随机开 / 关”——随机时回顺
        // 序，其余（顺序 / 倒序 / 列表循环 / 单曲循环）都切到随机。
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.Sequential))
        assertEquals(PlayMode.Sequential, nextModeAfterSingleButtonTap(PlayMode.Shuffle))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.Reverse))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.RepeatAll))
        assertEquals(PlayMode.Shuffle, nextModeAfterSingleButtonTap(PlayMode.RepeatOne))
    }

    @Test
    fun tappingSequentialPillStaysSequential() {
        // 0.1.13 第 17 项：顺序播放 pill 是模式之一；点已激活的
        // 顺序 pill 回顺序（不变），点其他模式再点顺序切回顺序。
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.Sequential, PlayMode.Sequential))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.Shuffle, PlayMode.Sequential))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.Reverse, PlayMode.Sequential))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.RepeatAll, PlayMode.Sequential))
        assertEquals(PlayMode.Sequential, nextModeAfterTap(PlayMode.RepeatOne, PlayMode.Sequential))
    }

    @Test
    fun allModesAreMutuallyExclusive() {
        // 0.1.13 第 17 / 25 项 + 0.1.18 第 10 项：五个模式同一时间只能
        // 选一个——点任一 pill 得到且只得到该模式（单一 playMode 状态保证）。
        val modes = listOf(PlayMode.Sequential, PlayMode.Shuffle, PlayMode.Reverse, PlayMode.RepeatAll, PlayMode.RepeatOne)
        for (current in modes) {
            for (tapped in modes) {
                val next = nextModeAfterTap(current, tapped)
                assertTrue(next in modes)
                if (current == tapped) assertEquals(PlayMode.Sequential, next)
                else assertEquals(tapped, next)
            }
        }
    }

    @Test
    fun shuffleNextNeverRepeatsCurrent() {
        val random = Random(42)
        repeat(200) {
            val next = nextShuffleIndex(queueSize = 5, currentIndex = 2, random = random)
            assertTrue(next in 0 until 5)
            assertNotEquals(2, next)
        }
    }

    @Test
    fun shuffleNextWithTwoSongsIsTheOtherOne() {
        val random = Random(7)
        repeat(50) {
            assertEquals(1, nextShuffleIndex(queueSize = 2, currentIndex = 0, random = random))
            assertEquals(0, nextShuffleIndex(queueSize = 2, currentIndex = 1, random = random))
        }
    }

    @Test
    fun shuffleNextWithOneSongIsNull() {
        assertNull(nextShuffleIndex(queueSize = 1, currentIndex = 0))
        assertNull(nextShuffleIndex(queueSize = 0, currentIndex = -1))
    }

    @Test
    fun reverseNextGoesToPreviousIndexAndStopsAtFirst() {
        assertEquals(2, nextReverseIndex(queueSize = 5, currentIndex = 3))
        assertEquals(0, nextReverseIndex(queueSize = 5, currentIndex = 1))
        assertNull(nextReverseIndex(queueSize = 5, currentIndex = 0))
    }

    @Test
    fun reversePreviousGoesToNextIndexAndStopsAtLast() {
        assertEquals(4, prevReverseIndex(queueSize = 5, currentIndex = 3))
        assertEquals(1, prevReverseIndex(queueSize = 5, currentIndex = 0))
        assertNull(prevReverseIndex(queueSize = 5, currentIndex = 4))
        assertNull(prevReverseIndex(queueSize = 1, currentIndex = 0))
    }

    // ---- 本轮（0135）：nextIndexForMode 五模式「下一首」决策 ----

    @Test
    fun nextForSequentialAdvancesAndStopsAtEnd() {
        assertEquals(1, nextIndexForMode(PlayMode.Sequential, queueSize = 5, currentIndex = 0))
        assertEquals(4, nextIndexForMode(PlayMode.Sequential, queueSize = 5, currentIndex = 3))
        assertNull(nextIndexForMode(PlayMode.Sequential, queueSize = 5, currentIndex = 4))
        assertNull(nextIndexForMode(PlayMode.Sequential, queueSize = 1, currentIndex = 0))
    }

    @Test
    fun nextForShuffleNeverPicksCurrent() {
        val random = Random(99)
        repeat(200) {
            val next = nextIndexForMode(PlayMode.Shuffle, queueSize = 6, currentIndex = 4, random = random)
            assertTrue(next in 0 until 6)
            assertNotEquals(4, next)
        }
        // 两首时必是另一首；一首时无处可跳。
        assertEquals(1, nextIndexForMode(PlayMode.Shuffle, queueSize = 2, currentIndex = 0, random = Random(3)))
        assertNull(nextIndexForMode(PlayMode.Shuffle, queueSize = 1, currentIndex = 0))
    }

    @Test
    fun nextForReverseGoesBackAndStopsAtHead() {
        assertEquals(2, nextIndexForMode(PlayMode.Reverse, queueSize = 5, currentIndex = 3))
        assertEquals(0, nextIndexForMode(PlayMode.Reverse, queueSize = 5, currentIndex = 1))
        assertNull(nextIndexForMode(PlayMode.Reverse, queueSize = 5, currentIndex = 0))
        assertNull(nextIndexForMode(PlayMode.Reverse, queueSize = 1, currentIndex = 0))
    }

    @Test
    fun nextForRepeatAllWrapsAround() {
        assertEquals(3, nextIndexForMode(PlayMode.RepeatAll, queueSize = 5, currentIndex = 2))
        assertEquals(0, nextIndexForMode(PlayMode.RepeatAll, queueSize = 5, currentIndex = 4))
        // 单曲：回绕到自己（重播）。
        assertEquals(0, nextIndexForMode(PlayMode.RepeatAll, queueSize = 1, currentIndex = 0))
    }

    @Test
    fun nextForRepeatOneIsAlwaysCurrent() {
        // 用户原话：循环模式只能选中当前歌曲反复播放——任何位置、
        // 包括队尾与单曲，目标都是当前曲自己。
        for (size in 1..6) {
            for (i in 0 until size) {
                assertEquals(i, nextIndexForMode(PlayMode.RepeatOne, queueSize = size, currentIndex = i))
            }
        }
    }

    @Test
    fun nextForInvalidInputsIsNull() {
        // 空队列 / 下标越界：五种模式一律不动。
        val modes = listOf(PlayMode.Sequential, PlayMode.Shuffle, PlayMode.Reverse, PlayMode.RepeatAll, PlayMode.RepeatOne)
        for (mode in modes) {
            assertNull(nextIndexForMode(mode, queueSize = 0, currentIndex = 0))
            assertNull(nextIndexForMode(mode, queueSize = 5, currentIndex = -1))
            assertNull(nextIndexForMode(mode, queueSize = 5, currentIndex = 5))
        }
    }

    @Test
    fun shuffleStartIndexStaysInRange() {
        val random = Random(123)
        repeat(200) {
            assertTrue(shuffleStartIndex(queueSize = 8, random = random) in 0 until 8)
        }
        assertEquals(0, shuffleStartIndex(queueSize = 0))
    }
}
