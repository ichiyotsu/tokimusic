package com.tokimusic.app.ui

import com.tokimusic.app.ui.home.PAD_RECOMMEND_COLUMNS
import com.tokimusic.app.ui.home.recommendCardWidthDp
import com.tokimusic.app.ui.player.padPlayerCoverWidthDp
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
    fun playerLeftWidthIsFiveFiveWithFloor() {
        // 本轮（0132）第 5 条：4:6 → 5:5。≥752dp：纯 5:5。
        assertEquals(640f, padPlayerLeftWidthDp(1280f), 0.01f)
        assertEquals(500f, padPlayerLeftWidthDp(1000f), 0.01f)
        assertEquals(400f, padPlayerLeftWidthDp(800f), 0.01f)
        assertEquals(376f, padPlayerLeftWidthDp(752f), 0.01f)
        // 600–752dp：376dp 控制行下限生效（左列占比最高 62.7%）。
        assertEquals(376f, padPlayerLeftWidthDp(700f), 0.01f)
        assertEquals(376f, padPlayerLeftWidthDp(600f), 0.01f)
        // 大屏仍按 0.5 比例走。
        assertEquals(1000f, padPlayerLeftWidthDp(2000f), 0.01f)
    }

    @Test
    fun playerCoverWidthIsSevenEighthsOfInnerWidth() {
        // 本轮（0136）第 5 条改口径：系数 87.5% → 80%，下限 328dp
        // （控制行硬下限，封面与控制簇同宽对齐），上限内宽。
        // 1280 窗口：左列 640 − 边距 48 = 592 → 592 × 0.8 = 473.6。
        assertEquals(473.6f, padPlayerCoverWidthDp(592f), 0.01f)
        // 800 窗口：左列 400 − 48 = 352 → 0.8 倍 281.6 < 328 下限 → 328。
        assertEquals(328f, padPlayerCoverWidthDp(352f), 0.01f)
        // 内宽恰 410（0.8 倍 = 328）是下限与系数的交点。
        assertEquals(328f, padPlayerCoverWidthDp(410f), 0.01f)
        assertEquals(0f, padPlayerCoverWidthDp(0f), 0.01f)
        assertEquals(0f, padPlayerCoverWidthDp(-10f), 0.01f)
    }
@Test
    fun artistPillListTopPaddingAlignsPillWithFollowButton() {
        // 本轮（0132）第 14 条 (2)：列表顶 = topPadding − 60（pill 心
        // 与关注钮心同高）；状态栏 24 + 顶栏 64 = 88 → 28。
        assertEquals(28f, com.tokimusic.app.ui.components.artistPillListTopPaddingDp(88f), 0.001f)
        assertEquals(40f, com.tokimusic.app.ui.components.artistPillListTopPaddingDp(100f), 0.001f)
        // 顶栏高不足 60 时钳到 0，不出负内边距。
        assertEquals(0f, com.tokimusic.app.ui.components.artistPillListTopPaddingDp(50f), 0.001f)
        assertEquals(0f, com.tokimusic.app.ui.components.artistPillListTopPaddingDp(0f), 0.001f)
    }

    @Test
    fun floatingHeaderShowsOnlyAfterHeaderItemScrollsOut() {
        // 本轮（0136）第 7 条：悬浮替身判据——Pad 首项下标 0、手机
        // 首项下标 2（封面 0 + 标题块 1 之后）；首个可见项恰等于
        // 首项时流内项还在、不显示；越过才显示。
        assertEquals(0, com.tokimusic.app.ui.components.detailFloatingHeaderIndex(true))
        assertEquals(2, com.tokimusic.app.ui.components.detailFloatingHeaderIndex(false))
        org.junit.Assert.assertFalse(com.tokimusic.app.ui.components.floatingHeaderVisible(0, 0))
        org.junit.Assert.assertTrue(com.tokimusic.app.ui.components.floatingHeaderVisible(1, 0))
        org.junit.Assert.assertFalse(com.tokimusic.app.ui.components.floatingHeaderVisible(2, 2))
        org.junit.Assert.assertTrue(com.tokimusic.app.ui.components.floatingHeaderVisible(3, 2))
    }
}
