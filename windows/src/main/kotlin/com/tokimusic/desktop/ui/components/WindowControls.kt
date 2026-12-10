package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.tokimusic.desktop.ui.theme.TokiGlassBackdrop

/**
 * Fused window controls (0143, user item 2) — a desktop-only addition, not
 * an Android port (Android has no window chrome). The window runs
 * undecorated (see Main.kt), so minimise / maximise / close live inside the
 * app as one glass capsule in the floating header's right side, directly
 * beside the header's own trailing control (the avatar on tab pages), per
 * the user's reference sketch:
 * - one pill, 48dp high (the avatar's height, so the two align), strong
 *   glass — the same TokiGlassBackdrop recipe and 1dp border as the title
 *   chip and the glass icon buttons;
 * - three segments of 44dp, white line glyphs drawn on Canvas (minimise =
 *   bar, maximise = square, restore = overlapping squares, close = X) in
 *   the onSurface colour, so the light theme inverts with the scheme;
 * - hover/pressed washes on each segment (onSurface 10% / 16%); the close
 *   segment follows the Windows convention instead — solid #E81123 on
 *   hover (#C50E1E pressed) with a white glyph. The design tokens have no
 *   destructive-red role; the platform convention wins for a window close
 *   button and the deviation is recorded in the 0143 NOTES.
 * - each segment carries the same hover tooltip as the other header
 *   buttons (TokiLongPressLabel).
 * On pages without the shell header (Mine / Player) Main.kt overlays this
 * same capsule at the top right instead.
 */

/** Capsule height: matches the header avatar (48dp) so they align. */
val WindowControlsCapsuleHeight = 48.dp

/** One segment's width; three segments make the 132dp capsule. */
private val WindowControlSegmentWidth = 44.dp

/** Windows' close-button red (hover); pressed is its darker sibling. */
private val CloseHoverRed = Color(0xFFE81123)
private val ClosePressedRed = Color(0xFFC50E1E)

/** Maximise <-> restore toggle shared by the capsule and the title-band
 *  double-click (Main.kt's drag strip). */
fun toggleWindowMaximized(state: WindowState) {
    state.placement =
        if (state.placement == WindowPlacement.Maximized) WindowPlacement.Floating
        else WindowPlacement.Maximized
}

@Composable
fun WindowControlsCapsule(
    windowState: WindowState,
    onCloseRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(percent = 50)
    val maximized = windowState.placement == WindowPlacement.Maximized
    Box(modifier.clip(shape)) {
        // Glass layer as a matchParentSize sibling; the segment row is the
        // only size-defining child (the header glass pattern).
        TokiGlassBackdrop(shape = shape, strong = true, modifier = Modifier.matchParentSize())
        Row(verticalAlignment = Alignment.CenterVertically) {
            WindowControlButton(
                label = "最小化",
                onClick = { windowState.isMinimized = true },
            ) { drawMinimizeGlyph(it) }
            WindowControlButton(
                label = if (maximized) "还原" else "最大化",
                onClick = { toggleWindowMaximized(windowState) },
            ) { if (maximized) drawRestoreGlyph(it) else drawMaximizeGlyph(it) }
            WindowControlButton(
                label = "关闭",
                danger = true,
                onClick = onCloseRequest,
            ) { drawCloseGlyph(it) }
        }
    }
}

/**
 * Bare-glyph window controls (0148, the user's top-bar mock): the same
 * three actions without the glass capsule — the glyphs sit directly on
 * the header's brand row, right of the avatar, exactly as drawn in the
 * mock ("O − O X" with no pill behind them). Segments are 40dp squares;
 * the hover wash is a small rounded rect so a hovered segment still
 * reads as a button, and the close segment keeps the Windows red.
 * Used by the shell header; the 0143 capsule above remains in service
 * on the Player page, which has no header row to fuse into.
 */
@Composable
fun WindowControlsBare(
    windowState: WindowState,
    onCloseRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val maximized = windowState.placement == WindowPlacement.Maximized
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        WindowControlButton(
            label = "最小化",
            bare = true,
            onClick = { windowState.isMinimized = true },
        ) { drawMinimizeGlyph(it) }
        WindowControlButton(
            label = if (maximized) "还原" else "最大化",
            bare = true,
            onClick = { toggleWindowMaximized(windowState) },
        ) { if (maximized) drawRestoreGlyph(it) else drawMaximizeGlyph(it) }
        WindowControlButton(
            label = "关闭",
            danger = true,
            bare = true,
            onClick = onCloseRequest,
        ) { drawCloseGlyph(it) }
    }
}

@Composable
private fun WindowControlButton(
    label: String,
    danger: Boolean = false,
    bare: Boolean = false,
    onClick: () -> Unit,
    glyph: DrawScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val wash = when {
        danger && pressed -> ClosePressedRed
        danger && hovered -> CloseHoverRed
        pressed -> onSurface.copy(alpha = 0.16f)
        hovered -> onSurface.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    val glyphColor = if (danger && (hovered || pressed)) Color.White else onSurface
    TokiLongPressLabel(label) {
        Box(
            if (bare) {
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(wash)
                    .clickable(interactionSource = interaction, indication = null) { onClick() }
            } else {
                Modifier
                    .width(WindowControlSegmentWidth)
                    .height(WindowControlsCapsuleHeight)
                    .background(wash)
                    .clickable(interactionSource = interaction, indication = null) { onClick() }
            },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.width(15.dp).height(15.dp)) { glyph(glyphColor) }
        }
    }
}

private fun DrawScope.drawMinimizeGlyph(color: Color) {
    val y = size.height / 2f
    drawLine(
        color = color,
        start = Offset(size.width * 0.18f, y),
        end = Offset(size.width * 0.82f, y),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMaximizeGlyph(color: Color) {
    val inset = size.width * 0.20f
    drawRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2, size.height - inset * 2),
        style = Stroke(width = 1.5.dp.toPx()),
    )
}

private fun DrawScope.drawRestoreGlyph(color: Color) {
    // Two overlapping squares of side s: the front one sits down-left, the
    // back one up-right; of the back one only the parts outside the front
    // square are drawn (top edge, right edge, and the two stubs).
    val strokeWidth = 1.5.dp.toPx()
    val s = size.width * 0.46f
    val fx = size.width * 0.16f
    val fy = size.height * 0.38f
    val bx = size.width * 0.38f
    val by = size.height * 0.16f
    drawLine(color, Offset(bx, by), Offset(bx + s, by), strokeWidth, StrokeCap.Butt) // back top
    drawLine(color, Offset(bx + s, by), Offset(bx + s, by + s), strokeWidth, StrokeCap.Butt) // back right
    drawLine(color, Offset(bx, by), Offset(bx, fy), strokeWidth, StrokeCap.Butt) // back left stub
    drawLine(color, Offset(fx + s, by + s), Offset(bx + s, by + s), strokeWidth, StrokeCap.Butt) // back bottom stub
    drawRect(
        color = color,
        topLeft = Offset(fx, fy),
        size = Size(s, s),
        style = Stroke(width = strokeWidth),
    )
}

private fun DrawScope.drawCloseGlyph(color: Color) {
    val strokeWidth = 1.8.dp.toPx()
    val inset = size.width * 0.20f
    drawLine(
        color = color,
        start = Offset(inset, inset),
        end = Offset(size.width - inset, size.height - inset),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(size.width - inset, inset),
        end = Offset(inset, size.height - inset),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
}
