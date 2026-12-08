package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.player.DetailPlayButtonState
import com.tokimusic.desktop.player.PlayMode
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.detailGradientColorAt
import com.tokimusic.desktop.ui.theme.fontFamilyForText

/**
 * Detail-page scaffold, ported from Android ui/components/DetailScaffold.kt
 * + ui/components/HeaderScroll.kt (0141 detail batch). One scaffold shared
 * by the playlist detail and (later) the artist page: cover-gradient page
 * background, collapsing cover (phone) or fixed cover column (Pad), title
 * block, bottom fade, and the floating-title / floating-header linkages.
 * Values are Android's; the per-page differences stay parameters.
 */

/** 折叠封面占视口的比例（Android 第五轮第 9 项：1/3）。 */
const val COLLAPSING_COVER_FRACTION = 1f / 3f

/**
 * 折叠封面本体（Android CollapsingCover）：满宽、固定高度、图片裁剪铺满；
 * 下缘向页面背景渐隐融合——淡出集中在封面下部约 45%（上部保持原样），
 * 终点色 [fadeTo] 是整页渐变在封面底边高度处的真实颜色，不留硬分割线。
 */
@Composable
fun CollapsingCover(coverUrl: String, name: String, height: Dp, fadeTo: Color) {
    Box(Modifier.fillMaxWidth().height(height)) {
        AsyncCover(coverUrl, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1f to fadeTo,
                    ),
                ),
            ),
        )
    }
}

/** 封面作为 LazyColumn 第 0 项（Android collapsingCoverItem）。 */
fun LazyListScope.collapsingCoverItem(coverUrl: String, name: String, height: Dp, fadeTo: Color) {
    item {
        CollapsingCover(coverUrl, name, height, fadeTo)
    }
}

/**
 * 折叠封面页的悬浮标题触发条件（Android isTitleScrolledOut）：标题行
 * （第 1 项，封面之后）完全滑出可视区后。
 */
fun LazyListState.isTitleScrolledOut(): Boolean = firstVisibleItemIndex > 1

@Composable
fun DetailScaffold(
    coverUrl: String,
    coverName: String,
    coverColors: CoverColors,
    gradientBottom: Color,
    bottomFadeTo: Color,
    bottomFadeHeight: Dp,
    bottomPadding: Dp,
    onHeaderVisible: (Boolean) -> Unit,
    loadError: Boolean,
    errorContent: @Composable () -> Unit,
    titleBlock: @Composable ColumnScope.(titleFraction: Float) -> Unit,
    listContent: LazyListScope.() -> Unit,
    // Android 0130 第 3 条：Pad 布局——左列固定放封面 + 标题块，右列放
    // 歌曲列表独立滚动；手机（false）走单列折叠封面。
    pad: Boolean = false,
    // Android 0132 第 3 条：Pad 两列权重可调——普通详情 4:6；三栏主从
    // （外层已占主栏）时传 3:5。
    padInfoWeight: Float = 4f,
    padListWeight: Float = 6f,
    // Android 0132 第 3 条 a：Pad 列表顶部内边距（列表第一行从悬浮顶栏
    // 下方开始）；调用方传顶栏高。
    padListTopPadding: Dp = 0.dp,
    // Android 0132 第 3 条 b：Pad 信息列顶部可选动作位（主栏收起时放
    // 「展开主栏」钮）；null 不渲染，手机不渲染。
    padInfoTopAction: (@Composable () -> Unit)? = null,
    // Android 0136 第 7 条：列表首项的悬浮替身——列表滚过首项后，同一
    // 内容以悬浮层形式钉在列表区顶部，位置由 floatingHeaderTopPadding
    // 给（= 它在流内时的停靠位置）。null 时整个机制不启用（歌单页不传）。
    floatingHeader: (@Composable () -> Unit)? = null,
    floatingHeaderTopPadding: Dp = 0.dp,
) {
    val listState = rememberLazyListState()
    // Pad 下标题常驻左列、永不滚出，悬浮标题不触发。
    val showFloatingTitle by remember { derivedStateOf { !pad && listState.isTitleScrolledOut() } }
    // Android 0136 第 7 条：悬浮替身的出没判据（纯函数 floatingHeader
    // Visible）——首个可见项下标越过首项下标才显示。
    val showFloatingHeader by remember {
        derivedStateOf {
            floatingHeader != null && LayoutMath.floatingHeaderVisible(
                listState.firstVisibleItemIndex,
                LayoutMath.detailFloatingHeaderIndex(pad),
            )
        }
    }
    LaunchedEffect(showFloatingTitle) { onHeaderVisible(showFloatingTitle) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(coverColors.top, coverColors.bottom, gradientBottom)),
        ),
    ) {
        val coverHeight = maxHeight * COLLAPSING_COVER_FRACTION
        // Android 0132 第 14 条 (3)：Pad 信息栏封面高 = 板块高一半、标题
        // 取色位置随之移到一半处。
        val padCoverHeight = maxHeight * 0.5f
        val padTitleFraction = (maxHeight * 0.5f + 82.dp) / maxHeight
        // Android 本轮第 10 条：封面下缘淡出终点 = 整页渐变在封面底边
        // 高度（COLLAPSING_COVER_FRACTION）处的真实颜色，两页统一。
        val coverFadeTo = detailGradientColorAt(
            coverColors.top, coverColors.bottom, gradientBottom, COLLAPSING_COVER_FRACTION,
        )
        // 标题块中心约在封面底边下方 82dp 处，标题取色按该高度的渐变色算。
        val titleFraction = (coverHeight + 82.dp) / maxHeight
        if (loadError) {
            // 错误态版式按页不同（各页原样传入），脚手架不统一。
            errorContent()
        } else if (pad) {
            // Android 0130 第 3 条：Pad 分栏——封面从列表第 0 项搬进左列
            // 固定区（不滚动）；标题块在封面下方同列固定；右列是歌曲
            // 列表，独立滚动，底部淡出保留。整页渐变背景不变。
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(padInfoWeight).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize()) {
                        // Android 0132 第 14 条 (3)：Pad 信息栏封面高 =
                        // 板块高的一半（padCoverHeight）；淡出色与标题
                        // 取色位置按 0.5 处算。
                        val padCoverFadeTo = detailGradientColorAt(
                            coverColors.top, coverColors.bottom, gradientBottom, 0.5f,
                        )
                        CollapsingCover(coverUrl, coverName, padCoverHeight, padCoverFadeTo)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                            titleBlock(padTitleFraction)
                        }
                    }
                    if (padInfoTopAction != null) {
                        Box(Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 8.dp)) { padInfoTopAction() }
                    }
                }
                Box(Modifier.weight(padListWeight).fillMaxHeight()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = padListTopPadding, bottom = bottomPadding),
                        content = listContent,
                    )
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomFadeHeight)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, bottomFadeTo))),
                    )
                    // Android 0136 第 7 条：悬浮替身钉在右列顶部，top 取
                    // 流内首项的停靠位置，滚过首项后原地停住不滚走。
                    if (showFloatingHeader && floatingHeader != null) {
                        Box(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(top = floatingHeaderTopPadding)) {
                            floatingHeader()
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding),
                ) {
                    collapsingCoverItem(coverUrl, coverName, coverHeight, coverFadeTo)
                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                            titleBlock(titleFraction)
                        }
                    }
                    listContent()
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomFadeHeight)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, bottomFadeTo))),
                )
                // Android 0136 第 7 条：手机悬浮替身钉在整页顶部、悬浮
                // 标题栏下方（top 由调用方按顶栏高传）。
                if (showFloatingHeader && floatingHeader != null) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = floatingHeaderTopPadding)) {
                        floatingHeader()
                    }
                }
            }
        }
    }
}

/** 详情页标题（Android DetailTitle，两页共用）：headlineMedium 加粗、单行省略。 */
@Composable
fun DetailTitle(text: String, color: Color) {
    TokiText(
        text, fontFamily = fontFamilyForText(text),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 详情页歌曲行（Android DetailSongRow，两页共用）：分段圆角（大 20dp /
 * 小 8dp）+ 统一行底色 + 行上下 4dp、页边 16dp；内部是共用的 [SongRow]。
 * 桌面 SongRow 无 dimmed 概念（单源、无源开关门控，见 0141 NOTES），
 * 故 Android 的 dimmed/dimmedLabel 两参数未移植。
 */
@Composable
fun DetailSongRow(
    song: Song,
    index: Int,
    size: Int,
    rowBackground: Color,
    onOpenArtist: (Long) -> Unit,
    onLongPress: ((Song) -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(segmentedCorners(positionOf(index, size), 20.dp, small = 8.dp))
            .background(rowBackground),
    ) {
        SongRow(
            song, index,
            onOpenArtist = onOpenArtist,
            horizontalPadding = 16.dp,
            onLongPress = onLongPress,
        ) { onClick() }
    }
}

/**
 * 详情页播放控制组（Android DetailPlayControls，0.1.18 第 21 项 b）：
 * 白色大播放 pill（左）+ 顺序/随机单按钮（右，点按在顺序/随机间切换，
 * 只切模式不开始播放）。点播放 pill 按当前模式播全部歌曲（调用方决定）。
 * Android 的下载钮（0128 第 14 条）保留参数位：桌面无整单下载数据层，
 * 调用方传 null 不渲染（数据层差异，见 0141 NOTES）。
 */
@Composable
fun DetailPlayControls(
    playMode: PlayMode,
    modeButtonBg: Color,
    modeIconTint: Color,
    onPlayAll: () -> Unit,
    onToggleMode: () -> Unit,
    // 0.1.21：大播放钮跟随播放状态（队列正是本页时显示暂停/继续）。
    buttonState: DetailPlayButtonState = DetailPlayButtonState.Play,
    onDownload: (() -> Unit)? = null,
    downloadIcon: ImageVector = Icons.Rounded.Download,
    downloadInProgress: Boolean = false,
) {
    val modeInteraction = remember { MutableInteractionSource() }
    val downloadInteraction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            // 0.1.21 第 7 项：播放钮走 inverseSurface 对（深色 = 白底黑标；
            // 浅色 = 墨底白标）。
            Modifier.height(56.dp).clip(RoundedCornerShape(percent = 50)).background(MaterialTheme.colorScheme.inverseSurface)
                .clickable { onPlayAll() }
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (buttonState == DetailPlayButtonState.Pause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                when (buttonState) {
                    DetailPlayButtonState.Pause -> "暂停"
                    DetailPlayButtonState.Resume -> "继续播放"
                    DetailPlayButtonState.Play -> "播放全部"
                },
                tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(28.dp),
            )
        }
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(modeButtonBg)
                .clickable(interactionSource = modeInteraction, indication = ripple()) { onToggleMode() }
                .pressRebound(modeInteraction),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when (playMode) {
                    PlayMode.Sequential -> Icons.Rounded.FormatListNumbered
                    PlayMode.Shuffle -> Icons.Rounded.Shuffle
                    PlayMode.RepeatAll -> Icons.Rounded.Repeat
                    PlayMode.RepeatOne -> Icons.Rounded.RepeatOne
                    PlayMode.Reverse -> Icons.Rounded.SwapVert
                },
                "切换播放模式",
                tint = modeIconTint,
                modifier = Modifier.size(24.dp),
            )
        }
        if (onDownload != null) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(modeButtonBg)
                    .clickable(interactionSource = downloadInteraction, indication = ripple(), enabled = !downloadInProgress) { onDownload() }
                    .pressRebound(downloadInteraction),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    downloadIcon,
                    "下载歌单",
                    tint = modeIconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
