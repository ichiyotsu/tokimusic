package com.tokimusic.desktop

import androidx.compose.ui.graphics.Color
import com.tokimusic.desktop.data.lyric.LyricLine
import com.tokimusic.desktop.data.lyric.LyricWord
import com.tokimusic.desktop.ui.components.miniPlayerLyricText
import com.tokimusic.desktop.ui.theme.compositeOver
import com.tokimusic.desktop.ui.theme.glassChipColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Glass colour math (Android ui/theme/Glass.kt recipes, composited on the
 * desktop because there is no backdrop sampling) and the MiniPlayer's
 * lyric-line rule (Android PlayerScreen.miniPlayerLyricText).
 */
class GlassAndMiniPlayerTest {
    @Test fun compositeOverMath() {
        // Opaque front wins; transparent front shows the back; halves blend.
        assertEquals(Color.Red, compositeOver(Color.Red, Color.Blue))
        assertEquals(Color.Blue, compositeOver(Color.Transparent, Color.Blue))
        // Compose Color packs sRGB channels at 8 bits, so a 0.5 alpha is
        // stored as 128/255; tolerance 0.01 covers that quantisation.
        val half = compositeOver(Color(1f, 0f, 0f, 0.5f), Color(0f, 0f, 1f, 1f))
        assertEquals(0.5f, half.red, 0.01f)
        assertEquals(0.5f, half.blue, 0.01f)
        assertEquals(1f, half.alpha, 0.001f)
    }

    @Test fun strongChipIsLighterThanRegularInDark() {
        // Dark theme over the black page colour: strong glass carries a 30%
        // white tint + a 45% surfaceContainer veil vs the regular 20% / 24%,
        // so the strong chip must end up lighter.
        val sc = Color(0xFF1C1C1E)
        val regular = glassChipColor(strong = false, dark = true, backdrop = Color.Black, surfaceContainer = sc)
        val strong = glassChipColor(strong = true, dark = true, backdrop = Color.Black, surfaceContainer = sc)
        assertTrue(strong.red > regular.red, "strong $strong should be lighter than regular $regular")
        assertEquals(1f, regular.alpha, 0.001f)
        assertEquals(1f, strong.alpha, 0.001f)
    }

    @Test fun lightChipStaysLight() {
        val chip = glassChipColor(
            strong = true,
            dark = false,
            backdrop = Color.White,
            surfaceContainer = Color(0xFFF5F2F7),
        )
        assertTrue(chip.red > 0.85f, "light chip over white stays light, got $chip")
    }

    private fun line(start: Long, text: String) =
        LyricLine(start, 4000, listOf(LyricWord(start, 1000, text)))

    @Test fun miniPlayerLyricPicksActiveLine() {
        val lines = listOf(line(0, "第一行"), line(5000, "第二行"), line(9000, "第三行"))
        assertEquals("第一行", miniPlayerLyricText(lines, 0, "歌名"))
        assertEquals("第二行", miniPlayerLyricText(lines, 6000, "歌名"))
        assertEquals("第三行", miniPlayerLyricText(lines, 60_000, "歌名"))
    }

    @Test fun miniPlayerLyricFallsBackToTitle() {
        assertEquals("歌名", miniPlayerLyricText(emptyList(), 1000, "歌名"))
    }
}
