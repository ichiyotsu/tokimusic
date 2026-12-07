package com.tokimusic.desktop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * TokiUI token port for TokiMusic (TokiUI for Music spec). Every value is copied from the
 * Android implementation, which is the single source of truth:
 * - Colours: android ui/theme/TokiMusicColors.kt (fixed palette, dark default + paired light).
 * - Shapes: TokiUI shape ladder 4 / 8 / 12 / 16 / 28 (identical to MD3 defaults, per spec).
 * - Type: TokiUI for Music policy is Bold everywhere (user decision 2026-11-21 on Android).
 * - Space tokens: xs 4 / sm 8 / md 12 / lg 16 / xl 24 / xxl 32; page margin 24dp.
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

/** TokiUI shape ladder (spec: identical to MD3 defaults). */
val TokiShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

/** TokiUI space tokens. */
object TokiSpace {
    val xs = 4.dp; val sm = 8.dp; val md = 12.dp; val lg = 16.dp; val xl = 24.dp; val xxl = 32.dp
    val pageMargin = xl
    val detailListMargin = lg
}

/**
 * Bundled fonts, same files as Android res/font: Inter (Latin/digits), PingFang SC Bold
 * (Han), Noto Sans JP Bold, Noto Sans KR Bold, Fredoka SemiBold (page-name titles).
 * The family list order mirrors Android's ChromeFamily intent (Inter first, then the CJK
 * bold files); Skia performs per-glyph fallback across the list on Desktop.
 */
object TokiFonts {
    private fun load(resource: String, weight: FontWeight): Font =
        // Compose Desktop loads TTFs straight from the classpath (fonts/ in resources).
        androidx.compose.ui.text.platform.Font(resource, weight, FontStyle.Normal)

    val bodyFamily: FontFamily by lazy {
        FontFamily(
            load("fonts/inter.ttf", FontWeight.Normal),
            load("fonts/inter.ttf", FontWeight.Bold),
            load("fonts/pingfang_bold.ttf", FontWeight.Bold),
            load("fonts/pingfang_bold.ttf", FontWeight.Normal),
            load("fonts/noto_sans_jp_bold.ttf", FontWeight.Bold),
            load("fonts/noto_sans_kr.ttf", FontWeight.Bold),
        )
    }

    /** Fredoka SemiBold: first-level page-name titles (Home / Library), as on Android (0133). */
    val pageNameFamily: FontFamily by lazy {
        FontFamily(load("fonts/fredoka_semibold.ttf", FontWeight.SemiBold))
    }
}

private fun boldTypography(family: FontFamily): Typography {
    val base = Typography()
    fun style(s: androidx.compose.ui.text.TextStyle) = s.copy(fontFamily = family, fontWeight = FontWeight.Bold)
    return Typography(
        displayLarge = style(base.displayLarge), displayMedium = style(base.displayMedium), displaySmall = style(base.displaySmall),
        headlineLarge = style(base.headlineLarge), headlineMedium = style(base.headlineMedium), headlineSmall = style(base.headlineSmall),
        titleLarge = style(base.titleLarge), titleMedium = style(base.titleMedium), titleSmall = style(base.titleSmall),
        bodyLarge = style(base.bodyLarge), bodyMedium = style(base.bodyMedium), bodySmall = style(base.bodySmall),
        labelLarge = style(base.labelLarge), labelMedium = style(base.labelMedium), labelSmall = style(base.labelSmall),
    )
}

@Composable
fun TokiMusicTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val typography = remember { boldTypography(TokiFonts.bodyFamily) }
    MaterialTheme(
        colorScheme = if (darkTheme) tokiDarkColorScheme() else tokiLightColorScheme(),
        shapes = TokiShapes,
        typography = typography,
        content = content,
    )
}
