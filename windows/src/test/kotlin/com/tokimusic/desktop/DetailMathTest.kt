package com.tokimusic.desktop

import com.tokimusic.desktop.ui.layout.LayoutMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Detail-page math ported from Android DetailScaffold.kt (floating title
 * header indices) and PlayerScreen.kt (MiniPlayer Pro bottom-fade
 * fraction), 0141 node 2.
 */
class DetailMathTest {

    @Test fun floatingHeaderIndexByForm() {
        // Pad: the info column holds the title, the list starts with
        // content — header item is 0. Phone: cover (0) + title block (1)
        // precede the content, so the header item is 2.
        assertEquals(0, LayoutMath.detailFloatingHeaderIndex(pad = true))
        assertEquals(2, LayoutMath.detailFloatingHeaderIndex(pad = false))
    }

    @Test fun floatingHeaderShowsAfterFirstItemScrollsOut() {
        assertFalse(LayoutMath.floatingHeaderVisible(firstVisibleItemIndex = 0, headerItemIndex = 0))
        assertTrue(LayoutMath.floatingHeaderVisible(firstVisibleItemIndex = 1, headerItemIndex = 0))
        assertFalse(LayoutMath.floatingHeaderVisible(firstVisibleItemIndex = 2, headerItemIndex = 2))
        assertTrue(LayoutMath.floatingHeaderVisible(firstVisibleItemIndex = 3, headerItemIndex = 2))
    }

    @Test fun miniProBottomFadeFraction() {
        // Unmeasured panel: Android falls back to 1f (the gradient bottom).
        assertEquals(1f, LayoutMath.miniProBottomFadeFraction(panelHeightPx = 0, bottomInsetPx = 48f))
        assertEquals(1f, LayoutMath.miniProBottomFadeFraction(panelHeightPx = -5, bottomInsetPx = 48f))
        // 24dp inset at density 2 = 48px in a 480px panel: fade ends at 0.9.
        assertEquals(0.9f, LayoutMath.miniProBottomFadeFraction(panelHeightPx = 480, bottomInsetPx = 48f), 0.001f)
        // Inset larger than the panel clamps to 0.
        assertEquals(0f, LayoutMath.miniProBottomFadeFraction(panelHeightPx = 40, bottomInsetPx = 48f))
    }
}
