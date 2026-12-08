package com.tokimusic.desktop.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Cover-derived colours, ported verbatim from Android ui/theme/CoverColors.kt
 * (0141 port). Every function here is the Android pure function with the same
 * constants; only the pixel source differs (Skia instead of Coil/Bitmap —
 * see CoverImageLoader in ui/components/Common.kt, which rasterises the
 * cover to 48x48 exactly like Android's extractCoverColors).
 */
data class CoverColors(val top: Color, val bottom: Color) {
    fun toBrush(): Brush = Brush.verticalGradient(listOf(top, bottom))

    fun colorAt(fraction: Float): Color = lerp(top, bottom, fraction.coerceIn(0f, 1f))

    fun isLight(): Boolean = top.relativeLuminance() > 0.35
    fun onCoverText(): Color = if (isLight()) Color(0xFF1C1C1E) else Color.White
    fun onCoverTextDim(): Color = onCoverText().copy(alpha = 0.7f)

    fun onCoverTextAt(fraction: Float): Color =
        if (colorAt(fraction).relativeLuminance() > 0.35) Color(0xFF1C1C1E) else Color.White

    fun onCoverTextDimAt(fraction: Float): Color = onCoverTextAt(fraction).copy(alpha = 0.7f)

    fun playButtonBg(): Color =
        if (isLight()) lerp(top, Color.Black, 0.65f) else lerp(top, Color.White, 0.75f)

    fun playButtonIcon(): Color = if (isLight()) Color.White else Color.Black

    fun onCoverButtonBg(): Color =
        if (isLight()) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f)
}

fun Color.relativeLuminance(): Double {
    fun lin(c: Float): Double {
        val v = c.toDouble()
        return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * lin(red) + 0.7152 * lin(green) + 0.0722 * lin(blue)
}

fun miniPlayerGlassVeil(top: Color, bottom: Color, lightMode: Boolean = false): Color {
    var l = (top.relativeLuminance() + bottom.relativeLuminance()) / 2.0
    if (lightMode) l = maxOf(l, 0.85)
    val f = ((l - 0.04) / (0.65 - 0.04)).coerceIn(0.0, 1.0).toFloat()
    val base = lerp(Color.White, Color(0xFF2C2C2E), f)
    return base.copy(alpha = 0.25f + (0.35f - 0.25f) * f)
}

fun detailGradientColorAt(top: Color, bottom: Color, gradientBottom: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return if (f <= 0.5f) {
        lerp(top, bottom, f / 0.5f)
    } else {
        lerp(bottom, gradientBottom, (f - 0.5f) / 0.5f)
    }
}

fun moreSheetGlassVeil(top: Color, bottom: Color, lightMode: Boolean): Color {
    val base = lerp(top, bottom, 0.5f)
    return if (lightMode) {
        lerp(base, Color.White, 0.62f).copy(alpha = 0.78f)
    } else {
        lerp(base, Color.Black, 0.45f).copy(alpha = 0.78f)
    }
}

fun glassFallbackColor(veil: Color, base: Color): Color {
    val a = veil.alpha
    return Color(
        red = veil.red * a + base.red * (1f - a),
        green = veil.green * a + base.green * (1f - a),
        blue = veil.blue * a + base.blue * (1f - a),
        alpha = 1f,
    )
}

fun moreSheetGlassFallback(top: Color, bottom: Color, lightMode: Boolean): Color =
    glassFallbackColor(moreSheetGlassVeil(top, bottom, lightMode), lerp(top, bottom, 0.5f))

fun coverBottomFadeColor(top: Color, bottom: Color, lightMode: Boolean): Color {
    val base = lerp(top, bottom, 0.5f)
    return if (lightMode) {
        lerp(base, Color.White, 0.35f).copy(alpha = 0.85f)
    } else {
        lerp(base, Color.Black, 0.45f).copy(alpha = 0.85f)
    }
}

fun settingsSheetGlassVeil(coverColors: CoverColors?, lightMode: Boolean): Color? {
    val c = coverColors ?: return null
    if (lightMode) return moreSheetGlassVeil(c.top, c.bottom, lightMode = true)
    val mid = lerp(c.top, c.bottom, 0.5f)
    val darkened = lerp(mid, Color.Black, 0.2f)
    return lerp(darkened, Color(0xFF2C2C2E), 0.5f).copy(alpha = 0.78f)
}

/** The settings overlay's solid fallback: veil composited over the mid colour
 *  (Android uses the veil over live blur; desktop has no backdrop sampling, so
 *  the settled-glass colour is this composite — same recipe as
 *  moreSheetGlassFallback). */
fun settingsSheetGlassFallback(coverColors: CoverColors?, lightMode: Boolean): Color? {
    val c = coverColors ?: return null
    val veil = settingsSheetGlassVeil(c, lightMode) ?: return null
    return glassFallbackColor(veil, lerp(c.top, c.bottom, 0.5f))
}

val CoverColorsFallback: CoverColors = CoverColors(TokiWarmTop, TokiWarmBottom)

fun coverGradientFromPixels(pixels: IntArray): Pair<Int, Int> {
    if (pixels.isEmpty()) return fallbackPair()
    var rSum = 0L; var gSum = 0L; var bSum = 0L; var n = 0L
    for (p in pixels) {
        if ((p ushr 24) < 0x10) continue
        rSum += (p shr 16) and 0xFF; gSum += (p shr 8) and 0xFF; bSum += p and 0xFF; n++
    }
    if (n == 0L) return fallbackPair()
    val r = rSum.toDouble() / n / 255.0
    val g = gSum.toDouble() / n / 255.0
    val b = bSum.toDouble() / n / 255.0
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    if (max - min < 0.05 || max < 0.03) return fallbackPair()
    val scale = (0.45 / max).coerceIn(0.5, 3.0)
    fun pack(rv: Double, gv: Double, bv: Double): Int {
        val ri = (rv * 255.0).toInt().coerceIn(0, 255)
        val gi = (gv * 255.0).toInt().coerceIn(0, 255)
        val bi = (bv * 255.0).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }
    val top = pack(r * scale, g * scale, b * scale)
    val bottom = pack(r * scale * 0.45, g * scale * 0.45, b * scale * 0.45)
    return top to bottom
}

private fun fallbackPair(): Pair<Int, Int> =
    (TokiWarmTop.toArgbInt() to TokiWarmBottom.toArgbInt())

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

fun coverColorsFromPixels(pixels: IntArray): CoverColors {
    val (top, bottom) = coverGradientFromPixels(pixels)
    return CoverColors(Color(top), Color(bottom))
}
