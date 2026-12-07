package com.tokimusic.desktop

import com.tokimusic.desktop.data.lyric.YrcParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YrcParserTest {
    @Test fun parsesYrcWords() {
        val lines = YrcParser.parse("[0,3000](0,600,0)这(600,600,0)是", null)
        assertEquals(1, lines.size)
        assertEquals(2, lines[0].words.size)
        assertEquals("这是", lines[0].text)
        assertEquals(600L, lines[0].words[1].startMs)
    }

    @Test fun fallsBackToLrc() {
        val lines = YrcParser.parse(null, "[00:01.00]第一行\n[00:05.50]第二行")
        assertEquals(2, lines.size)
        assertEquals(1000L, lines[0].startMs)
        assertEquals(4500L, lines[0].durationMs) // until the next line
        assertEquals(5500L, lines[1].startMs)
    }

    @Test fun attachesTranslationWithinTolerance() {
        val lines = YrcParser.parse(null, "[00:01.00]原文", "[00:01.20]译文")
        assertEquals("译文", lines[0].translation)
    }

    @Test fun emptyInputs() {
        assertTrue(YrcParser.parse(null, null).isEmpty())
        assertTrue(YrcParser.parse("", "").isEmpty())
    }
}
