package com.tokimusic.desktop.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Desktop glass (0141 port of Android ui/theme/Glass.kt).
 *
 * Android renders chrome glass with Haze backdrop sampling (blur 24dp
 * regular / 32dp strong / 85dp MiniPlayer + tint colour effects + a
 * surfaceContainer veil). Compose Desktop has no portable backdrop sampling,
 * so each glass surface is drawn as the flat composite of the SAME layers
 * over the page colour — on tab pages (solid black/white page colour) this is
 * the exact settled colour of Android's stack wherever the backdrop is the
 * page colour itself; over page content it is the documented approximation
 * (see 0141 NOTES, platform differences). The layer recipes and alphas are
 * Android's TokiGlassParams values, unchanged:
 * - tints: dark = white 20% (regular) / 30% (strong);
 *   light = #2A2622 16% then white 46%.
 * - veil: surfaceContainer at 24% (regular) / 45% (strong).
 * - border: 1dp outlineVariant at 45% (TokiScrollChipBackdrop).
 */
object TokiGlassParams {
    const val veilAlpha: Float = 0.24f
    const val strongVeilAlpha: Float = 0.45f
    const val tintDarkAlpha: Float = 0.20f
    const val strongDarkTintAlpha: Float = 0.30f
}

/** Alpha-composite [front] over [back] (both straight-alpha colours). */
fun compositeOver(front: Color, back: Color): Color {
    val a = front.alpha + back.alpha * (1f - front.alpha)
    if (a <= 0f) return Color.Transparent
    fun ch(f: Float, b: Float) = (f * front.alpha + b * back.alpha * (1f - front.alpha)) / a
    return Color(ch(front.red, back.red), ch(front.green, back.green), ch(front.blue, back.blue), a)
}

/** The settled colour of a chrome glass chip over [backdrop] (pure, tested). */
fun glassChipColor(strong: Boolean, dark: Boolean, backdrop: Color, surfaceContainer: Color): Color {
    var c = backdrop
    c = if (dark) {
        val tintAlpha = if (strong) TokiGlassParams.strongDarkTintAlpha else TokiGlassParams.tintDarkAlpha
        compositeOver(Color.White.copy(alpha = tintAlpha), c)
    } else {
        c = compositeOver(Color(0xFF2A2622).copy(alpha = 0.16f), c)
        compositeOver(Color.White.copy(alpha = 0.46f), c)
    }
    val veil = if (strong) TokiGlassParams.strongVeilAlpha else TokiGlassParams.veilAlpha
    return compositeOver(surfaceContainer.copy(alpha = veil), c)
}

/**
 * Android TokiScrollChipBackdrop, desktop form: nav capsule, title chips,
 * back chip and glass icon buttons. [strong] = the bottom-chrome/header
 * recipe (32dp + 45% veil on Android); regular = scroll-chip recipe.
 */
@Composable
fun TokiGlassBackdrop(
    shape: Shape,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    backdrop: Color = tokiPageColor(),
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    Box(
        modifier
            .clip(shape)
            .background(glassChipColor(strong, dark, backdrop, scheme.surfaceContainer))
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.45f), shape),
    )
}

/**
 * MiniPlayer glass (Android tokiContentGlassMiniPlayer): 85dp blur with NO
 * tint + the dynamic [veil] over it. Desktop: the veil composited over the
 * page colour (the blur of a solid page backdrop is the page colour itself).
 */
@Composable
fun MiniPlayerGlassBackdrop(
    shape: Shape,
    veil: Color,
    modifier: Modifier = Modifier,
    backdrop: Color = tokiPageColor(),
) {
    Box(
        modifier
            .clip(shape)
            .background(compositeOver(veil, backdrop)),
    )
}
