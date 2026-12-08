package com.tokimusic.desktop

import com.tokimusic.desktop.ui.theme.TextFontKind
import com.tokimusic.desktop.ui.theme.interRunCodePoint
import com.tokimusic.desktop.ui.theme.segmentTextRuns
import com.tokimusic.desktop.ui.theme.textFontKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Android ui/theme/AppTypeface.kt routing (ported in 0141): kana -> JP,
 * hangul -> KR, han -> CN, else DEFAULT; Inter runs are the code points the
 * bundled Inter cmap actually covers (Latin + full-width forms + CJK
 * punctuation), measured from the font file, not guessed.
 */
class TextRoutingTest {
    @Test fun fontKindRouting() {
        assertEquals(TextFontKind.JP, textFontKind("あの歌"))
        assertEquals(TextFontKind.JP, textFontKind("カタカナ"))
        assertEquals(TextFontKind.KR, textFontKind("한국어 노래"))
        assertEquals(TextFontKind.CN, textFontKind("中文歌词"))
        assertEquals(TextFontKind.DEFAULT, textFontKind("Hello World"))
        assertEquals(TextFontKind.DEFAULT, textFontKind(""))
        // Kana wins over han (Japanese text mixes both).
        assertEquals(TextFontKind.JP, textFontKind("漢字かな交じり"))
    }

    @Test fun interRunCodePoints() {
        // The table is measured from the bundled Inter cmap (AppTypeface.kt):
        // Latin letters/digits/punctuation and symbol ranges only — full-width
        // forms and CJK punctuation are NOT Inter runs and stay in the CJK font.
        assertTrue(interRunCodePoint(0x41)) // 'A'
        assertTrue(interRunCodePoint(0x2019)) // '’' typographic punctuation
        assertFalse(interRunCodePoint(0xFF21)) // full-width 'Ａ' is not an Inter run
        assertFalse(interRunCodePoint(0x3001)) // '、' is not an Inter run
        assertFalse(interRunCodePoint(0x4E2D)) // '中' is not
        assertFalse(interRunCodePoint(0x30FC)) // 'ー' is not
    }

    @Test fun segmentationSplitsLatinAndHan() {
        val text = "abc中文def"
        val runs = segmentTextRuns(text)
        assertEquals(3, runs.size)
        assertEquals("abc", text.substring(runs[0].start, runs[0].end))
        assertTrue(runs[0].inter)
        assertEquals("中文", text.substring(runs[1].start, runs[1].end))
        assertFalse(runs[1].inter)
        assertEquals("def", text.substring(runs[2].start, runs[2].end))
        assertTrue(runs[2].inter)
    }

    @Test fun segmentationEdgeCases() {
        assertTrue(segmentTextRuns("").isEmpty())
        val single = segmentTextRuns("Hello")
        assertEquals(1, single.size)
        assertTrue(single[0].inter)
    }
}
