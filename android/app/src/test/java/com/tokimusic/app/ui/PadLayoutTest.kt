package com.tokimusic.app.ui

import com.tokimusic.app.ui.home.PAD_RECOMMEND_COLUMNS
import com.tokimusic.app.ui.home.recommendCardWidthDp
import com.tokimusic.app.ui.player.padPlayerLeftWidthDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮（0130）Pad 布局的纯函数口径：断点、推荐卡定宽、播放器左列宽。
 * 布局本体要真机/模拟器看，这里只锁数值规则。
 */
class PadLayoutTest {

    @Test
    fun padBreakpointIs600() {
        assertFalse(isPadLayout(0f))
        assertFalse(isPadLayout(399f))
        assertFalse(isPadLayout(599.9f))
        assertTrue(isPadLayout(600f))
        assertTrue(isPadLayout(800f))
        assertTrue(isPadLayout(1280f))
        assertEquals(600, PadWindowBreakpointDp)
    }

    @Test
    fun recommendCardWidthFourAcross() {
        // Pad 1280：内容宽 1280 − 48 页边距 = 1232，减 3×16 间距后四等分。
        assertEquals(296f, recommendCardWidthDp(1232f, PAD_RECOMMEND_COLUMNS), 0.01f)
        // Pad 800 竖屏：内容宽 752 → 176。
        assertEquals(176f, recommendCardWidthDp(752f, PAD_RECOMMEND_COLUMNS), 0.01f)
        // 对照：手机 400 屏 2 列权重格的等效宽 168（手机不走定宽，仅锁口径）。
        assertEquals(168f, recommendCardWidthDp(352f, 2), 0.01f)
        // 列数异常时回退整宽，不除零。
        assertEquals(500f, recommendCardWidthDp(500f, 0), 0.01f)
        assertEquals(4, PAD_RECOMMEND_COLUMNS)
    }

    @Test
    fun playerLeftWidthIsFourSixthsWithFloor() {
        // ≥940dp：纯 4:6。
        assertEquals(512f, padPlayerLeftWidthDp(1280f), 0.01f)
        assertEquals(400f, padPlayerLeftWidthDp(1000f), 0.01f)
        assertEquals(376f, padPlayerLeftWidthDp(940f), 0.01f)
        // <940dp：控制行 376dp 下限（800 → 376 而非 320）。
        assertEquals(376f, padPlayerLeftWidthDp(800f), 0.01f)
        assertEquals(376f, padPlayerLeftWidthDp(600f), 0.01f)
        // 大屏仍按 0.4 比例走。
        assertEquals(800f, padPlayerLeftWidthDp(2000f), 0.01f)
    }
}
