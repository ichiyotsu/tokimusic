package com.tokimusic.desktop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Theme ported from Android ui/theme/Theme.kt + TokiMusicColors.kt (0141 port):
 * - Colour schemes: the Android fixed palette, role for role (verified against
 *   TokiMusicColors.kt in the 0141 audit).
 * - Typography: the M3 default type scale with EVERY style set to
 *   fontFamily = ChromeFamily and fontWeight = Bold (Android
 *   Typography.withTokiType) — App code renders text through TokiText, which
 *   re-routes by content; the theme family only serves Material3-internal text.
 * - Shapes: the TokiUI ladder 4 / 8 / 12 / 16 / 28.
 * - Space tokens: xs 4 / sm 8 / md 12 / lg 16 / xl 24 / xxl 32.
 */

val TokiBlack = Color(0xFF000000)
val TokiCard = Color(0xFF1C1C1E)
val TokiMiniPlayer = Color(0xFF2C2C2E)
val TokiPill = Color(0xFF54545F)
val TokiSecondary = Color(0xFF8E8E93)
val TokiPlayKey = Color(0xFFF5E6D3)
val TokiPlayKeyIcon = Color(0xFF2E1A0C)
val TokiLogoutRed = Color(0xFFFF3B30)
val TokiWarmTop = Color(0xFF5A2A12)
val TokiWarmBottom = Color(0xFF2E1A0C)

val TokiInk = Color(0xFF1C1C1E)
val TokiCardLight = Color(0xFFF2F2F4)
val TokiSurfaceHighLight = Color(0xFFE9E9ED)
val TokiPillLight = Color(0xFFD9D6E2)
val TokiSecondaryLight = Color(0xFF6E6E73)

/** Android LocalDarkTheme: true when the dark scheme is active. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** Android tokiPillColor(): the selected nav-item pill. */
@Composable
fun tokiPillColor(): Color = if (LocalDarkTheme.current) TokiPill else TokiPillLight

/** Android tokiPageColor(): solid page colour (black / white). */
@Composable
fun tokiPageColor(): Color = if (LocalDarkTheme.current) TokiBlack else Color.White

fun tokiDarkColorScheme() = darkColorScheme(
    primary = TokiPlayKey, onPrimary = TokiPlayKeyIcon,
    primaryContainer = Color(0xFF3D3D4E), onPrimaryContainer = Color.White,
    inversePrimary = TokiPlayKey,
    secondary = TokiSecondary, onSecondary = Color.Black,
    secondaryContainer = TokiMiniPlayer, onSecondaryContainer = Color.White,
    tertiary = TokiPlayKey, onTertiary = TokiPlayKeyIcon,
    tertiaryContainer = TokiMiniPlayer, onTertiaryContainer = Color.White,
    background = TokiBlack, onBackground = Color.White,
    surface = TokiBlack, onSurface = Color.White,
    surfaceVariant = TokiCard, onSurfaceVariant = TokiSecondary,
    surfaceDim = TokiBlack, surfaceBright = TokiMiniPlayer,
    surfaceContainerLowest = TokiBlack, surfaceContainerLow = Color(0xFF0E0E10),
    surfaceContainer = TokiCard, surfaceContainerHigh = TokiMiniPlayer,
    surfaceContainerHighest = Color(0xFF3D3D4E),
    inverseSurface = Color.White, inverseOnSurface = Color.Black,
    error = TokiLogoutRed, onError = Color.White,
    errorContainer = Color(0xFF5A1A18), onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF55555E), outlineVariant = TokiMiniPlayer, scrim = Color.Black,
    surfaceTint = TokiPlayKey,
)

fun tokiLightColorScheme() = lightColorScheme(
    primary = TokiPlayKey, onPrimary = TokiPlayKeyIcon,
    primaryContainer = Color(0xFFE7E3EF), onPrimaryContainer = TokiInk,
    inversePrimary = TokiPlayKey,
    secondary = TokiSecondaryLight, onSecondary = Color.White,
    secondaryContainer = TokiSurfaceHighLight, onSecondaryContainer = TokiInk,
    tertiary = TokiPlayKey, onTertiary = TokiPlayKeyIcon,
    tertiaryContainer = TokiSurfaceHighLight, onTertiaryContainer = TokiInk,
    background = Color.White, onBackground = TokiInk,
    surface = Color.White, onSurface = TokiInk,
    surfaceVariant = TokiCardLight, onSurfaceVariant = TokiSecondaryLight,
    surfaceDim = Color(0xFFDDDDE2), surfaceBright = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F7F9),
    surfaceContainer = TokiCardLight, surfaceContainerHigh = TokiSurfaceHighLight,
    surfaceContainerHighest = Color(0xFFDEDEE5),
    inverseSurface = TokiInk, inverseOnSurface = Color.White,
    error = TokiLogoutRed, onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF5A1A18),
    outline = Color(0xFFC6C6C8), outlineVariant = Color(0xFFE3E3E8), scrim = Color.Black,
    surfaceTint = TokiPlayKey,
)

/** TokiUI shape ladder (identical to MD3 defaults, per spec). */
val TokiShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

/** TokiUI space tokens (android/tokiui semantic tokens: space xs/sm/md/lg/xl/xxl). */
object TokiSpace {
    val xs = 4.dp; val sm = 8.dp; val md = 12.dp; val lg = 16.dp; val xl = 24.dp; val xxl = 32.dp

    // Legacy aliases used by screens not yet ported in 0141 (deleted with
    // each screen's port): the old desktop page margin was 24dp, the old
    // detail list margin 16dp.
    val pageMargin = 24.dp
    val detailListMargin = 16.dp
}

/** Android Typography.withTokiType: default scale, ChromeFamily + Bold on every style. */
private fun tokiTypography(): Typography {
    val base = Typography()
    fun TextStyle.bold() = copy(fontFamily = ChromeFamily, fontWeight = FontWeight.Bold)
    return Typography(
        displayLarge = base.displayLarge.bold(), displayMedium = base.displayMedium.bold(), displaySmall = base.displaySmall.bold(),
        headlineLarge = base.headlineLarge.bold(), headlineMedium = base.headlineMedium.bold(), headlineSmall = base.headlineSmall.bold(),
        titleLarge = base.titleLarge.bold(), titleMedium = base.titleMedium.bold(), titleSmall = base.titleSmall.bold(),
        bodyLarge = base.bodyLarge.bold(), bodyMedium = base.bodyMedium.bold(), bodySmall = base.bodySmall.bold(),
        labelLarge = base.labelLarge.bold(), labelMedium = base.labelMedium.bold(), labelSmall = base.labelSmall.bold(),
    )
}

@Composable
fun TokiMusicTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val typography = remember { tokiTypography() }
    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) tokiDarkColorScheme() else tokiLightColorScheme(),
            shapes = TokiShapes,
            typography = typography,
            content = content,
        )
    }
}
