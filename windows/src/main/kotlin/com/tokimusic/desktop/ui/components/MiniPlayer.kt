package com.tokimusic.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.data.lyric.LyricLine
import com.tokimusic.desktop.data.lyric.YrcParser
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.LocalDarkTheme
import com.tokimusic.desktop.ui.theme.MiniPlayerGlassBackdrop
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.miniPlayerGlassVeil
import kotlinx.coroutines.withTimeoutOrNull

/**
 * MiniPlayer, ported from Android ui/player/PlayerScreen.kt MiniPlayer
 * (0141 port). Structure and values are Android's:
 * - Outer box: full width, horizontal padding 16, pill shape (50%), the
 *   MiniPlayer glass (85dp blur + dynamic veil on Android; desktop draws the
 *   veil composite — Glass.kt).
 * - Row padding start 9 / end 8 / top 6 / bottom 6, spacing 10; cover 50dp
 *   radius 14 with a +4dp visual x offset; line 1 = current lyric line
 *   (marquee, titleMedium, language-routed), line 2 = "name · artists"
 *   (bodySmall, fixed #D9D9D9); play button 56dp circle, 32dp icon, the ONLY
 *   control (next/prev are horizontal swipes, 72dp threshold).
 * - Progress: 2dp line inset 38dp at both ends, colour from the cover
 *   (onCoverText at 100% / 30%).
 * - Long-press 1.5s (stationary) triggers MiniPlayer Pro via [onProTrigger];
 *   the click within 600ms after a trigger is swallowed.
 * Total height = 6 + 56 + 6 + 2 = 70dp.
 */

/** Android miniPlayerLyricText: current line's text, else the song name. */
fun miniPlayerLyricText(lines: List<LyricLine>, positionMs: Long, fallbackTitle: String): String {
    val idx = YrcParser.activeLineIndex(lines, positionMs)
    if (idx < 0) return fallbackTitle
    return lines[idx].text.trim().ifEmpty { fallbackTitle }
}

/** Android MINI_PRO_LONG_PRESS_MS. */
const val MINI_PRO_LONG_PRESS_MS = 1_500L

@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    lyrics: List<LyricLine>,
    coverColors: CoverColors?,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onProTrigger: () -> Unit = {},
) {
    val lyricLine = miniPlayerLyricText(lyrics, positionMs, song.name)
    var proFiredWallMs by remember { mutableLongStateOf(0L) }
    val playLabel = if (isPlaying) "暂停" else "播放"
    var swipeTotalPx by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(percent = 50)
    val dark = LocalDarkTheme.current
    val veil = if (coverColors != null) {
        miniPlayerGlassVeil(coverColors.top, coverColors.bottom, lightMode = !dark)
    } else {
        miniPlayerGlassVeil(
            com.tokimusic.desktop.ui.theme.CoverColorsFallback.top,
            com.tokimusic.desktop.ui.theme.CoverColorsFallback.bottom,
            lightMode = !dark,
        )
    }
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(shape)
            .clickable {
                if (System.currentTimeMillis() - proFiredWallMs > 600) onOpen()
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val first = awaitPointerEvent(PointerEventPass.Initial)
                        val down = first.changes.firstOrNull { it.changedToDown() } ?: continue
                        val downId = down.id
                        val downPos = down.position
                        val deadline = down.uptimeMillis + MINI_PRO_LONG_PRESS_MS
                        var lastUptime = down.uptimeMillis
                        var fired = false
                        var done = false
                        while (!done && !fired) {
                            val remaining = deadline - lastUptime
                            if (remaining <= 0) {
                                fired = true
                                proFiredWallMs = System.currentTimeMillis()
                                onProTrigger()
                                break
                            }
                            val ev = withTimeoutOrNull(remaining) {
                                awaitPointerEvent(PointerEventPass.Initial)
                            }
                            if (ev == null) {
                                fired = true
                                proFiredWallMs = System.currentTimeMillis()
                                onProTrigger()
                            } else {
                                val ch = ev.changes.firstOrNull { it.id == downId } ?: continue
                                lastUptime = ch.uptimeMillis
                                if (ch.previousPressed && !ch.pressed) {
                                    done = true
                                } else if ((ch.position - downPos).getDistance() > viewConfiguration.touchSlop) {
                                    done = true
                                }
                            }
                        }
                        while (fired && !done) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == downId } ?: continue
                            ch.consume()
                            if (ch.previousPressed && !ch.pressed) done = true
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { swipeTotalPx = 0f },
                    onHorizontalDrag = { _, dragAmount -> swipeTotalPx += dragAmount },
                    onDragEnd = {
                        val thresholdPx = 72.dp.toPx()
                        when {
                            swipeTotalPx <= -thresholdPx -> onNext()
                            swipeTotalPx >= thresholdPx -> onPrevious()
                        }
                        swipeTotalPx = 0f
                    },
                    onDragCancel = { swipeTotalPx = 0f },
                )
            },
    ) {
        MiniPlayerGlassBackdrop(shape = shape, veil = veil, modifier = Modifier.matchParentSize())
        Column {
            Row(
                Modifier.padding(start = 9.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
            ) {
                AsyncCover(
                    song.picUrl,
                    Modifier.size(50.dp).offset(x = 4.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.weight(1f)) {
                    TokiText(
                        lyricLine,
                        Modifier.basicMarquee(),
                        fontFamily = fontFamilyForText(lyricLine),
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TokiText(
                        "${song.name} · ${song.artistText}",
                        fontFamily = fontFamilyForText(song.artistText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD9D9D9),
                    )
                }
                TokiLongPressLabel(playLabel) {
                    val playInteraction = remember { MutableInteractionSource() }
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(percent = 50))
                            .clickable(interactionSource = playInteraction, indication = null) { onToggle() }
                            .pressRebound(playInteraction),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.8f)) togetherWith
                                    (fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.8f))
                            },
                            label = "miniPlayIcon",
                        ) { playing ->
                            Icon(
                                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = playLabel,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                }
            }
            LinearProgressIndicator(
                progress = { if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().padding(start = 38.dp, end = 38.dp).height(2.dp),
                color = coverColors?.onCoverText() ?: ProgressIndicatorDefaults.linearColor,
                trackColor = coverColors?.onCoverText()?.copy(alpha = 0.3f) ?: ProgressIndicatorDefaults.linearTrackColor,
            )
        }
    }
}
