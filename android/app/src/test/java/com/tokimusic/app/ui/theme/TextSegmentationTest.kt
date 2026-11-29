package com.tokimusic.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮（0132）第 11 条：数字/标点分段。Inter 覆盖表以包内
 * inter.ttf 的真实 cmap 为准（fontTools 实测）：
 * - ASCII 数字与标点全覆盖 → 走 Inter；
 * - 全角形式（FF01–FF5E，含全角数字）、CJK 标点（3001–300F）、
 *   ・（30FB）、ー（30FC）、♪（266A）全不在 cmap → 留语言段。
 */
class TextSegmentationTest {

    private fun runsOf(text: String): List<Pair<String, Boolean>> =
        segmentTextRuns(text).map { text.substring(it.start, it.end) to it.inter }

    @Test
    fun asciiDigitsAndPunctuationAreInter() {
        for (c in '0'..'9') assertTrue("digit $c", interPreferredCodePoint(c.code))
        val punct = "!\"#\$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
        for (c in punct) assertTrue("punct $c", interPreferredCodePoint(c.code))
    }

    @Test
    fun lettersAndCjkStayLanguage() {
        for (c in 'a'..'z') assertFalse(interPreferredCodePoint(c.code))
        for (c in 'A'..'Z') assertFalse(interPreferredCodePoint(c.code))
        assertFalse(interPreferredCodePoint('歌'.code))
        assertFalse(interPreferredCodePoint('あ'.code))
        assertFalse(interPreferredCodePoint('한'.code))
        assertFalse(interPreferredCodePoint(' '.code))
    }

    @Test
    fun glyphsInterLacksStayLanguage() {
        // 全角数字/标点、CJK 标点、中点、长音符、音符：Inter 无字形。
        assertFalse(interPreferredCodePoint(0xFF15)) // ５
        assertFalse(interPreferredCodePoint(0xFF0C)) // ，
        assertFalse(interPreferredCodePoint(0x3002)) // 。
        assertFalse(interPreferredCodePoint(0x3001)) // 、
        assertFalse(interPreferredCodePoint(0x300C)) // 「
        assertFalse(interPreferredCodePoint(0x30FB)) // ・
        assertFalse(interPreferredCodePoint(0x30FC)) // ー
        assertFalse(interPreferredCodePoint(0x266A)) // ♪
    }

    @Test
    fun commonSymbolsInterHasAreInter() {
        assertTrue(interPreferredCodePoint(0x2014)) // —
        assertTrue(interPreferredCodePoint(0x2026)) // …
        assertTrue(interPreferredCodePoint(0x00B7)) // ·
        assertTrue(interPreferredCodePoint(0x00A5)) // ¥
        assertTrue(interPreferredCodePoint(0x20AC)) // €
        assertTrue(interPreferredCodePoint(0x2192)) // →
        assertTrue(interPreferredCodePoint(0x2605)) // ★
        assertTrue(interPreferredCodePoint(0x2665)) // ♥
        assertTrue(interPreferredCodePoint(0x00D7)) // ×
    }

    @Test
    fun japaneseTitleDigitsSplitOut() {
        // 第 11 条原始场景：日语标题里的数字走 Inter，其余走 JP。
        assertEquals(
            listOf("第" to false, "3" to true, "話" to false),
            runsOf("第3話"),
        )
        assertEquals(
            listOf("アイドル" to false, "2" to true),
            runsOf("アイドル2"),
        )
    }

    @Test
    fun chineseTitleDigitsAndAsciiPunctSplitOut() {
        // 0132 口径覆盖 0131：中文文本的数字/ASCII 标点也走 Inter，
        // 汉字与 CJK 标点留苹方。
        assertEquals(
            listOf("播放" to false, "12" to true, "次" to false),
            runsOf("播放12次"),
        )
        assertEquals(
            listOf("你好" to false, "," to true, "世界。" to false),
            runsOf("你好,世界。"),
        )
    }

    @Test
    fun latinTextIsSingleLanguageRunWithInterPunctInside() {
        // 拉丁文本：字母是语言段（底字体本就是 Inter 时整段直出），
        // 数字标点是 Inter 段——分段结果仍须正确切分。
        assertEquals(
            listOf("Track " to false, "07!" to true),
            runsOf("Track 07!"),
        )
    }

    @Test
    fun emptyAndPureTexts() {
        assertTrue(segmentTextRuns("").isEmpty())
        assertEquals(listOf("abc" to false), runsOf("abc"))
        assertEquals(listOf("123" to true), runsOf("123"))
    }
}
