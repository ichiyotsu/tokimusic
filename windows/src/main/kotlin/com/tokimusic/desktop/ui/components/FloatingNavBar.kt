package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.ui.theme.FredokaFamily
import com.tokimusic.desktop.ui.theme.TokiGlassBackdrop
import com.tokimusic.desktop.ui.theme.tokiPillColor

/**
 * Bottom floating nav, ported from Android ui/components/FloatingNavBar.kt
 * (0141 port):
 * - Capsule: pill shape (50%), STRONG glass, inner padding 8dp on all sides;
 *   the glass is a matchParentSize sibling and the item row is the only
 *   size-defining child (the Android 0.1.7 vanishing-bar rule).
 * - Items: 64x56dp, icon-only (24dp, Icons.Rounded), tint onSurface in both
 *   states; selected = pill-colour background (tokiPillColor) behind the
 *   icon, item clipped to a circle. Labels exist only as tooltips; the
 *   page-name labels use Fredoka SemiBold.
 * - Entries are exactly Home + Library. Mine is NOT a capsule entry (it is
 *   the header avatar); search is the separate 56dp round button 8dp away
 *   (TokiSideActionButton), same strong glass.
 */
enum class NavDest { Home, Library }

@Composable
fun FloatingNavBar(
    current: NavDest,
    onSelect: (NavDest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(percent = 50)
    val inset = 8.dp
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        TokiGlassBackdrop(shape = shape, strong = true, modifier = Modifier.matchParentSize())
        Row(
            modifier = Modifier.padding(horizontal = inset, vertical = inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(Icons.Rounded.Home, "Home", current == NavDest.Home, pageNameLabel = true) { onSelect(NavDest.Home) }
            NavItem(Icons.Rounded.LibraryMusic, "Library", current == NavDest.Library, pageNameLabel = true) { onSelect(NavDest.Library) }
        }
    }
}

/** The capsule + the separate search round button, 8dp apart (Android NavCapsuleRow). */
@Composable
fun NavCapsuleRow(
    current: NavDest,
    onSelect: (NavDest) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        FloatingNavBar(current, onSelect)
        TokiSideActionButton(
            Icons.Rounded.Search,
            "搜索",
            onClick = onSearch,
        )
    }
}

/** Android TokiSideActionButton: 56dp round glass button, 24dp icon. */
@Composable
fun TokiSideActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.requiredSize(56.dp).clipToBounds()) {
        TokiLongPressLabel(contentDescription) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable(interactionSource = interaction, indication = null) { onClick() }
                    .pressScale(interaction),
                contentAlignment = Alignment.Center,
            ) {
                TokiGlassBackdrop(shape = CircleShape, strong = true, modifier = Modifier.matchParentSize())
                Icon(
                    icon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    pageNameLabel: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    val pillColor = tokiPillColor()
    TokiLongPressLabel(
        label,
        labelFontFamily = if (pageNameLabel) FredokaFamily else null,
        labelFontWeight = if (pageNameLabel) FontWeight.SemiBold else null,
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 56.dp)
                .clip(CircleShape)
                .background(if (selected) pillColor else Color.Transparent)
                .clickable(interactionSource = interaction, indication = null) { onClick() }
                .pressScale(interaction),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = scheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
