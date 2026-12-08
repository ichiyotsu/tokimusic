package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.LocalDarkTheme
import com.tokimusic.desktop.ui.theme.MiniPlayerGlassBackdrop
import com.tokimusic.desktop.ui.theme.moreSheetGlassVeil

/** Android MiniProDockedWidthDp (PlayerScreen.kt): the Pad docked Pro panel width. */
internal const val MiniProDockedWidthDp = 560

/**
 * MiniPlayer Pro, ported from Android PlayerScreen.kt MiniPlayerPro
 * (0127 item 12, reworked 0132 items 9/12). Long-pressing the MiniPlayer
 * for 1.5s opens this root-layer panel: full-bleed lyrics only (no
 * controls since 0132 item 9 — tapping a line seeks), over the More
 * sheet's glass recipe (MiniPlayer glass + moreSheetGlassVeil) with the
 * same 0.32 black scrim and the same self-drawn drag handle (32×4dp).
 *
 * Pad form: docked bottom-right — 560dp wide, 72% high, 24dp margins,
 * 28dp corners; inside, the right half carries the current cover blurred
 * (48dp, scaled 1.25) under a horizontal fade, lyrics occupy the left
 * half only. Phone form: top half-height panel, bottom corners 28dp,
 * lyrics full-bleed. Closing: scrim tap (Android also has the system
 * back handler; the desktop shell closes it on page changes instead).
 * With no current song the panel closes itself.
 */
@Composable
fun MiniPlayerPro(
    state: AppState,
    coverColors: CoverColors,
    onClose: () -> Unit,
    pad: Boolean = false,
) {
    val engine = state.engine
    val song = engine.current
    if (song == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val lyrics = state.lyrics
    // 底部淡出端色按歌词区底边的真实渐变位置取（miniProBottomFadeFraction）；
    // 布局量到之前 fraction 回退 1f，首帧即接近正确值。
    val density = LocalDensity.current
    var panelHeightPx by remember { mutableIntStateOf(0) }
    val bottomFadeColor = coverColors.colorAt(
        LayoutMath.miniProBottomFadeFraction(panelHeightPx, with(density) { 24.dp.toPx() }),
    )
    Box(Modifier.fillMaxSize()) {
        // 0132 第 12 条：遮罩 = 「更多」页同款 0.32 黑；点按关闭。
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        )
        // 歌词内容：手机整幅、Pad 左半幅共用一份参数。
        val proLyrics: @Composable () -> Unit = {
            LyricsView(
                lines = lyrics,
                positionProvider = { engine.positionMs },
                modifier = Modifier.fillMaxSize(),
                showTranslation = state.showTranslation,
                showRomaji = state.showRomaji,
                karaokeHighlight = state.karaokeHighlight,
                distanceBlurEnabled = state.lyricDistanceBlur,
                timingOffsetMs = state.lyricTimingOffsetMs,
                isPlaying = engine.playing,
                coverColors = coverColors,
                bottomFadeColor = bottomFadeColor,
                onSeek = { engine.seekTo(it) },
            )
        }
        // 面板底 = 「更多」页同款玻璃（moreSheetGlassVeil 按封面取色 +
        // 深浅模式），桌面按 0141 玻璃口径合成到页面色（见 Glass.kt）。
        val dark = LocalDarkTheme.current
        val proVeil = moreSheetGlassVeil(coverColors.top, coverColors.bottom, lightMode = !dark)
        // 拖柄 + 歌词的组合（两种形态共用）：拖柄规格与「更多」页一致
        // （32×4dp、onSurfaceVariant 40%、柄区上 16 下 4）。
        val proContent: @Composable () -> Unit = {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(32.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp)))
                }
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    if (pad) {
                        Row(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxHeight()) { proLyrics() }
                            Spacer(Modifier.weight(1f))
                        }
                    } else {
                        proLyrics()
                    }
                }
            }
        }
        if (pad) {
            // 0132 第 12 条 (2)：Pad 右下停靠面板（宽 560dp、高 72%）；
            // 第 9 条的模糊封面右半幅层保留在面板内（玻璃之上、歌词之下）。
            Box(
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 24.dp)
                    .width(MiniProDockedWidthDp.dp).fillMaxHeight(0.72f)
                    .clip(RoundedCornerShape(28.dp))
                    .onSizeChanged { panelHeightPx = it.height },
            ) {
                MiniPlayerGlassBackdrop(
                    shape = RoundedCornerShape(28.dp),
                    veil = proVeil,
                    modifier = Modifier.matchParentSize(),
                )
                // 0132 第 9 条 (2)：右半幅模糊封面背景层——封面大半径
                // 模糊、放大 1.25 藏模糊边缘；左缘叠一层从面板底色到
                // 透明的横向渐隐，与左半幅衔接，不留硬边。
                Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.5f).fillMaxHeight()) {
                    AsyncCover(
                        song.picUrl,
                        Modifier.fillMaxSize().scale(1.25f).blur(48.dp),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(
                                listOf(coverColors.bottom, coverColors.bottom.copy(alpha = 0.45f), Color.Transparent),
                            ),
                        ),
                    )
                }
                proContent()
            }
        } else {
            // 手机：顶部半屏面板（0128 形态），同款玻璃底 + 拖柄。
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(0.5f).align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .onSizeChanged { panelHeightPx = it.height },
            ) {
                MiniPlayerGlassBackdrop(
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    veil = proVeil,
                    modifier = Modifier.matchParentSize(),
                )
                proContent()
            }
        }
    }
}
