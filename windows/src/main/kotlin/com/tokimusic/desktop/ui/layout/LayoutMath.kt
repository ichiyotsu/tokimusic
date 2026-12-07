package com.tokimusic.desktop.ui.layout

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Responsive layout tiers for the Windows app, mapped from the Android Pad system
 * (0130: PadWindowBreakpointDp = 600 / isPadLayout; 0132/0136 refinements).
 *
 * Android's 600dp is a *device* breakpoint: the whole tablet screen belongs to the app.
 * A desktop window shares the screen, this app's default window is 1100dp wide and the
 * minimum is 640dp, so the Pad tier starts at 1000dp: the default window opens in Pad
 * form, and anything narrower collapses toward Compact. Wide (>= 1400dp) is where every
 * clamp below reaches its maximum and all info columns show in full.
 */
enum class WindowLayoutClass { Compact, Pad, Wide }

object LayoutMath {
    const val PAD_BREAKPOINT_DP = 1000f
    const val WIDE_BREAKPOINT_DP = 1400f

    fun classify(widthDp: Float): WindowLayoutClass = when {
        widthDp >= WIDE_BREAKPOINT_DP -> WindowLayoutClass.Wide
        widthDp >= PAD_BREAKPOINT_DP -> WindowLayoutClass.Pad
        else -> WindowLayoutClass.Compact
    }

    /** Mirrors Android isPadLayout: multi-pane layouts are shown. */
    fun isPadLayout(widthDp: Float): Boolean = widthDp >= PAD_BREAKPOINT_DP

    // --- GridCellMath (Android 0132 item 4): cover cells 128..200, song-row cells 280..520, spacing 16 ---

    const val COVER_MIN_DP = 128f
    const val COVER_MAX_DP = 200f
    const val ROW_MIN_DP = 280f
    const val ROW_MAX_DP = 520f
    const val GRID_SPACING_DP = 16f

    fun coverColumns(contentWidth: Float, spacing: Float = GRID_SPACING_DP): Int =
        max(1, floor((contentWidth + spacing) / (COVER_MIN_DP + spacing)).toInt())

    /** Even split across columns, clamped to the cover max (leftover space stays empty). */
    fun coverCellWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float {
        val cols = max(1, columns)
        return min((contentWidth - (cols - 1) * spacing) / cols, COVER_MAX_DP)
    }

    fun rowColumns(contentWidth: Float, spacing: Float = GRID_SPACING_DP): Int =
        max(1, floor((contentWidth + spacing) / (ROW_MIN_DP + spacing)).toInt())

    fun rowCellWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float {
        val cols = max(1, columns)
        return ((contentWidth - (cols - 1) * spacing) / cols).coerceIn(ROW_MIN_DP, ROW_MAX_DP)
    }

    /** Fixed column count (e.g. Library ranking 2 columns): only the max clamp applies (0132 item 10). */
    fun fixedColumnsCellWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float {
        val cols = max(1, columns)
        return min((contentWidth - (cols - 1) * spacing) / cols, ROW_MAX_DP)
    }

    // --- Home recommend playlists (0130 item 2 + 0132 item 8 + 0134/0136 full-pool columns) ---

    /** Recommend cards counted by the 140dp card + 16 spacing; visible count = columns x 2 rows. */
    fun recommendColumns(contentWidth: Float, spacing: Float = GRID_SPACING_DP): Int =
        max(1, floor((contentWidth + spacing) / (140f + spacing)).toInt())

    fun recommendVisibleCount(contentWidth: Float): Int = recommendColumns(contentWidth) * 2

    /** 0130: the card width that fits [columns] cards in one row of the given content width. */
    fun recommendCardWidth(contentWidth: Float, columns: Int, spacing: Float = GRID_SPACING_DP): Float {
        val cols = max(1, columns)
        return (contentWidth - (cols - 1) * spacing) / cols
    }

    // --- Player (0132 item 5: 5:5 with a 376 floor; 0136 item 5: cover x0.80, 328 floor) ---

    /** Left column of the 5:5 player: half the width, never below 376 (control row 328 + margins 48),
     *  never starving the lyrics column below 200. */
    fun playerLeftWidth(windowWidth: Float): Float {
        if (windowWidth <= 576f) return windowWidth
        return (windowWidth * 0.5f).coerceIn(376f, windowWidth - 200f)
    }

    /** Cover edge inside the player left column: 80% of the inner width, floored at the 328
     *  control-row width (controls share the cover's width), capped at the inner width. */
    fun playerCoverWidth(innerWidth: Float): Float {
        if (innerWidth <= 0f) return 0f
        val floorDp = min(328f, innerWidth)
        return (innerWidth * 0.80f).coerceIn(floorDp, innerWidth)
    }

    // --- Detail pages (0132 item 14: Pad info-pane cover takes half the pane height) ---

    fun detailCoverHeight(paneHeight: Float): Float = paneHeight * 0.5f

    /** Distributes totalWidth across ratio panes (1:4:5, 4:6, 5:5) after removing the gaps. */
    fun paneWidths(totalWidth: Float, spacing: Float, vararg weights: Float): List<Float> {
        val avail = max(0f, totalWidth - spacing * (weights.size - 1))
        val sum = weights.sum()
        return weights.map { if (sum <= 0f) 0f else avail * it / sum }
    }
}

/** Join-date helpers for the achievements page (mirrors Android 0136 item 11 data rules). */
object JoinDates {
    /** Days between an epoch-ms timestamp and now (whole days, never negative). */
    fun daysSince(epochMs: Long, nowMs: Long): Int = max(0L, (nowMs - epochMs) / 86_400_000L).toInt()

    /**
     * NetEase gives no registration timestamp (createTime is always -1 upstream); the only
     * authoritative field is the server-computed createDays. The join *date* is derived as
     * now - createDays (error <= 1 day).
     */
    fun joinDateFromDays(createDays: Int, now: java.time.LocalDate): String =
        now.minusDays(max(0, createDays).toLong()).toString()

    /** Local join date from an epoch-ms timestamp, UTC yyyy-MM-dd (Android formatJoinDate convention). */
    fun formatJoinDate(epochMs: Long): String =
        java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
}
