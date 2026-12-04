package com.tokimusic.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮（0133）第 3 条：悬浮标题的 Fredoka 页名判定——只有一级页
 * 且标题恰为默认页名（Home / Library）时才是页名；分区标题、
 * 二级页（哪怕标题恰好同名）都不算。
 */
class PageNameTitleTest {
    private val home = "Home"
    private val library = "Library"

    @Test
    fun homePageNameMatches() {
        assertTrue(isPageNameTitle(Dest.Home, false, "Home", home, library))
    }

    @Test
    fun libraryPageNameMatches() {
        assertTrue(isPageNameTitle(Dest.Library, false, "Library", home, library))
    }

    @Test
    fun sectionTitlesAreNotPageNames() {
        assertFalse(isPageNameTitle(Dest.Home, false, "推荐歌单", home, library))
        assertFalse(isPageNameTitle(Dest.Library, false, "最近添加", home, library))
    }

    @Test
    fun secondLevelIsNeverPageName() {
        // 歌单恰好叫 "Home" 时也不能把详情页标题染成页名字体。
        assertFalse(isPageNameTitle(Dest.Home, true, "Home", home, library))
        assertFalse(isPageNameTitle(Dest.Library, true, "Library", home, library))
    }

    @Test
    fun crossDestAndSearchNeverMatch() {
        assertFalse(isPageNameTitle(Dest.Home, false, "Library", home, library))
        assertFalse(isPageNameTitle(Dest.Library, false, "Home", home, library))
        assertFalse(isPageNameTitle(Dest.Search, false, "Home", home, library))
    }
}
