package com.tokimusic.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.ui.theme.FredokaFamily
import com.tokimusic.desktop.ui.theme.TokiGlassBackdrop
import com.tokimusic.desktop.ui.theme.TokiSpace

/**
 * The shell's floating header, rebuilt to the user's 0148 mock:
 * - Brand row (56dp): the app mark at the top-left — the bundled icon
 *   (white disc + black note glyph, exactly the launcher icon clipped
 *   to a circle) + "TokiMusic" in Fredoka SemiBold — and at the right
 *   the page's trailing action (avatar on tab pages, favourite star /
 *   follow on detail pages) followed by the bare window controls
 *   (WindowControlsBare: glyphs directly on the header, no capsule).
 * - Title row (min 64dp): the back chip (second-level pages) + the
 *   page-title capsule — the same strong-glass pill the Android port
 *   established (0141), now sitting under the brand row at the left,
 *   as drawn in the mock.
 * The whole header is the window's drag band (Main.kt lays the drag
 * strip underneath it at this measured height); its buttons compose
 * above the strip and keep their clicks.
 * Desktop differences: no status-bar inset (desktop window has none);
 * the Haze backdrop is the desktop glass composite (Glass.kt).
 */
@Composable
fun ShellHeader(
    title: String,
    onBack: (() -> Unit)?,
    onHeightMeasured: (Dp) -> Unit,
    modifier: Modifier = Modifier,
    titleAlpha: Float = 1f,
    titleOffsetY: Float = 0f,
    titleSolidColor: Color? = null,
    titleBadge: String? = null,
    titleFontFamily: FontFamily? = null,
    titleFontWeight: FontWeight? = null,
    trailing: (@Composable () -> Unit)? = null,
    windowControls: (@Composable () -> Unit)? = null,
) {
    val density = LocalDensity.current
    Column(
        modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightMeasured(with(density) { it.height.toDp() }) }
            .padding(horizontal = TokiSpace.xl),
    ) {
        // ---- brand row ----
        Row(
            Modifier.fillMaxWidth().height(56.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource("icon.png"),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                TokiText(
                    "TokiMusic",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    fontFamily = FredokaFamily,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailing != null) {
                    trailing()
                    if (windowControls != null) Spacer(Modifier.width(TokiSpace.md))
                }
                windowControls?.invoke()
            }
        }
        // ---- title row ----
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                TokiScrollBackChip(onBack, strong = true)
                Spacer(Modifier.width(TokiSpace.md))
            }
            TitleChip(
                title = title,
                strong = true,
                titleAlpha = titleAlpha,
                titleOffsetY = titleOffsetY,
                titleSolidColor = titleSolidColor,
                titleBadge = titleBadge,
                titleFontFamily = titleFontFamily,
                titleFontWeight = titleFontWeight,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * The page-title capsule (Android OverlayHeader's title chip, 0141
 * values): pill shape, min height 56, strong glass, headlineMedium Bold
 * (page-name titles pass Fredoka SemiBold), optional beta badge, and the
 * scroll-driven fade/slide the detail pages drive via
 * [titleAlpha]/[titleOffsetY]; [titleSolidColor] puts an opaque layer
 * under the glass (detail pages pass the page colour once scrolled).
 */
@Composable
fun TitleChip(
    title: String,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    titleAlpha: Float = 1f,
    titleOffsetY: Float = 0f,
    titleSolidColor: Color? = null,
    titleBadge: String? = null,
    titleFontFamily: FontFamily? = null,
    titleFontWeight: FontWeight? = null,
) {
    val content = MaterialTheme.colorScheme.onSurface
    val titleShape = RoundedCornerShape(percent = 50)
    Box(
        modifier
            .heightIn(min = 56.dp)
            .clip(titleShape)
            .graphicsLayer { alpha = titleAlpha; translationY = titleOffsetY }
            .let { if (titleSolidColor != null) it.background(titleSolidColor, titleShape) else it },
        contentAlignment = Alignment.CenterStart,
    ) {
        TokiGlassBackdrop(
            shape = titleShape,
            strong = strong,
            modifier = Modifier.matchParentSize(),
        )
        AnimatedContent(
            targetState = title,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 }) togetherWith
                    (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 4 })
            },
            label = "headerTitle",
        ) { currentTitle ->
            Row(
                Modifier.padding(horizontal = TokiSpace.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TokiText(
                    currentTitle,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = titleFontWeight ?: FontWeight.Bold,
                    fontFamily = titleFontFamily,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (titleBadge != null) {
                    Box(
                        Modifier.clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        TokiText(
                            titleBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Android TokiScrollBackChip: 56dp round glass chip, 24dp ArrowBack icon. */
@Composable
fun TokiScrollBackChip(
    onClick: () -> Unit,
    strong: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val content = MaterialTheme.colorScheme.onSurface
    TokiLongPressLabel("返回") {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null) { onClick() }
                .pressScale(interaction),
            contentAlignment = Alignment.Center,
        ) {
            TokiGlassBackdrop(
                shape = CircleShape,
                strong = strong,
                modifier = Modifier.matchParentSize(),
            )
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = content,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Android TokiGlassIconButton: same 56dp glass circle as the back chip,
 *  for header trailing actions (favourite star, follow, close). */
@Composable
fun TokiGlassIconButton(
    icon: ImageVector,
    label: String,
    strong: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    TokiLongPressLabel(label) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null) { onClick() }
                .pressScale(interaction),
            contentAlignment = Alignment.Center,
        ) {
            TokiGlassBackdrop(
                shape = CircleShape,
                strong = strong,
                modifier = Modifier.matchParentSize(),
            )
            Icon(
                icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
