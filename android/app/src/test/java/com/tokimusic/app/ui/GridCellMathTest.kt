package com.tokimusic.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 本轮（0132）第 4 / 8 / 10 条：网格格宽钳制与主页推荐歌单展示数。
 * 数值口径见 [GridCellBounds]。
 */
class GridCellMathTest {

    @Test
    fun coverColumnsFollowMinWidth() {
        // 手机内容宽 352：(352+16)/(128+16) = 2 列（与现状 2 列一致）。
        assertEquals(2, gridColumnsFor(352f, GridCellBounds.COVER_MIN_DP))
        // Pad 竖屏内容宽 752：5 列。
        assertEquals(5, gridColumnsFor(752f, GridCellBounds.COVER_MIN_DP))
        // Pad 横屏内容宽 1232：8 列。
        assertEquals(8, gridColumnsFor(1232f, GridCellBounds.COVER_MIN_DP))
        // 不足一格也至少 1 列。
        assertEquals(1, gridColumnsFor(100f, GridCellBounds.COVER_MIN_DP))
        assertEquals(1, gridColumnsFor(0f, GridCellBounds.COVER_MIN_DP))
    }

    @Test
    fun coverCellWidthIsClampedToMax() {
        // 352 / 2 列 → 168（区间内，不钳）。
        assertEquals(168f, gridCellWidthDp(352f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        // 752 / 5 列 → 137.6（区间内）。
        assertEquals(137.6f, gridCellWidthDp(752f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        // 1232 / 8 列 → 140（区间内；旧实现同宽下是 608 的巨型封面）。
        assertEquals(140f, gridCellWidthDp(1232f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        // 真单列窄栏（260 放不下 2 列）→ 钳到最大 200，不撑满。
        assertEquals(200f, gridCellWidthDp(260f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        // 300 能放 2 列（每列 142 ≥ 下限 128）→ 2 列均分 142，不钳。
        assertEquals(142f, gridCellWidthDp(300f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
    }

    @Test
    fun rowCellWidthForNewSongs() {
        // 手机内容宽 352：1 列整宽（与现状整行一致）。
        assertEquals(352f, gridCellWidthDp(352f, GridCellBounds.ROW_MIN_DP, GridCellBounds.ROW_MAX_DP), 0.01f)
        // Pad 1232：(1232+16)/(280+16) = 4 列 → (1232−48)/4 = 296。
        assertEquals(296f, gridCellWidthDp(1232f, GridCellBounds.ROW_MIN_DP, GridCellBounds.ROW_MAX_DP), 0.01f)
        // 超宽单列钳到 520。
        assertEquals(520f, gridCellWidthDp(2000f, GridCellBounds.ROW_MIN_DP, GridCellBounds.ROW_MAX_DP, spacingDp = 10000f), 0.01f)
    }

    @Test
    fun fixedColumnsCellWidthCapsAtMax() {
        // 资料库 Pad 右栏内容宽 672、2 列 → 328（区间内）。
        assertEquals(328f, fixedColumnsCellWidthDp(672f, 2, GridCellBounds.ROW_MAX_DP), 0.01f)
        // 极宽时钳到 520。
        assertEquals(520f, fixedColumnsCellWidthDp(1400f, 2, GridCellBounds.ROW_MAX_DP), 0.01f)
        // 异常输入回 0。
        assertEquals(0f, fixedColumnsCellWidthDp(0f, 2, GridCellBounds.ROW_MAX_DP), 0.01f)
        assertEquals(0f, fixedColumnsCellWidthDp(600f, 0, GridCellBounds.ROW_MAX_DP), 0.01f)
    }

    @Test
    fun homeRecommendVisibleCountGrowsWithWidth() {
        // 本轮（0134）第 5 条新口径：列数按封面最小 128 反推。
        // 内容宽 752（屏宽 800）→ (768/144)=5 列 × 2 行 = 10。
        assertEquals(10, homeRecommendPlaylistVisibleCount(752f))
        // 内容宽 1232（屏宽 1280）→ (1248/144)=8 列 × 2 行 = 16。
        assertEquals(16, homeRecommendPlaylistVisibleCount(1232f))
        // 内容宽 352 → 2 列 × 2 行 = 4。
        assertEquals(4, homeRecommendPlaylistVisibleCount(352f))
        // 极窄也至少 1 列 × 行数。
        assertEquals(2, homeRecommendPlaylistVisibleCount(100f))
        assertEquals(0, homeRecommendPlaylistVisibleCount(0f))
    }

    @Test
    fun homeRecommendColumnsFollowMinCoverAtTypicalWidths() {
        // 屏宽 800 / 1280 / 1600（内容宽 = 屏宽 − 48 页边距）时期望列数。
        assertEquals(5, homeRecommendPlaylistColumns(800f - 48f))
        assertEquals(8, homeRecommendPlaylistColumns(1280f - 48f))
        assertEquals(10, homeRecommendPlaylistColumns(1600f - 48f))
        // 无硬上限：内容宽 2000 → (2016/144)=14 列。
        assertEquals(14, homeRecommendPlaylistColumns(2000f))
        assertEquals(0, homeRecommendPlaylistColumns(0f))
    }

    @Test
    fun homeRecommendCellWidthAndGridHeight() {
        // 卡宽 = 内容宽按列数均分、钳制 128–200：1232/8 列 → 140；
        // 1552/10 列 → 140.8；752/5 列 → 137.6（均在区间内不钳）。
        assertEquals(140f, gridCellWidthDp(1232f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        assertEquals(140.8f, gridCellWidthDp(1552f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        assertEquals(137.6f, gridCellWidthDp(752f, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP), 0.01f)
        // 网格总高：卡宽 140 → 2×(140+76)+16 = 448（与 0132 第 13 条定版一致）。
        assertEquals(448f, homeRecommendGridHeightDp(140f), 0.01f)
        // 卡宽 200（钳上限）→ 2×276+16 = 568。
        assertEquals(568f, homeRecommendGridHeightDp(200f), 0.01f)
        assertEquals(0f, homeRecommendGridHeightDp(0f), 0.01f)
    }
}
