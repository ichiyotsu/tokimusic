package com.tokimusic.desktop

import com.tokimusic.desktop.ui.layout.JoinDates
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.layout.WindowLayoutClass
import java.time.LocalDate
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

    @Test fun coverColumnsAndCellClamp() {
        // Android GridCellMath expectations: columns by the 128 minimum, cell clamped at 200.
        assertEquals(8, LayoutMath.coverColumns(1232f))
        assertEquals(140f, LayoutMath.coverCellWidth(1232f, 8), 0.01f)
        assertEquals(2, LayoutMath.coverColumns(352f))
        // The 200 max clamp binds when a fixed small column count splits a wide pane.
        assertEquals(200f, LayoutMath.coverCellWidth(1000f, 2), 0.01f)
    }

    @Test fun recommendCountsFollowAndroid() {
        // 0132 item 8 locked values: 752 -> 8, 1232 -> 16, 352 -> 4 visible (columns x 2 rows).
        assertEquals(8, LayoutMath.recommendVisibleCount(752f))
        assertEquals(16, LayoutMath.recommendVisibleCount(1232f))
        assertEquals(4, LayoutMath.recommendVisibleCount(352f))
        // 0130: four-across card width on a 1232 content width = (1232 - 3*16) / 4.
        assertEquals(296f, LayoutMath.recommendCardWidth(1232f, 4), 0.01f)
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

    @Test fun joinDates() {
        assertEquals(10, JoinDates.daysSince(0L, 10L * 86_400_000L))
        assertEquals(0, JoinDates.daysSince(5_000L, 1_000L))
        assertEquals("2026-11-27", JoinDates.joinDateFromDays(10, LocalDate.of(2026, 12, 7)))
        assertEquals("1970-01-01", JoinDates.formatJoinDate(0L))
    }
}
