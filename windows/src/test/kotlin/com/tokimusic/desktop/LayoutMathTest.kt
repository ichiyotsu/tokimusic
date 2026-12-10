package com.tokimusic.desktop

import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.layout.WindowLayoutClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LayoutMathTest {
    @Test fun breakpointsClassify() {
        assertEquals(WindowLayoutClass.Compact, LayoutMath.classify(999f))
        assertEquals(WindowLayoutClass.Pad, LayoutMath.classify(1000f))
        assertEquals(WindowLayoutClass.Pad, LayoutMath.classify(1399f))
        assertEquals(WindowLayoutClass.Wide, LayoutMath.classify(1400f))
        assertFalse(LayoutMath.isPadLayout(640f))
        assertTrue(LayoutMath.isPadLayout(1100f))
    }

    @Test fun windowMinimumSizeAndClamp() {
        // 0143 item 1: the long-documented 640x480 floor, now enforced as
        // the AWT minimum size; clampWindowSizeDp is its pure form.
        assertEquals(640f, LayoutMath.MIN_WINDOW_WIDTH_DP)
        assertEquals(480f, LayoutMath.MIN_WINDOW_HEIGHT_DP)
        assertEquals(640f to 480f, LayoutMath.clampWindowSizeDp(320f, 200f))
        assertEquals(640f to 900f, LayoutMath.clampWindowSizeDp(500f, 900f))
        assertEquals(1100f to 760f, LayoutMath.clampWindowSizeDp(1100f, 760f))
        // The floor is a Compact width: the smallest allowed window must
        // not silently classify as Pad.
        assertEquals(WindowLayoutClass.Compact, LayoutMath.classify(LayoutMath.MIN_WINDOW_WIDTH_DP))
    }

    @Test fun coverColumnsAndCellClamp() {
        // Android GridCellMath expectations: columns by the 128 minimum, cell clamped at 200.
        assertEquals(8, LayoutMath.coverColumns(1232f))
        assertEquals(140f, LayoutMath.coverCellWidth(1232f, 8), 0.01f)
        assertEquals(2, LayoutMath.coverColumns(352f))
        // The 200 max clamp binds when a fixed small column count splits a wide pane.
        assertEquals(200f, LayoutMath.coverCellWidth(1000f, 2), 0.01f)
    }

    @Test fun recommendCountsFollowAndroid() {
        // Android GridCellMath.gridColumnsFor(contentWidth, COVER_MIN 128, spacing 16)
        // = ((W + 16) / 144).toInt(); visible = columns x HOME_PLAYLIST_ROWS (2).
        // 752 -> 5 columns -> 10; 1232 -> 8 -> 16; 352 -> 2 -> 4.
        // (The pre-0141 desktop math used a 140dp minimum and gave 8 at 752 —
        //  that was a desktop invention, corrected by the port.)
        assertEquals(10, LayoutMath.recommendVisibleCount(752f))
        assertEquals(16, LayoutMath.recommendVisibleCount(1232f))
        assertEquals(4, LayoutMath.recommendVisibleCount(352f))
        // 0130: four-across card width on a 1232 content width = (1232 - 3*16) / 4.
        assertEquals(296f, LayoutMath.recommendCardWidth(1232f, 4), 0.01f)
        // Home recommend grid height: rows x (cell + 76 text) + (rows-1) x 16.
        assertEquals(448f, LayoutMath.homeRecommendGridHeightDp(140f), 0.01f)
    }

    @Test fun gridCellWidthClampsMaxOnly() {
        // Android gridCellWidthDp clamps at the MAX only; a narrow pane keeps
        // a sub-minimum cell instead of stretching (GridCellMath.kt).
        assertEquals(100f, LayoutMath.gridCellWidthDp(100f, 128f, 200f), 0.01f)
        // fixedColumnsCellWidthDp: same split + max clamp for an explicit count.
        assertEquals(200f, LayoutMath.fixedColumnsCellWidthDp(1000f, 2, 200f), 0.01f)
    }

    @Test fun artistPillTopPadding() {
        // ArtistScreen.artistPillListTopPaddingDp = max(0, topPadding - 60).
        assertEquals(40f, LayoutMath.artistPillListTopPaddingDp(100f), 0.01f)
        assertEquals(0f, LayoutMath.artistPillListTopPaddingDp(50f), 0.01f)
    }

    @Test fun padPlayerFormulasDirect() {
        // PlayerScreen.padPlayerLeftWidthDp / padPlayerCoverWidthDp (0136).
        assertEquals(640f, LayoutMath.padPlayerLeftWidthDp(1280f), 0.01f)
        assertEquals(376f, LayoutMath.padPlayerLeftWidthDp(700f), 0.01f)
        assertEquals(473.6f, LayoutMath.padPlayerCoverWidthDp(592f), 0.01f)
        assertEquals(328f, LayoutMath.padPlayerCoverWidthDp(352f), 0.01f)
    }

    @Test fun playerWidths() {
        assertEquals(640f, LayoutMath.playerLeftWidth(1280f), 0.01f) // pure 5:5
        assertEquals(376f, LayoutMath.playerLeftWidth(700f), 0.01f)  // floor engages
        // 0136: cover = inner x 0.80 with the 328 floor at the 410 junction.
        assertEquals(473.6f, LayoutMath.playerCoverWidth(592f), 0.01f)
        assertEquals(328f, LayoutMath.playerCoverWidth(352f), 0.01f)
        assertEquals(328f, LayoutMath.playerCoverWidth(410f), 0.01f)
    }

    @Test fun paneRatios() {
        val w = LayoutMath.paneWidths(1000f, 0f, 1f, 4f, 5f)
        assertEquals(listOf(100f, 400f, 500f), w)
        val w2 = LayoutMath.paneWidths(1032f, 16f, 4f, 6f)
        assertEquals(406.4f, w2[0], 0.01f)
        assertEquals(609.6f, w2[1], 0.01f)
    }
}
