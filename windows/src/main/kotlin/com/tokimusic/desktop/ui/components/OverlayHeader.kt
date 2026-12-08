package com.tokimusic.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.ui.theme.TokiGlassBackdrop
import com.tokimusic.desktop.ui.theme.TokiSpace

/**
 * The one floating title header, ported from Android
 * ui/components/OverlayHeader.kt (0141 port):
 * - Row: min height 64, horizontal padding xl (24); left group (back chip +
 *   title chip, fixed 12dp gap) and trailing group via SpaceBetween.
 * - Title chip: pill shape (50%), min height 56, strong glass backdrop, text
 *   padding horizontal lg (16), headlineMedium Bold in onSurface; page-name
 *   titles pass Fredoka SemiBold via [titleFontFamily]/[titleFontWeight].
 * - [titleAlpha]/[titleOffsetY] apply to the title chip only (detail pages
 *   fade the title in on scroll; the back chip is always visible).
 * - [titleBadge]: small badge right after the title text (6dp radius,
 *   surfaceContainerHigh, padding 6/2, labelSmall, onSurfaceVariant, 8dp gap).
 * - [titleSolidColor]: opaque layer under the title chip's glass (detail
 *   pages pass the page colour once scrolled).
 * Desktop differences: no status-bar inset (desktop window has none — the
 * Android statusBarsPadding contributes 0 at the top of a desktop window);
 * the Haze backdrop is the desktop glass composite (Glass.kt).
 */
@Composable
fun OverlayTitleHeader(
    title: String,
    onBack: (() -> Unit)?,
    onHeightMeasured: (Dp) -> Unit,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    titleAlpha: Float = 1f,
    titleOffsetY: Float = 0f,
    trailing: (@Composable () -> Unit)? = null,
    titleSolidColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
    titleBadge: String? = null,
    titleFontFamily: FontFamily? = null,
    titleFontWeight: FontWeight? = null,
) {
    val density = LocalDensity.current
    val content = MaterialTheme.colorScheme.onSurface
    val titleShape = RoundedCornerShape(percent = 50)
    Row(
        modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightMeasured(with(density) { it.height.toDp() }) }
            .heightIn(min = 64.dp)
            .padding(horizontal = TokiSpace.xl),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(TokiSpace.md))
            }
            if (onBack != null) {
                TokiScrollBackChip(onBack, strong = strong)
                Spacer(Modifier.width(TokiSpace.md))
            }
            Box(
                Modifier
                    .weight(1f, fill = false)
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
        if (trailing != null) {
            Box(Modifier.padding(start = TokiSpace.md)) {
                trailing()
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
