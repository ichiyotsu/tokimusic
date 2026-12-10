package com.tokimusic.desktop.ui.layout

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Layout math for the Windows app (0141 port).
 *
 * Two layers:
 * 1. Desktop window tiers — a mapping the Android app does not need: Android's
 *    Pad breakpoint is 600dp of dedicated screen; a desktop window shares the
 *    screen (default 1100x760, minimum 640x480 — enforced since 0143 via the
 *    AWT minimum size, see Main.kt), so the Pad tier starts at 1000dp window
 *    width and Compact below it follows the Android phone forms.
 * 2. Every grid / pane / player formula below is the Android pure function
 *    copied verbatim (source file cited per function) — the numbers are
 *    Android's, not desktop inventions.
 */
enum class WindowLayoutClass { Compact, Pad, Wide }

object LayoutMath {
    const val PAD_BREAKPOINT_DP = 1000f
    const val WIDE_BREAKPOINT_DP = 1400f

    /**
     * Window minimum size (0143, user item 1): the floor below which the
     * window cannot be resized. 640x480 is the size this codebase always
     * documented as the minimum (it was never enforced before 0143); the
     * Compact forms stay intact there — the bottom chrome's MiniPlayer +
     * nav capsule (~300dp of controls), the player control cluster
     * (~300dp) and the 128dp-minimum cover grid (4 columns at 640) all fit
     * with room to spare, and 480 of height keeps the 64dp header band,
     * content and the bottom chrome simultaneously usable. Main.kt applies
     * it as the AWT window's minimumSize (which the framework's
     * undecorated resizer also honours).
     */
    const val MIN_WINDOW_WIDTH_DP = 640f
    const val MIN_WINDOW_HEIGHT_DP = 480f

    /** Clamps a window size (dp) to the minimum above; larger sizes pass through. */
    fun clampWindowSizeDp(widthDp: Float, heightDp: Float): Pair<Float, Float> =
        max(widthDp, MIN_WINDOW_WIDTH_DP) to max(heightDp, MIN_WINDOW_HEIGHT_DP)

    fun classify(widthDp: Float): WindowLayoutClass = when {
        widthDp >= WIDE_BREAKPOINT_DP -> WindowLayoutClass.Wide
        widthDp >= PAD_BREAKPOINT_DP -> WindowLayoutClass.Pad
        else -> WindowLayoutClass.Compact
    }

    /** Desktop mapping of Android isPadLayout (see the tier note above). */
    fun isPadLayout(widthDp: Float): Boolean = widthDp >= PAD_BREAKPOINT_DP

    // --- Android ui/GridCellMath.kt (verbatim formulas) ---

    const val COVER_MIN_DP = 128f
    const val COVER_MAX_DP = 200f
    const val ROW_MIN_DP = 280f
    const val ROW_MAX_DP = 520f
    const val GRID_SPACING_DP = 16f
    const val PLAYLIST_CARD_DP = 140f
    const val PLAYLIST_CARD_TEXT_DP = 76f
    const val HOME_PLAYLIST_ROWS = 2

    /** Android gridColumnsFor: columns that fit at the minimum cell width (>= 1). */
    fun gridColumnsFor(contentWidthDp: Float, minCellDp: Float, spacingDp: Float = GRID_SPACING_DP): Int {
        if (contentWidthDp <= 0f) return 1
        val fit = ((contentWidthDp + spacingDp) / (minCellDp + spacingDp)).toInt()
        return max(1, fit)
    }

    /** Android gridCellWidthDp: even split clamped to the MAX only (leftover
     *  space stays empty at the right; cells are never stretched). */
    fun gridCellWidthDp(contentWidthDp: Float, minCellDp: Float, maxCellDp: Float, spacingDp: Float = GRID_SPACING_DP): Float {
        if (contentWidthDp <= 0f) return 0f
        val columns = gridColumnsFor(contentWidthDp, minCellDp, spacingDp)
        val cell = (contentWidthDp - (columns - 1) * spacingDp) / columns
        return min(cell, maxCellDp)
    }

    /** Android fixedColumnsCellWidthDp: fixed column count, max clamp only. */
    fun fixedColumnsCellWidthDp(contentWidthDp: Float, columns: Int, maxCellDp: Float, spacingDp: Float = GRID_SPACING_DP): Float {
        if (contentWidthDp <= 0f || columns <= 0) return 0f
        val cell = (contentWidthDp - (columns - 1) * spacingDp) / columns
        return min(cell, maxCellDp)
    }

    /** Android homeRecommendPlaylistColumns (0134 item 5): by COVER_MIN 128. */
    fun homeRecommendPlaylistColumns(contentWidthDp: Float, spacingDp: Float = GRID_SPACING_DP): Int {
        if (contentWidthDp <= 0f) return 0
        return gridColumnsFor(contentWidthDp, COVER_MIN_DP, spacingDp)
    }

    /** Android homeRecommendPlaylistVisibleCount: columns x rows. */
    fun homeRecommendPlaylistVisibleCount(contentWidthDp: Float, spacingDp: Float = GRID_SPACING_DP, rows: Int = HOME_PLAYLIST_ROWS): Int {
        if (contentWidthDp <= 0f || rows <= 0) return 0
        return homeRecommendPlaylistColumns(contentWidthDp, spacingDp) * rows
    }

    /** Android homeRecommendGridHeightDp: rows x (cell + 76) + (rows-1) x spacing. */
    fun homeRecommendGridHeightDp(cellWidthDp: Float, rows: Int = HOME_PLAYLIST_ROWS, spacingDp: Float = GRID_SPACING_DP): Float {
        if (cellWidthDp <= 0f || rows <= 0) return 0f
        return rows * (cellWidthDp + PLAYLIST_CARD_TEXT_DP) + (rows - 1) * spacingDp
    }

    /** Android recommendCardWidthDp (HomeScreen.kt, 0130 item 2): the recommend
     *  BLOCK card width — content width split by a fixed column count (Pad: 4). */
    fun recommendCardWidthDp(contentWidthDp: Float, columns: Int, spacingDp: Float = GRID_SPACING_DP): Float {
        if (columns <= 0) return contentWidthDp
        return (contentWidthDp - (columns - 1) * spacingDp) / columns
    }

    /** Android PAD_RECOMMEND_COLUMNS. */
    const val PAD_RECOMMEND_COLUMNS = 4

    // --- Android ui/player/PlayerScreen.kt (verbatim formulas) ---

    /** Android padPlayerLeftWidthDp (0132 item 5): half the window, floored at
     *  376 (328 control row + 48 margins), capped so lyrics keep >= 200. */
    fun padPlayerLeftWidthDp(windowWidthDp: Float): Float =
        (windowWidthDp * 0.5f).coerceAtLeast(376f).coerceAtMost((windowWidthDp - 200f).coerceAtLeast(0f))

    /** Android padPlayerCoverWidthDp (0136 item 5): 80% of the inner width,
     *  floored at the 328 control-row width, capped at the inner width. */
    fun padPlayerCoverWidthDp(leftColumnInnerWidthDp: Float): Float =
        (leftColumnInnerWidthDp * 0.80f).coerceAtLeast(328f)
            .coerceAtMost(leftColumnInnerWidthDp.coerceAtLeast(0f))

    // --- Android ui/components/DetailScaffold.kt ---

    /** Android artistPillListTopPaddingDp: the artist list starts 60dp above
     *  the header's bottom edge (pill row shares the follow button's line). */
    fun artistPillListTopPaddingDp(topPaddingDp: Float): Float = maxOf(0f, topPaddingDp - 60f)

    /** Android DetailScaffold: the info-pane cover takes half the pane height. */
    fun detailCoverHeight(paneHeight: Float): Float = paneHeight * 0.5f

    /** Android DetailScaffold.detailFloatingHeaderIndex: Pad lists hold only
     *  listContent (first item = 0); phone lists prepend the cover item (0)
     *  and the title-block item (1), so the first content item is 2. */
    fun detailFloatingHeaderIndex(pad: Boolean): Int = if (pad) 0 else 2

    /** Android DetailScaffold.floatingHeaderVisible: the floating stand-in
     *  shows only once the in-flow first item has scrolled out of composition. */
    fun floatingHeaderVisible(firstVisibleItemIndex: Int, headerItemIndex: Int): Boolean =
        firstVisibleItemIndex > headerItemIndex

    // --- Android ui/player/PlayerScreen.kt ---

    /** Android miniProBottomFadeFraction: the MiniPlayer Pro lyrics area ends
     *  [bottomInsetPx] above the panel's bottom edge, so the fade's end colour
     *  is the gradient colour at that real fraction (1f before measuring). */
    fun miniProBottomFadeFraction(panelHeightPx: Int, bottomInsetPx: Float): Float =
        if (panelHeightPx <= 0) 1f else (1f - bottomInsetPx / panelHeightPx).coerceIn(0f, 1f)

    // --- Legacy helpers kept for not-yet-ported screens (0138 API) ---

    fun coverColumns(contentWidth: Float, spacing: Float = GRID_SPACING_DP): Int =
        gridColumnsFor(contentWidth, COVER_MIN_DP, spacing)

    fun coverCellWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float {
        val cols = max(1, columns)
        return min((contentWidth - (cols - 1) * spacing) / cols, COVER_MAX_DP)
    }

    fun rowColumns(contentWidth: Float, spacing: Float = GRID_SPACING_DP): Int =
        gridColumnsFor(contentWidth, ROW_MIN_DP, spacing)

    fun rowCellWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float =
        gridCellWidthDp(contentWidth, ROW_MIN_DP, ROW_MAX_DP, spacing)

    fun fixedColumnsCellWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float =
        fixedColumnsCellWidthDp(contentWidth, columns, ROW_MAX_DP, spacing)

    fun recommendColumns(contentWidth: Float, spacing: Float = GRID_SPACING_DP): Int =
        homeRecommendPlaylistColumns(contentWidth, spacing)

    fun recommendVisibleCount(contentWidth: Float): Int = homeRecommendPlaylistVisibleCount(contentWidth)

    fun recommendCardWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float =
        recommendCardWidthDp(contentWidth, columns, spacing)

    fun playerLeftWidth(windowWidth: Float): Float = padPlayerLeftWidthDp(windowWidth)

    fun playerCoverWidth(innerWidth: Float): Float = padPlayerCoverWidthDp(innerWidth)

    /** Distributes totalWidth across ratio panes after removing the gaps. */
    fun paneWidths(totalWidth: Float, spacing: Float, vararg weights: Float): List<Float> {
        val avail = max(0f, totalWidth - spacing * (weights.size - 1))
        val sum = weights.sum()
        return weights.map { if (sum <= 0f) 0f else avail * it / sum }
    }
}

