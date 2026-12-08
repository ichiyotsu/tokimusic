package com.tokimusic.desktop

import com.tokimusic.desktop.ui.screens.levelProgressLabelOffsetPx
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 0141 node 3: the level-progress label placement (Android
 * levelProgressLabelOffsetPx) — the points label is centred on the
 * fill's right edge, clamped so it never leaves the track, with an
 * optional inner inset at both ends.
 */
class LevelDetailMathTest {

    @Test
    fun labelCentresOnFillEdge() {
        // Bar 200, label 40, half full: centre at 100 → offset 80.
        assertEquals(80, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 40, progress = 0.5f))
        assertEquals(30, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 40, progress = 0.25f))
    }

    @Test
    fun labelClampsInsideTrack() {
        // Empty fill: label parks at the left edge.
        assertEquals(0, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 40, progress = 0f))
        // Full fill: label's right edge stops at the track's right edge.
        assertEquals(160, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 40, progress = 1f))
        // Inset pulls both clamps inward.
        assertEquals(6, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 40, progress = 0f, insetPx = 6))
        assertEquals(154, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 40, progress = 1f, insetPx = 6))
    }

    @Test
    fun degenerateSizesStayAtZero() {
        assertEquals(0, levelProgressLabelOffsetPx(barWidthPx = 0, labelWidthPx = 40, progress = 0.5f))
        assertEquals(0, levelProgressLabelOffsetPx(barWidthPx = 200, labelWidthPx = 0, progress = 0.5f))
        // Label wider than the bar: no travel room.
        assertEquals(0, levelProgressLabelOffsetPx(barWidthPx = 30, labelWidthPx = 40, progress = 1f))
    }
}
