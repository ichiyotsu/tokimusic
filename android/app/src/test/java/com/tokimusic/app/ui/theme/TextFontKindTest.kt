package com.tokimusic.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮（0128）第 20 条：字体按文本语言判定——假名 → JP、谚文 → KR、
 * 其余 DEFAULT。韩语判定与日语同口径（整段选族，不靠逐字回退）。
 *
 * 本轮（0131）扩 CN：含汉字（无假名无谚文）→ CN，走 CjkBoldFamily
 * 苹方真粗体；旧断言「纯汉字 → DEFAULT」随之作废（那正是中文歌名
 * 在真机上不粗、歌手行字体不对的根因路径）。
 */
class TextFontKindTest {
    @Test fun kanaIsJapanese() {
        assertEquals(TextFontKind.JP, textFontKind("さくら"))
        assertEquals(TextFontKind.JP, textFontKind("カタカナ"))
        assertEquals(TextFontKind.JP, textFontKind("歌のこころ")) // 汉字 + 假名 → JP
        assertTrue(containsKana("ｱｲｳ")) // 半角片假名
    }

    @Test fun hangulIsKorean() {
        assertEquals(TextFontKind.KR, textFontKind("사랑해"))
        assertEquals(TextFontKind.KR, textFontKind("BTS 정국")) // 拉丁 + 谚文 → KR
        assertTrue(containsHangul("한"))
        assertTrue(containsHangul("ㄱ")) // 兼容字母 U+3131
    }

    @Test fun hanziIsChinese() {
        assertEquals(TextFontKind.CN, textFontKind("周杰伦"))
        assertEquals(TextFontKind.CN, textFontKind("慌啥子嘛"))
        assertEquals(TextFontKind.CN, textFontKind("Jay Chou 周杰伦")) // 拉丁 + 汉字 → CN
        assertTrue(containsHan("这么爱你为什么"))
        assertTrue(containsHan("𠀀")) // 扩展 B U+20000（补充平面代理对）
        assertFalse(containsHan("さくら")) // 假名不是汉字
        assertFalse(containsHan("한")) // 谚文不是汉字
        assertFalse(containsHan("1000 winters"))
    }

    @Test fun latinAndEmptyAreDefault() {
        assertEquals(TextFontKind.DEFAULT, textFontKind("Hello World"))
        assertEquals(TextFontKind.DEFAULT, textFontKind("1000 winters"))
        assertEquals(TextFontKind.DEFAULT, textFontKind(""))
        assertFalse(containsHangul("音楽")) // 纯汉字不误判韩语
    }

    @Test fun kanaWinsOverHangul() {
        // 同含假名与谚文（极罕见）沿 0.1.21 既有口径假名优先。
        assertEquals(TextFontKind.JP, textFontKind("あ한"))
    }

    @Test fun kanaAndHangulWinOverHan() {
        // 判定顺序：假名 > 谚文 > 汉字。日语文本必含汉字、韩语文本
        // 常夹汉字，都不能被 CN 分支抢走。
        assertEquals(TextFontKind.JP, textFontKind("宇多田ヒカル")) // 汉字 + 片假名
        assertEquals(TextFontKind.KR, textFontKind("한漢")) // 谚文 + 汉字
        assertEquals(TextFontKind.CN, textFontKind("音楽")) // 纯汉字（日语名同理）→ CN，既有口径
    }
}
