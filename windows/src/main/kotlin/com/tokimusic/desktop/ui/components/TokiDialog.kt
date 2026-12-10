package com.tokimusic.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp

/**
 * The app-wide dialog, ported from Android ui/components/TokiDialog.kt
 * (0141 port): icon (28dp, primary or error tint) -> spacer 16 -> title
 * titleLarge -> optional subtitle (bodyMedium, onSurfaceVariant, spacer 4)
 * -> spacer 12 -> content -> spacer 20 -> buttons row aligned End
 * (TextButtons; confirm in primary, or error when destructive).
 * Surface: radius 28, surfaceContainerHigh, padding 24.
 *
 * 0148 change (login-crash fix): this no longer opens a separate native
 * window (androidx.compose.ui.window.Dialog). Since 0143 the main window
 * is undecorated, and on Windows the child AWT dialog window created for
 * the QR login dialog killed the process the moment it was opened (the
 * app's other overlays — More panel, song actions, MiniPlayer Pro — are
 * all in-window and never crashed; the whole login chain below the window
 * layer reproduces cleanly). The dialog is now rendered as an in-window
 * overlay: full-size scrim (click / Esc dismisses), the same card centred
 * with a width cap. Call sites are unchanged — every parent fills the
 * window, so the overlay covers the window exactly as the native dialog
 * did. Entry/exit is a short fade + scale, mirroring the platform dialog.
 */
@Composable
fun TokiDialog(
    icon: ImageVector,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissText: String? = "取消",
    confirmDestructive: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Scrim: M3 dialog scrim (black 32%); a click outside the card
        // dismisses, as the native dialog did.
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onDismiss() },
        )
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
        ) {
            Surface(
                modifier = modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (confirmDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    TokiText(title, style = MaterialTheme.typography.titleLarge)
                    if (subtitle != null) {
                        Spacer(Modifier.height(4.dp))
                        TokiText(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    content()
                    Spacer(Modifier.height(20.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (dismissText != null) {
                            TextButton(onClick = onDismiss) { TokiText(dismissText) }
                        }
                        if (confirmText != null && onConfirm != null) {
                            TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                                TokiText(
                                    confirmText,
                                    color = if (confirmDestructive) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
