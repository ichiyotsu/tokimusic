package com.tokimusic.desktop

import androidx.compose.ui.graphics.Color
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.CoverColorsFallback
import com.tokimusic.desktop.ui.theme.coverColorsFromPixels
import com.tokimusic.desktop.ui.theme.detailGradientColorAt
import com.tokimusic.desktop.ui.theme.miniPlayerGlassVeil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Values from Android ui/theme/CoverColors.kt (ported verbatim in 0141):
 * warm fallback when the cover's channel spread is tiny or it is nearly
 * black; otherwise the max channel scales toward 0.45 (scale clamped
 * 0.5..3.0) and bottom = top x 0.45.
 */
class CoverColorsTest {
    @Test fun greyCoverFallsBackToWarm() {
        // 48x48 mid-grey pixels: spread 0 -> warm fallback pair.
        val colors = coverColorsFromPixels(IntArray(48 * 48) { 0xFF808080.toInt() })
        assertEquals(CoverColorsFallback, colors)
    }

    @Test fun nearBlackCoverFallsBackToWarm() {
        val colors = coverColorsFromPixels(IntArray(48 * 48) { 0xFF050505.toInt() })
        assertEquals(CoverColorsFallback, colors)
    }

    @Test fun saturatedCoverScalesByClampedFactor() {
        // Pure red: max = 1.0 -> scale = 0.45 coerced up to 0.5; channels are
        // packed with toInt() truncation: top red = 0.5*255 -> 127,
        // bottom red = 0.5*0.45*255 -> 57.
        val colors = coverColorsFromPixels(IntArray(48 * 48) { 0xFFFF0000.toInt() })
        assertEquals(127f / 255f, colors.top.red, 0.001f)
        assertEquals(0f, colors.top.green, 0.001f)
        assertEquals(57f / 255f, colors.bottom.red, 0.001f)
    }

    @Test fun transparentPixelsAreIgnored() {
        // All transparent (alpha < 0x10) -> no opaque pixels -> warm fallback.
        val colors = coverColorsFromPixels(IntArray(48 * 48) { 0x00FF0000 })
        assertEquals(CoverColorsFallback, colors)
    }

    @Test fun lightCoverUsesDarkText() {
        val light = CoverColors(Color(0.9f, 0.9f, 0.9f), Color(0.4f, 0.4f, 0.4f))
        assertTrue(light.isLight())
        assertEquals(Color(0xFF1C1C1E), light.onCoverText())
        val dark = CoverColors(Color(0.1f, 0.1f, 0.12f), Color(0.05f, 0.05f, 0.05f))
        assertFalse(dark.isLight())
        assertEquals(Color.White, dark.onCoverText())
    }

    @Test fun miniPlayerVeilEndpoints() {
        val nearBlack = Color(0.01f, 0.01f, 0.01f)
        // Dark mode, near-black cover: f = 0 -> white base at alpha 0.25.
        val darkVeil = miniPlayerGlassVeil(nearBlack, nearBlack, lightMode = false)
        assertEquals(0.25f, darkVeil.alpha, 0.001f)
        assertEquals(1f, darkVeil.red, 0.001f)
        // Light mode forces mean luminance >= 0.85 -> f = 1 -> the veil base
        // is #2C2C2E at alpha 0.35 (Android recipe: a bright cover darkens
        // the MiniPlayer veil so the fixed #D9D9D9 subtitle stays readable).
        val lightVeil = miniPlayerGlassVeil(nearBlack, nearBlack, lightMode = true)
        assertEquals(0.35f, lightVeil.alpha, 0.001f)
        assertEquals(Color(0xFF2C2C2E).red, lightVeil.red, 0.001f)
        assertEquals(Color(0xFF2C2C2E).blue, lightVeil.blue, 0.001f)
    }

    @Test fun detailGradientStops() {
        assertEquals(Color.Red, detailGradientColorAt(Color.Red, Color.Green, Color.Black, 0f))
        assertEquals(Color.Green, detailGradientColorAt(Color.Red, Color.Green, Color.Black, 0.5f))
        assertEquals(Color.Black, detailGradientColorAt(Color.Red, Color.Green, Color.Black, 1f))
    }
}
