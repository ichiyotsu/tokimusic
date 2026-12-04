package com.tokimusic.app.ui.components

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.app.data.model.Song
import androidx.compose.ui.res.stringResource
import com.tokimusic.app.R
import com.tokimusic.app.player.PlayMode
import com.tokimusic.app.ui.pressRebound
import com.tokimusic.app.ui.theme.CoverColors

/**
 * 0.1.18 第 18 项：歌单详情页与歌手页共用的列表/详情脚手架——两页之前
 * 各写一套几乎一样的外壳（渐变背景 + 折叠封面 + 标题块 + 错误态 +
 * 底部淡出 + 悬浮标题联动），现在只剩这一套；两页只填不同内容
 * （头图 / 标题块 / 列表槽）与各自的数据加载、导航、关注上报。
 *
 * 列表设计以歌手页为底，统一值（改前 → 改后见 NOTES 第 18 项）：
 * - 歌曲行小圆角 8dp（segmentedCorners 的 small 参数；之前两页都是 4dp）；
 * - 行上下内边距 4dp（相邻行间距 8dp）——歌手页之前 2dp（间距 4dp），
 *   本轮翻倍；歌单页之前已是 4dp，不动；
 * - 行大圆角 20dp、页边 16dp 不变；
 * - 行底色统一 coverColors.onCoverButtonBg()——歌单页之前是
 *   surfaceContainer，歌手页之前就是 onCoverButtonBg()。
 *
 * 不统一的（按页传参）：渐变末端色与底部淡出色（歌单页用封面底色、
 * 歌手页用纯黑）、标题取色（歌单页按 titleFraction、歌手页直接
 * onCoverText()）、错误态文字色（歌手页白色、歌单页主题默认）。
 * 本轮第 10 条起封面下缘淡出色不再按页传参：由脚手架按整页渐变在
 * 封面底边处的真实颜色统一计算（detailGradientColorAt），消除封面
 * 与下方内容之间的硬分割线。
 */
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
    // 本轮（0130）第 3 条：Pad 布局——左列（4）固定放封面 + 标题块，
    // 右列（6）放歌曲列表独立滚动；手机（false）走原单列折叠封面。
    pad: Boolean = false,
    // 本轮（0132）第 3 条：Pad 两列权重可调——普通详情 4:6；三栏
    // 主从（外层已占 2 份主栏）时传 3:5，合成全页 2:3:5。
    padInfoWeight: Float = 4f,
    padListWeight: Float = 6f,
    // 本轮（0132）第 3 条 a：Pad 列表顶部内边距——列表第一行必须从
    // 悬浮顶栏（含右端收藏钮）下方开始；旧实现 Pad 列表只有底部
    // 内边距，首行滑进顶栏玻璃下面被收藏钮压住。调用方传顶栏高。
    padListTopPadding: Dp = 0.dp,
    // 本轮（0132）第 3 条 b：Pad 信息列顶部可选动作位（三栏主栏
    // 收起时放「展开主栏」钮）；null 不渲染，手机不渲染。
    padInfoTopAction: (@Composable () -> Unit)? = null,
    // 本轮（0136）第 7 条：列表首项的悬浮替身——列表滚过首项后，
    // 同一内容以悬浮层形式钉在列表区顶部（Pad 在右列内、手机在
    // 整页顶部），位置由 floatingHeaderTopPadding 给（= 它在流内
    // 时的停靠位置，滚动只是把它「停住」不位移）。调用方把列表
    // 第一项的内容同时传这里一份（歌手页的歌曲/专辑 pill 行）；
    // 流内项滚出后 LazyColumn 不再组合它，不会双份同屏。null 时
    // 整个机制不启用（歌单页不传、行为不变）。
    floatingHeader: (@Composable () -> Unit)? = null,
    floatingHeaderTopPadding: Dp = 0.dp,
) {
    val listState = rememberLazyListState()
    // Pad 下标题常驻左列、永不滚出，悬浮标题不触发。
    val showFloatingTitle by remember { derivedStateOf { !pad && listState.isTitleScrolledOut() } }
    // 本轮（0136）第 7 条：悬浮替身的出没判据（纯函数 floatingHeader
    // Visible）——首个可见项下标越过首项下标（Pad 列表首项 = 0；
    // 手机列表首项在封面/标题块之后 = 2）才显示，流内项还在时不
    // 显示、避免同内容两份叠影。
    val showFloatingHeader by remember {
        derivedStateOf {
            floatingHeader != null && floatingHeaderVisible(listState.firstVisibleItemIndex, detailFloatingHeaderIndex(pad))
        }
    }
    LaunchedEffect(showFloatingTitle) { onHeaderVisible(showFloatingTitle) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(coverColors.top, coverColors.bottom, gradientBottom)),
        ),
    ) {
        val coverHeight = maxHeight * COLLAPSING_COVER_FRACTION
        // 本轮（0132）第 14 条 (3)：Pad 信息栏封面高 = 板块高一半、
        // 标题取色位置随之移到一半处（在 BoxWithConstraints 作用域
        // 先算成局部值——嵌套 Column 里直接引 maxHeight 会撞 DSL
        // 作用域限制）。
        val padCoverHeight = maxHeight * 0.5f
        val padTitleFraction = (maxHeight * 0.5f + 82.dp) / maxHeight
        // 本轮第 10 条：封面下缘淡出终点 = 整页渐变在封面底边高度
        //（COLLAPSING_COVER_FRACTION）处的真实颜色，两页统一。
        val coverFadeTo = com.tokimusic.app.ui.theme.detailGradientColorAt(
            coverColors.top, coverColors.bottom, gradientBottom, COLLAPSING_COVER_FRACTION,
        )
        // 第六轮第 3/5 项：标题块中心约在封面底边下方 82dp 处，标题取色按
        // 该高度的渐变色算（歌单页用；歌手页不用 titleFraction）。
        val titleFraction = (coverHeight + 82.dp) / maxHeight
        if (loadError) {
            // 错误态版式两页本来就不一样（歌单页 titleMedium + spacedBy、
            // 歌手页 titleLarge 加粗 + 居中 + 全宽按钮）——不在本轮统一
            // 范围内，各页原样传入。
            errorContent()
        } else if (pad) {
            // 本轮（0130）第 3 条：Pad 4:6 分栏——封面区域本身不动
            // （同高度口径 maxHeight×1/3、同下缘淡出），只是从列表
            // 第 0 项搬进左列固定区（不滚动）；标题块（歌单/歌手名、
            // 播放控制、时长统计、介绍）在封面下方同列固定；右列是
            // 歌曲列表，独立滚动，底部淡出保留。整页渐变背景不变。
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(padInfoWeight).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize()) {
                        // 本轮（0132）第 14 条 (3)：Pad 信息栏封面高 =
                        // 板块高的一半（padCoverHeight），不再用手机的
                        // 1/3 口径；淡出色与标题取色位置按 0.5 处算。
                        // 其余信息（标题块）在下半区自封面下缘起排布。
                        val padCoverFadeTo = com.tokimusic.app.ui.theme.detailGradientColorAt(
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
                    // 本轮（0136）第 7 条：悬浮替身钉在右列顶部，
                    // top 取流内首项的停靠位置（与关注钮同行居中的
                    // 那个列表顶），滚过首项后它原地停住不滚走。
                    if (showFloatingHeader && floatingHeader != null) {
                        Box(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(top = floatingHeaderTopPadding)) {
                            floatingHeader()
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                // 本轮（0124）第 1 项：自研回弹已移除，列表回到平台默认 overscroll。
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
                // 本轮（0136）第 7 条：手机悬浮替身钉在整页顶部、
                // 悬浮标题栏下方（top 由调用方按顶栏高传），与 Pad
                // 同机制；流内首项滚出后才出现。
                if (showFloatingHeader && floatingHeader != null) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = floatingHeaderTopPadding)) {
                        floatingHeader()
                    }
                }
            }
        }
    }
}

/** 详情页标题（两页共用）：headlineMedium 加粗、单行省略。 */
@Composable
fun DetailTitle(text: String, color: Color) {
    TokiText(
        text, fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(text),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 详情页歌曲行（两页共用）：分段圆角（大 20dp / 小 8dp）+ 统一行底色 +
 * 行上下 4dp、页边 16dp；内部是共用的 [SongRow]。
 */
@Composable
fun DetailSongRow(
    song: Song,
    index: Int,
    size: Int,
    rowBackground: Color,
    onOpenArtist: (Long) -> Unit,
    onLongPress: (Song) -> Unit,
    dimmed: Boolean = false,
    dimmedLabel: String? = null,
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
            dimmed = dimmed,
            dimmedLabel = dimmedLabel,
        ) { onClick() }
    }
}

/**
 * 详情页播放控制组（两页共用，0.1.18 第 21 项 b）：白色大播放 pill（左）
 * + 顺序/随机单按钮（右，0.1.14 第 7 项——点按在顺序/随机间切换，
 * nextModeAfterSingleButtonTap）。点播放 pill 按当前模式播全部歌曲
 * （调用方决定起始下标），单按钮只切换模式。
 */
@Composable
fun DetailPlayControls(
    playMode: PlayMode,
    modeButtonBg: Color,
    modeIconTint: Color,
    onPlayAll: () -> Unit,
    onToggleMode: () -> Unit,
    // 0.1.21：大播放钮跟随播放状态（队列正是本页时显示暂停/继续，
    // 图标由调用方按 detailPlayButtonState 判定后传入；点击行为也
    // 由调用方决定——Play 时起播本页，Pause/Resume 时切换播放态）。
    buttonState: com.tokimusic.app.player.DetailPlayButtonState = com.tokimusic.app.player.DetailPlayButtonState.Play,
    // 本轮（0128）第 14 条：模式钮正后方的下载钮——与模式钮同格式
    // （48dp、16dp 圆角、同底色/同 tint、纯图标无文字）。非空才
    // 渲染；图标由调用方按下载状态给（未下载 Download / 下载中
    // Downloading / 已下载 Check，与旧下载 pill 行同款视觉语言）。
    // 下载中禁用点按（与旧 pill 行的 enabled 口径一致）。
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
            // 0.1.21 第 7 项：播放钮走 inverseSurface 对（深色 = 白底黑标，
            // 与原写死值一字不变；浅色 = 墨底白标，白页上不再白钮消失）。
            Modifier.height(56.dp).clip(RoundedCornerShape(percent = 50)).background(MaterialTheme.colorScheme.inverseSurface)
                .clickable { onPlayAll() }
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (buttonState == com.tokimusic.app.player.DetailPlayButtonState.Pause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                when (buttonState) {
                    com.tokimusic.app.player.DetailPlayButtonState.Pause -> stringResource(R.string.common_pause)
                    com.tokimusic.app.player.DetailPlayButtonState.Resume -> stringResource(R.string.detail_resume)
                    com.tokimusic.app.player.DetailPlayButtonState.Play -> stringResource(R.string.common_play_all)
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
                stringResource(R.string.detail_toggle_play_mode),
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
                    stringResource(R.string.playlist_download),
                    tint = modeIconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/**
 * 歌手页 Pad 列表顶部内边距（本轮 0132 第 14 条 (1)(2)，纯函数，
 * JVM 单测覆盖）：列表第一项是「歌曲 x/x · 专辑」pill 行——它要与
 * 悬浮顶栏右端的关注钮同一行垂直居中，而歌曲行从关注钮以下开始。
 * 几何：顶栏内容行高 64dp、56dp 玻璃钮居中（钮心 = 状态栏高 + 32，
 * 钮底 = 状态栏高 + 60）；pill 高 40dp、项上下 padding 各 8dp
 * （pill 心 = 列表顶 + 28，pill 项底 = 列表顶 + 56）。传入的
 * topPadding = 状态栏高 + 64，故列表顶取 topPadding − 60 时 pill
 * 心与钮心同高，且第一行歌曲正好起于 topPadding − 4 = 钮底边。
 * 歌单页无 pill 行，列表顶直接取 topPadding（首行在钮下方 4dp）。
 */
internal fun artistPillListTopPaddingDp(topPaddingDp: Float): Float =
    maxOf(0f, topPaddingDp - 60f)

/**
 * 悬浮替身对应的列表首项下标（本轮 0136 第 7 条，纯函数口径）：
 * Pad 列表只有 listContent，首项 = 0；手机列表在 listContent 前
 * 还有封面项（0）与标题块项（1），首项 = 2。脚手架自有其项布局，
 * 下标在此定死、调用方不感知。
 */
internal fun detailFloatingHeaderIndex(pad: Boolean): Int = if (pad) 0 else 2

/** 悬浮替身出没判据（本轮 0136 第 7 条，纯函数，JVM 单测覆盖）：
 * 首个可见项越过首项（流内项已滚出组合范围）才显示悬浮替身。 */
internal fun floatingHeaderVisible(firstVisibleItemIndex: Int, headerItemIndex: Int): Boolean =
    firstVisibleItemIndex > headerItemIndex
