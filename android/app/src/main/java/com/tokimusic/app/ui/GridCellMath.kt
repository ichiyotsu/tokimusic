package com.tokimusic.app.ui

/**
 * 本轮（0132）第 4 / 8 / 10 条共用的网格尺寸口径：所有「按宽度排布」
 * 的网格（歌单封面格、主页推荐新歌行、资料库听歌排行）都走这一套
 * 纯函数——给定可用宽（内容宽，已扣页边距），先按最小格宽算能放
 * 几列，再算每格实际宽度并钳制到最大值；格宽永远落在 [最小, 最大]
 * 区间（可用宽不足一格时至少 1 列、格宽即可用宽，可以低于最小值，
 * 这是窄屏的唯一例外）。宽屏不再把格子撑到滑稽大，窄屏不挤成
 * 看不清的小格。
 *
 * 数值口径（本轮定版，改数先改这里并同步单测）：
 * - 封面格（方形封面 + 标题）：最小 128dp / 最大 200dp。现有
 *   PlaylistCard 定宽 140dp 天然在区间内，不改。
 * - 歌曲行格（封面 + 标题/歌手横行）：最小 280dp / 最大 520dp。
 * - 间距统一 16dp（与既有网格一致）。
 */
object GridCellBounds {
    const val COVER_MIN_DP = 128f
    const val COVER_MAX_DP = 200f
    const val ROW_MIN_DP = 280f
    const val ROW_MAX_DP = 520f
    const val SPACING_DP = 16f
    /** 主页推荐歌单卡默认宽（PlaylistCard 140dp，在封面区间内；Pad 网格按格宽另传，见第 5 条）。 */
    const val PLAYLIST_CARD_DP = 140f
    /** 推荐歌单卡封面之外的高度预算：封面下间隔 8 + 标题两行 48 + 首数行 20（0132 第 13 条实测）。 */
    const val PLAYLIST_CARD_TEXT_DP = 76f
    /** 主页推荐歌单横向网格行数（0124 第 12 项定的 2 行）。 */
    const val HOME_PLAYLIST_ROWS = 2
}

/** 按最小格宽能放下的列数（至少 1 列）。 */
fun gridColumnsFor(contentWidthDp: Float, minCellDp: Float, spacingDp: Float = GridCellBounds.SPACING_DP): Int {
    if (contentWidthDp <= 0f) return 1
    val fit = ((contentWidthDp + spacingDp) / (minCellDp + spacingDp)).toInt()
    return maxOf(1, fit)
}

/**
 * 格实际宽度：列数由最小格宽决定，格宽 = 均分后钳制到最大格宽
 * （钳制生效时整行左对齐、右侧留空，不拉伸）。
 */
fun gridCellWidthDp(
    contentWidthDp: Float,
    minCellDp: Float,
    maxCellDp: Float,
    spacingDp: Float = GridCellBounds.SPACING_DP,
): Float {
    if (contentWidthDp <= 0f) return 0f
    val columns = gridColumnsFor(contentWidthDp, minCellDp, spacingDp)
    val cell = (contentWidthDp - (columns - 1) * spacingDp) / columns
    return minOf(cell, maxCellDp)
}

/** 固定列数时的格宽（听歌排行定 2 列用）：均分后只钳最大值。 */
fun fixedColumnsCellWidthDp(
    contentWidthDp: Float,
    columns: Int,
    maxCellDp: Float,
    spacingDp: Float = GridCellBounds.SPACING_DP,
): Float {
    if (contentWidthDp <= 0f || columns <= 0) return 0f
    val cell = (contentWidthDp - (columns - 1) * spacingDp) / columns
    return minOf(cell, maxCellDp)
}

/**
 * 本轮（0134）第 5 条：主页推荐歌单的列数——按封面**最小**尺寸
 * （128dp）反推可用宽能放几列，能放多少放多少，不设人为上限。
 * （0132 第 8 条旧口径按定宽 140dp 反推，列数系统性偏少；且主页
 * 状态里网易云池曾被 12 张窗口截断，见 AppViewModel 的 playlistsFull。）
 */
fun homeRecommendPlaylistColumns(
    contentWidthDp: Float,
    spacingDp: Float = GridCellBounds.SPACING_DP,
): Int {
    if (contentWidthDp <= 0f) return 0
    return gridColumnsFor(contentWidthDp, GridCellBounds.COVER_MIN_DP, spacingDp)
}

/**
 * 主页推荐歌单按宽度适配「展示数量」——列数（[homeRecommendPlaylistColumns]）
 * × 行数 = 一屏展示数；宽度越大展示越多，超出部分不进列表
 * （手机不走此函数，保持全量横滑）。
 */
fun homeRecommendPlaylistVisibleCount(
    contentWidthDp: Float,
    spacingDp: Float = GridCellBounds.SPACING_DP,
    rows: Int = GridCellBounds.HOME_PLAYLIST_ROWS,
): Int {
    if (contentWidthDp <= 0f || rows <= 0) return 0
    return homeRecommendPlaylistColumns(contentWidthDp, spacingDp) * rows
}

/**
 * 推荐歌单网格总高：行高 = 卡宽（方形封面）+ 卡下文本预算
 * [GridCellBounds.PLAYLIST_CARD_TEXT_DP]，行间再加间距。
 * 卡宽 140 时 = 2×216 + 16 = 448（与 0132 第 13 条定版一致）。
 */
fun homeRecommendGridHeightDp(
    cellWidthDp: Float,
    rows: Int = GridCellBounds.HOME_PLAYLIST_ROWS,
    spacingDp: Float = GridCellBounds.SPACING_DP,
): Float {
    if (cellWidthDp <= 0f || rows <= 0) return 0f
    return rows * (cellWidthDp + GridCellBounds.PLAYLIST_CARD_TEXT_DP) + (rows - 1) * spacingDp
}
