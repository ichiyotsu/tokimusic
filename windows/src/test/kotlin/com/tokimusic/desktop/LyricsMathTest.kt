package com.tokimusic.desktop

import com.tokimusic.desktop.data.lyric.LyricLine
import com.tokimusic.desktop.data.lyric.LyricWord
import com.tokimusic.desktop.data.lyric.YrcParser
import com.tokimusic.desktop.ui.components.VisualLineSegment
import com.tokimusic.desktop.ui.components.lyricAnchorPx
import com.tokimusic.desktop.ui.components.lyricDistanceBlurPx
import com.tokimusic.desktop.ui.components.lyricFocusIndex
import com.tokimusic.desktop.ui.components.lyricLineDistance
import com.tokimusic.desktop.ui.components.lyricSeekTargetMs
import com.tokimusic.desktop.ui.components.segmentCharProgress
import com.tokimusic.desktop.ui.components.segmentPixelProgress
import com.tokimusic.desktop.ui.components.visualLineProgresses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lyrics math ported from Android LyricsScreen.kt + YrcParser.kt:
 * distance blur (3.5px per line of distance, cap 14), the focus anchor
 * (20% of the viewport, caller-supplied floor), per-char karaoke windows
 * (each char sweeps inside its own slice of its word), and the segment
 * progress fallbacks (pixels -> chars).
 */
class LyricsMathTest {

    @Test fun distanceBlurStepsAndCap() {
        assertEquals(0f, lyricDistanceBlurPx(0))
        assertEquals(3.5f, lyricDistanceBlurPx(1))
        assertEquals(7f, lyricDistanceBlurPx(2))
        assertEquals(14f, lyricDistanceBlurPx(4))
        assertEquals(14f, lyricDistanceBlurPx(40))
        assertEquals(0f, lyricDistanceBlurPx(-3))
    }

    @Test fun focusIndexFallsBackToFirstLine() {
        assertEquals(0, lyricFocusIndex(activeIndex = -1, lineCount = 5))
        assertEquals(3, lyricFocusIndex(activeIndex = 3, lineCount = 5))
        assertEquals(4, lyricFocusIndex(activeIndex = 9, lineCount = 5))
        assertEquals(0, lyricFocusIndex(activeIndex = 2, lineCount = 0))
    }

    @Test fun lineDistanceUsesFocus() {
        assertEquals(2, lyricLineDistance(index = 5, activeIndex = 3, lineCount = 8))
        // Before the first line starts, distance is measured from line 0.
        assertEquals(2, lyricLineDistance(index = 2, activeIndex = -1, lineCount = 8))
    }

    @Test fun anchorIsTwentyPercentWithFloor() {
        // Floor = 92dp at density 2 = 184px; 20% of 2000px = 400px wins there.
        assertEquals(400, lyricAnchorPx(viewportHeightPx = 2000, minAnchorPx = 184))
        assertEquals(184, lyricAnchorPx(viewportHeightPx = 600, minAnchorPx = 184))
        assertEquals(184, lyricAnchorPx(viewportHeightPx = 0, minAnchorPx = 184))
    }

    @Test fun seekTargetIsLineStart() {
        val line = LyricLine(startMs = 12_345, durationMs = 2_000, words = listOf(LyricWord(12_345, 2_000, "x")))
        assertEquals(12_345L, lyricSeekTargetMs(line))
    }

    private fun wordLine(): LyricLine = LyricLine(
        startMs = 1_000, durationMs = 2_000,
        words = listOf(
            LyricWord(startMs = 1_000, durationMs = 500, text = "ab"),
            LyricWord(startMs = 1_500, durationMs = 500, text = "cd"),
        ),
    )

    @Test fun charProgressesSweepPerCharWindows() {
        val line = wordLine()
        // Char windows: a=1000-1250, b=1250-1500, c=1500-1750, d=1750-2000.
        assertTrue(YrcParser.charProgresses(line, 500).all { it == 0f })
        assertEquals(listOf(1f, 0.5f, 0f, 0f), YrcParser.charProgresses(line, 1_375))
        assertEquals(listOf(1f, 1f, 1f, 0f), YrcParser.charProgresses(line, 1_750))
        assertTrue(YrcParser.charProgresses(line, 9_999).all { it == 1f })
        // LRC lines have no char windows at all (row-level fallback).
        val lrc = LyricLine(startMs = 0, durationMs = 2_000, words = emptyList())
        assertTrue(YrcParser.charProgresses(lrc, 1_000).isEmpty())
    }

    @Test fun visualLineProgressesSplitBySegment() {
        val one = listOf(VisualLineSegment(0, 4))
        assertEquals(listOf(0.625f), visualLineProgresses(2.5f, one))
        assertEquals(listOf(0f), visualLineProgresses(0f, one))
        assertEquals(listOf(1f), visualLineProgresses(9f, one))
        val two = listOf(VisualLineSegment(0, 2), VisualLineSegment(2, 4))
        assertEquals(listOf(1f, 0.5f), visualLineProgresses(3f, two))
    }

    @Test fun segmentProgressCharAndPixel() {
        val progresses = listOf(1f, 1f, 0.5f, 0f)
        val whole = VisualLineSegment(0, 4)
        // Char口径: plain average over the segment.
        assertEquals(0.625f, segmentCharProgress(progresses, whole), 0.001f)
        assertEquals(0.25f, segmentCharProgress(progresses, VisualLineSegment(2, 4)), 0.001f)
        // Pixel口径: weighted by measured widths; equal widths == average.
        assertEquals(0.625f, segmentPixelProgress(progresses, listOf(10f, 10f, 10f, 10f), whole), 0.001f)
        // Wide first char dominates: (1*30 + 1*10 + 0.5*10 + 0) / 50 = 0.9.
        assertEquals(0.9f, segmentPixelProgress(progresses, listOf(30f, 10f, 10f, 0f), whole), 0.001f)
        // No measured widths yet: fall back to the char口径.
        assertEquals(0.625f, segmentPixelProgress(progresses, listOf(0f, 0f, 0f, 0f), whole), 0.001f)
    }
}
