package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.LocalDarkTheme
import com.tokimusic.desktop.ui.theme.MiniPlayerGlassBackdrop
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.moreSheetGlassFallback
import com.tokimusic.desktop.ui.theme.moreSheetGlassVeil
import kotlin.math.roundToInt

/** 「更多」面板停靠宽（Android MoreSheetDockedWidthDp）：Pad 右下停靠面板的列宽。 */
const val MoreSheetDockedWidthDp = 420

/** 歌词时序偏移的显示值（Android formatTimingOffset 逐字移植，纯函数）：
 *  0 显示 "0ms"，其余带正负号。 */
fun formatTimingOffset(offsetMs: Int): String =
    if (offsetMs == 0) "0ms" else "${if (offsetMs > 0) "+" else ""}$offsetMs" + "ms"

/**
 * 播放器「更多」面板（Android ui/player/PlayerScreen.kt 的 MoreSheet /
 * MoreSheetDocked / MoreSheetPanelContent 逐值移植，0141 节点 4），在
 * 壳根层渲染（Android 0132 第 12 条同口径）：
 * - Pad：应用内全屏层——0.32 黑 scrim（点按关闭）+ 右下停靠面板
 *   （宽 420dp、距右/底 24dp、四角 28dp、moreSheetGlassVeil 玻璃）。
 * - 紧凑形态：ModalBottomSheet（顶 28dp 圆角、skipPartiallyExpanded、
 *   无自带拖柄、容器透明），内容装在同款玻璃 Box 里。
 * 桌面玻璃口径（0141 差异清单第 1 条）：停靠面板与 MiniPlayer Pro
 * 同款 MiniPlayerGlassBackdrop（veil 合成）；底部弹窗用
 * moreSheetGlassFallback 定色（Android 动画期间的回退色，同一配方）。
 * 进出动画按差异清单第 5 条以即时显隐替代 motionScheme。
 * [castActive] 桌面恒 false（无投放设施，见差异清单）。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MoreSheet(
    state: AppState,
    song: Song,
    coverColors: CoverColors,
    castActive: Boolean,
    onPlayNext: () -> Unit,
    onCast: () -> Unit,
    onDismiss: () -> Unit,
    docked: Boolean = false,
) {
    val lightMode = !LocalDarkTheme.current
    if (docked) {
        val veil = moreSheetGlassVeil(coverColors.top, coverColors.bottom, lightMode = lightMode)
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            )
            Box(
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 24.dp)
                    .width(MoreSheetDockedWidthDp.dp)
                    .clip(RoundedCornerShape(28.dp)),
            ) {
                MiniPlayerGlassBackdrop(
                    shape = RoundedCornerShape(28.dp),
                    veil = veil,
                    modifier = Modifier.matchParentSize(),
                )
                MoreSheetPanelContent(state, song, castActive, onPlayNext, onCast)
            }
        }
        return
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        shape = sheetShape,
        dragHandle = null,
    ) {
        Box(
            Modifier.fillMaxWidth().clip(sheetShape)
                .background(moreSheetGlassFallback(coverColors.top, coverColors.bottom, lightMode)),
        ) {
            MoreSheetPanelContent(state, song, castActive, onPlayNext, onCast)
        }
    }
}

/**
 * 「更多」面板内容（Android MoreSheetPanelContent，两种形态共用一份）：
 * 拖柄 + 头部（封面 56 圆角 16 + 歌名 + 「歌手 · 专辑 · 时长」行）+
 * 操作组（Single 卡内两格：投放 / 下一首播放，中间 1dp×32dp 分隔）+
 * 歌词设定组（翻译 / 罗马音 / 逐字高亮 / 歌词模糊四开关 + 逐字时序行）。
 * 开关与滑杆直接写 AppState 的持久化状态（与设置页歌词组同一批存储
 * 值，改完立即生效——本节点把卡拉OK / 距离模糊 / 时移三参数的写入点
 * 接在这里）。头部行首的源图标桌面未移植（无来源字段与品牌图标资源，
 * 与 Home 新歌行同口径，见 0141 差异清单第 8 条）。
 */
@Composable
private fun MoreSheetPanelContent(
    state: AppState,
    song: Song,
    castActive: Boolean,
    onPlayNext: () -> Unit,
    onCast: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
        // 封面的上边距与左边距对齐（0126 第 6 项）：左边距 = 本列 24dp；
        // 上边距 = 拖柄区 16（上）+ 4（柄高）+ 4（下）= 24dp。
        Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(32.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp)))
        }
        // 右侧信息列顶端与封面顶端对齐（0124 第 6 项口径）。
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncCover(song.picUrl, Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f)) {
                TokiText(song.name, fontFamily = fontFamilyForText(song.name), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // 0128 第 4 条：文本 =「歌手 · 专辑 · 时长」；专辑为空整段
                // 省略，时长为 0 时省略（发行日期已自本行移除）。
                TokiText(
                    listOf(
                        song.artistText,
                        song.albumName,
                        if (song.durationMs > 0) formatDuration(song.durationMs) else "",
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = fontFamilyForText(song.artistText),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // 操作组（0126 第 4 项）：一张 Single 卡内两格 + 中间细分隔线，
        // 格高 64dp（行高标准）。喜欢不在此面板（走播放器星标）。
        Spacer(Modifier.height(12.dp))
        MoreSheetCard(SegmentPosition.Single) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MoreSheetActionCell(
                    if (castActive) Icons.Rounded.Cast else Icons.Outlined.Cast, "投放", onCast,
                    Modifier.weight(1f),
                )
                Box(
                    Modifier.width(1.dp).height(32.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)),
                )
                MoreSheetActionCell(
                    Icons.Rounded.PlaylistAdd, "下一首播放", onPlayNext,
                    Modifier.weight(1f).padding(start = 16.dp),
                )
            }
        }
        // 歌词设定组：四个开关 + 逐字时序（行 + 滑杆 + 说明同属末项）。
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MoreSheetCard(SegmentPosition.First, onClick = { state.showTranslation = !state.showTranslation }) {
                MoreSheetSwitchRow(Icons.Rounded.Translate, "翻译", state.showTranslation) { state.showTranslation = it }
            }
            MoreSheetCard(SegmentPosition.Middle, onClick = { state.showRomaji = !state.showRomaji }) {
                MoreSheetSwitchRow(Icons.Rounded.TextFields, "罗马音", state.showRomaji) { state.showRomaji = it }
            }
            MoreSheetCard(SegmentPosition.Middle, onClick = { state.karaokeHighlight = !state.karaokeHighlight }) {
                MoreSheetSwitchRow(Icons.Rounded.Highlight, "逐字高亮", state.karaokeHighlight) { state.karaokeHighlight = it }
            }
            MoreSheetCard(SegmentPosition.Middle, onClick = { state.lyricDistanceBlur = !state.lyricDistanceBlur }) {
                // 关时只关距离模糊，淡化与动画不受影响（接线在 LyricsView）。
                MoreSheetSwitchRow(Icons.Rounded.BlurOn, "歌词模糊", state.lyricDistanceBlur) { state.lyricDistanceBlur = it }
            }
            MoreSheetCard(SegmentPosition.Last) {
                // 逐字时序保持独立整行（0126 第 5 项），行高 64dp。
                Row(
                    Modifier.fillMaxWidth().height(64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(24.dp))
                    TokiText("逐字时序", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TokiText(
                        formatTimingOffset(state.lyricTimingOffsetMs),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Slider(
                    value = state.lyricTimingOffsetMs.toFloat(),
                    onValueChange = { state.lyricTimingOffsetMs = ((it / 50f).roundToInt() * 50).coerceIn(-500, 500) },
                    valueRange = -500f..500f,
                    steps = 19,
                    modifier = Modifier.fillMaxWidth(),
                )
                TokiText(
                    "正值让逐字高亮延后、负值提前；0 为跟随原时间轴。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
            }
        }
    }
}

/**
 * 「更多」面板的分组卡（Android MoreSheetCard）：与「我的」页同组件
 * TokiSettingsCard，只是底色用半透明 surfaceContainer 压在主题色玻璃
 * 上、横向边距 0（面板列已留 24dp）。
 */
@Composable
private fun MoreSheetCard(
    position: SegmentPosition,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    TokiSettingsCard(
        position = position,
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
        horizontalMargin = 0.dp,
        content = content,
    )
}

/** 「更多」面板两列动作格：64dp 高、24dp 图标、titleMedium；整格可点。 */
@Composable
private fun MoreSheetActionCell(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(64.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        TokiText(label, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * 「更多」面板开关行：64dp 高、24dp 图标、titleMedium + 行尾 Switch。
 * 整行点按由卡片层（MoreSheetCard 的 onClick）承担（0128 第 17 条），
 * 行本身不挂 clickable；点 Switch 走它自己的 onCheckedChange。
 */
@Composable
private fun MoreSheetSwitchRow(icon: ImageVector, label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        TokiText(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
