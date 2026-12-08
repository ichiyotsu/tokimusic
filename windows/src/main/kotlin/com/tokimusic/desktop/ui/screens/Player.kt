package com.tokimusic.desktop.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.player.PlayMode
import com.tokimusic.desktop.player.QueueRowState
import com.tokimusic.desktop.player.nextModeAfterTap
import com.tokimusic.desktop.player.queueModeSegment
import com.tokimusic.desktop.player.queueRowState
import com.tokimusic.desktop.ui.components.AsyncCover
import com.tokimusic.desktop.ui.components.LyricsView
import com.tokimusic.desktop.ui.components.TokiLongPressLabel
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.fadingEdges
import com.tokimusic.desktop.ui.components.pressRebound
import com.tokimusic.desktop.ui.components.pressScale
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.TokiPlayKey
import com.tokimusic.desktop.ui.theme.TokiPlayKeyIcon
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Full-screen player, ported from Android ui/player/PlayerScreen.kt (0141
 * player batch). The top area flips between three views — Cover / Lyrics /
 * Queue; the control cluster below is shared. Background is the cover-color
 * gradient (not blurred artwork); all text and button colours follow the
 * cover colours.
 *
 * Pad form (0130 item 4 + 0132 item 5 + 0136 item 5): left column width =
 * padPlayerLeftWidthDp (5:5, 376 floor), cover = padPlayerCoverWidthDp
 * (inner width × 0.80, 328 floor), the control cluster sits in a container
 * exactly the cover's width, cover + cluster centred vertically in the
 * left half; the right pane holds the lyrics (or the queue). Immersive
 * lyrics collapse the left column away.
 *
 * Desktop adaptations (0141 NOTES): Android's motionScheme specs become
 * spring(0.75/400) spatial / tween(200) effects equivalents; the volume
 * button (an Android system-panel shortcut) is omitted — no desktop
 * equivalent and the engine has no volume API; the lyrics settings
 * (translation/romaji/karaoke/distance blur/offset) read the real
 * settings store since 0141 node 3 (DesktopApiSettings keys, written by
 * the Mine lyrics section; karaoke/blur/offset writers landed with the
 * More panel in 0141 node 4); the More panel renders at the shell root
 * layer since node 4 (onShowMore is its wiring point, as in 0141 node 1
 * for the search button).
 */

/** 播放器上半区三视图（0.1.12 播放器升级）：封面 / 歌词 / 队列。 */
private enum class PlayerView { Cover, Lyrics, Queue }

@Composable
fun PlayerScreen(state: AppState, onShowMore: () -> Unit = {}) {
    @Suppress("UNUSED_EXPRESSION") state.playerTick // re-read engine fields when the tick changes
    val engine = state.engine
    val song = engine.current
    val playMode = state.playMode
    val lyrics = state.lyrics
    var pos by remember { mutableLongStateOf(0L) }
    // 0.1.12：上半区三视图（封面 / 歌词 / 队列）；歌词视图 / 队列 / 沉浸态
    // 可保存（第六轮第 29 项）。
    var playerView by rememberSaveable { mutableStateOf(PlayerView.Cover) }
    // 第五轮第 17 项：沉浸式歌词——隐藏整个控制区、仅留歌词（双击进）。
    var immersiveLyrics by rememberSaveable { mutableStateOf(false) }
    // 0.1.13 第 3 项（发热）：暂停时把 200ms 轮询降到 1000ms。
    LaunchedEffect(Unit) {
        while (true) {
            pos = engine.positionMs
            delay(if (engine.playing) 200 else 1000)
        }
    }
    val coverColors = rememberCoverColors(song?.picUrl ?: "")
    if (song == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            TokiText("暂无正在播放的歌曲", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        return
    }
    // 切歌时沉浸式复位（视图不复位——第 21 项用户确认“切歌不用复位”）。
    LaunchedEffect(engine.index) { immersiveLyrics = false }
    // 切回封面视图时沉浸式同步复位。
    LaunchedEffect(playerView) { if (playerView != PlayerView.Lyrics) immersiveLyrics = false }
    val playLabel = if (engine.playing) "暂停" else "播放"
    val liked = song.id in state.likedSongIds
    // 背景是封面取色的暖渐变；文字与按钮底色全部跟随封面取色（第 12 项）。
    val onCover = coverColors.onCoverText()
    val onCoverDim = coverColors.onCoverTextDim()
    val buttonBg = coverColors.onCoverButtonBg()
    // 第五轮第 20(a) 项：封面圆角随视图切换插值（大封面 20dp ↔ 迷你 12dp）。
    val coverCorner by animateDpAsState(
        targetValue = if (playerView == PlayerView.Lyrics) 12.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
        label = "coverCorner",
    )
    // 歌词区底部淡出端色：量出面板高与歌词区高，取该位置的真实渐变色
    // （直接用 coverColors.bottom 会比身后背景深一截，露黑条）。
    // 布局量到之前先按 0.6 估算，首帧就接近正确值。
    val density = LocalDensity.current
    var panelHeightPx by remember { mutableIntStateOf(0) }
    var lyricsBottomFraction by remember { mutableStateOf(0.6f) }
    val bottomFadeColor = coverColors.colorAt(lyricsBottomFraction)
    // 第 11 项：点空白区域返回。根布局接点击；封面/歌词区与控制区各放
    // 一个无操作点击屏蔽，点它们不返回。
    val blankBack = remember { MutableInteractionSource() }
    // 第六轮第 36 项 + 0128 第 2 条：播放器页歌手名可点进歌手页。桌面
    // 单源（网易云）：歌手 id 有效（>0）才进页，其余不接（Android 对
    // YT/本地歌走 Unsupported 提示，桌面无对应歌手页空间）。
    val openPlayerArtist: (Long) -> Unit = { artistId ->
        if (artistId > 0) state.openArtist(artistId)
    }
    // 本轮（0130）第 4 条：歌词 / 队列两个 pane 抽成组合 lambda——手机版
    // 在上半区 AnimatedContent 里按 playerView 切换，Pad 版常驻右列
    // （队列时切队列），内容与手势只有一份实现。单击动作两端不同
    // （手机回封面视图、Pad 只退沉浸），由调用方以 onTapAction 传入；
    // 双击进/出沉浸两端一致，在 lambda 内处理。
    val lyricsPane: @Composable (pad: Boolean, onTapAction: () -> Unit) -> Unit = { pad, onTapAction ->
        // 第五轮第 22 项：歌词区空白手势——单击动作见上；沉浸式下单击
        // 逐级退回普通歌词视图。行点击与“回到当前行”按钮是子级，优先
        // 消费点击；滚动手势不被 detectTapGestures 消费。固有代价：
        // onTap 要等约 300ms 双击超时确认，单击体感约慢半秒（Android
        // 同款代价，退路见 Android 注释）。
        Box(
            Modifier.fillMaxSize()
                .pointerInput(immersiveLyrics) {
                    detectTapGestures(
                        onTap = { onTapAction() },
                        onDoubleTap = { immersiveLyrics = !immersiveLyrics },
                    )
                },
        ) {
            LyricsView(
                lines = lyrics,
                positionProvider = { engine.positionMs },
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                showTranslation = state.showTranslation,
                showRomaji = state.showRomaji,
                karaokeHighlight = state.karaokeHighlight,
                distanceBlurEnabled = state.lyricDistanceBlur,
                timingOffsetMs = state.lyricTimingOffsetMs,
                isPlaying = engine.playing,
                coverColors = coverColors,
                // 第五轮第 17 项：沉浸式下歌词区撑满，“回到当前行”
                // 按钮一并弹到最底（LyricsView 内按 immersive 调整）。
                immersive = immersiveLyrics,
                // 0132 第 5 条：Pad 时按钮底距钉 24dp，与右距（歌词区
                // 横向边距 24dp + 按钮 end 0dp）相等。
                focusButtonBottom = if (pad) 24.dp else null,
                // 第三轮第 8 项：切页时行 stagger 入场。
                animateEntrance = true,
                // 底部淡出端色取歌词区底部位置的真实背景色（黑条修复）。
                bottomFadeColor = bottomFadeColor,
                // 第五轮第 6 项：点歌词行跳到该行开头；暂停时只跳转。
                onSeek = { engine.seekTo(it) },
            )
        }
    }
    val queuePane: @Composable () -> Unit = {
        QueueView(
            queue = engine.queue,
            currentIndex = engine.index,
            isPlaying = engine.playing,
            sourceName = state.queueSourceName,
            playMode = playMode,
            onModeTap = { state.playMode = nextModeAfterTap(playMode, it) },
            coverColors = coverColors,
            onJump = { engine.playAt(it) },
            onLongPressSong = { state.openSongActions(it) },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Captured here: layout scopes are DSL-marked, so maxWidth is not
        // implicitly reachable from inside the nested content lambdas.
        val windowWidth = maxWidth
        val pad = LayoutMath.isPadLayout(maxWidth.value)
        // Pad 歌词焦点钮的底距需要知道形态：lyricsPane 在 BoxWithConstraints
        // 外组装，这里把形态经捕获变量喂进去（重组时更新）。
        Box(
            Modifier.fillMaxSize()
                .clickable(interactionSource = blankBack, indication = null) { state.closePlayer() },
        ) {
            Box(Modifier.fillMaxSize().background(coverColors.toBrush()).onSizeChanged { panelHeightPx = it.height })
            if (pad) {
                // 本轮（0130）第 4 条：Pad 分栏——左列封面 + 控制簇（固定），
                // 右列歌词（队列视图时切队列）。0132 第 5 条：比例 5:5
                // （padPlayerLeftWidthDp）；封面 + 控制簇整体在左半区垂直
                // 居中；沉浸歌词时左列横向收起、歌词占满整行。
                val padLeftWidth = LayoutMath.padPlayerLeftWidthDp(windowWidth.value).dp
                Row(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    AnimatedVisibility(
                        visible = !immersiveLyrics,
                        enter = fadeIn(tween(200)) + expandHorizontally(spring(dampingRatio = 0.75f, stiffness = 400f)),
                        exit = fadeOut(tween(200)) + shrinkHorizontally(spring(dampingRatio = 0.75f, stiffness = 400f)),
                        modifier = Modifier.width(padLeftWidth).fillMaxHeight(),
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // 0136 第 5 条：封面边长取一次，控制簇套同宽
                            // 容器——进度条与按钮行的左右缘与封面严丝对齐。
                            val padCoverWidth = LayoutMath.padPlayerCoverWidthDp(padLeftWidth.value - 48f).dp
                            PlayerCoverArt(
                                song, coverCorner,
                                onClick = { playerView = PlayerView.Lyrics },
                                modifier = Modifier.size(padCoverWidth),
                            )
                            Spacer(Modifier.height(16.dp))
                            Box(Modifier.width(padCoverWidth)) {
                                PlayerControlCluster(
                                    state = state,
                                    song = song,
                                    liked = liked,
                                    playLabel = playLabel,
                                    onCover = onCover,
                                    onCoverDim = onCoverDim,
                                    buttonBg = buttonBg,
                                    playerView = playerView,
                                    onPlayerViewChange = { playerView = it },
                                    openPlayerArtist = openPlayerArtist,
                                    onShowMore = onShowMore,
                                    pos = pos,
                                    onSeekCommitted = { pos = it },
                                )
                            }
                        }
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .onSizeChanged {
                                if (panelHeightPx > 0 && it.height > 0) {
                                    lyricsBottomFraction =
                                        ((with(density) { 8.dp.toPx() } + it.height) / panelHeightPx).coerceIn(0f, 1f)
                                }
                            },
                    ) {
                        if (playerView == PlayerView.Queue) {
                            queuePane()
                        } else {
                            // Pad 无封面视图可回：单击只退沉浸，双击进/出
                            // 沉浸在 lyricsPane 内处理。
                            lyricsPane(true) { if (immersiveLyrics) immersiveLyrics = false }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    Box(
                        Modifier.weight(1f).fillMaxWidth()
                            // 0.1.12：左右滑动只切封面视图 ↔ 歌词视图（队列
                            // 视图不参与滑动，由底部三钮进出）。只认横滑；
                            // 点按仍走点击。滑动只做切换触发，不跟手。
                            .pointerInput(playerView) {
                                var totalX = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalX = 0f },
                                    onHorizontalDrag = { _, dragAmount -> totalX += dragAmount },
                                    onDragEnd = {
                                        val threshold = with(density) { 60.dp.toPx() }
                                        if (totalX < -threshold && playerView == PlayerView.Cover) playerView = PlayerView.Lyrics
                                        else if (totalX > threshold && playerView == PlayerView.Lyrics) playerView = PlayerView.Cover
                                    },
                                )
                            }
                            .onSizeChanged {
                                if (panelHeightPx > 0 && it.height > 0) {
                                    lyricsBottomFraction =
                                        ((with(density) { 8.dp.toPx() } + it.height) / panelHeightPx).coerceIn(0f, 1f)
                                }
                            },
                    ) {
                        AnimatedContent(
                            targetState = playerView,
                            transitionSpec = {
                                // 0.1.13 第 13 项：共享元素已删——大封面退出时
                                // 淡出 + 缩到 0.94，歌词/队列淡入上移。
                                if (targetState == PlayerView.Cover) {
                                    (fadeIn(tween(200)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 400f), initialScale = 0.94f)) togetherWith
                                        (fadeOut(tween(200)) + slideOutVertically(spring(dampingRatio = 0.75f, stiffness = 400f)) { it / 12 })
                                } else if (initialState == PlayerView.Cover) {
                                    (fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.75f, stiffness = 400f)) { it / 12 }) togetherWith
                                        (fadeOut(tween(200)) + scaleOut(spring(dampingRatio = 0.75f, stiffness = 400f), targetScale = 0.94f))
                                } else {
                                    (fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.75f, stiffness = 400f)) { it / 12 }) togetherWith
                                        fadeOut(tween(200))
                                }
                            },
                            label = "coverLyricsQueue",
                            modifier = Modifier.fillMaxSize(),
                        ) { view ->
                            if (view == PlayerView.Lyrics) {
                                // 手机版单击回封面视图、沉浸式下单击先退沉浸。
                                lyricsPane(false) {
                                    if (immersiveLyrics) immersiveLyrics = false
                                    else playerView = PlayerView.Cover
                                }
                            } else if (view == PlayerView.Queue) {
                                queuePane()
                            } else {
                                // 第五轮第 21 项：点封面进歌词视图。
                                PlayerCoverArt(
                                    song, coverCorner,
                                    onClick = { playerView = PlayerView.Lyrics },
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                )
                            }
                        }
                    }
                    // 第五轮第 17 项：沉浸式歌词——整个控制区淡出并纵向
                    // 收起，歌词区 weight(1f) 自动撑满全屏。
                    AnimatedVisibility(
                        visible = !immersiveLyrics,
                        enter = fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.75f, stiffness = 400f)),
                        exit = fadeOut(tween(200)) + shrinkVertically(spring(dampingRatio = 0.75f, stiffness = 400f)),
                        modifier = Modifier.padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 8.dp),
                    ) {
                        PlayerControlCluster(
                            state = state,
                            song = song,
                            liked = liked,
                            playLabel = playLabel,
                            onCover = onCover,
                            onCoverDim = onCoverDim,
                            buttonBg = buttonBg,
                            playerView = playerView,
                            onPlayerViewChange = { playerView = it },
                            openPlayerArtist = openPlayerArtist,
                            onShowMore = onShowMore,
                            pos = pos,
                            onSeekCommitted = { pos = it },
                        )
                    }
                }
            }
        }
    }
}


/**
 * 播放器大封面（Android PlayerCoverArt，0130 第 4 条抽出共用）：手机版
 * 在上半区居中显示、点按进歌词视图；Pad 版常驻左列顶部。同深色垫底
 * （0.1.13 第 9 项白边修复）、同 pressScale 按压反馈。
 */
@Composable
private fun PlayerCoverArt(song: Song, coverCorner: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // 第五轮第 21 项：封面点按的独立按压源（与控制区 shield 分开）。
    val coverPress = remember { MutableInteractionSource() }
    Box(
        modifier.clickable(interactionSource = coverPress, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        // 0.1.13 第 9 项：封面背后垫一块同尺寸深色底——封面圆角抗锯齿
        // 边缘在浅色渐变上会透出一条白边，深色底让边缘向深色过渡。
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .shadow(24.dp, RoundedCornerShape(coverCorner), clip = false)
                .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(coverCorner))
                .clip(RoundedCornerShape(coverCorner))
                .pressScale(coverPress),
        ) {
            AsyncCover(
                song.picUrl,
                Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * 播放器控制簇（Android PlayerControlCluster，0130 第 4 条抽出共用）：
 * 标题行（大标题 / 迷你条）+ 进度条 + 播放控制行 + 底部三钮（桌面两钮，
 * 见文件头平台差异）。手机版在控制区 AnimatedVisibility 里用它（沉浸
 * 歌词时整簇收起）；Pad 版放左列封面下方同宽容器。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerControlCluster(
    state: AppState,
    song: Song,
    liked: Boolean,
    playLabel: String,
    onCover: Color,
    onCoverDim: Color,
    buttonBg: Color,
    playerView: PlayerView,
    onPlayerViewChange: (PlayerView) -> Unit,
    openPlayerArtist: (Long) -> Unit,
    onShowMore: () -> Unit,
    pos: Long,
    onSeekCommitted: (Long) -> Unit,
) {
    val engine = state.engine
    val shield = remember { MutableInteractionSource() }
    // 第 13 项：播放键圆角随播放态做动画——播放时全圆角胶囊（42dp），暂停时 28dp。
    val playCorner by animateDpAsState(
        targetValue = if (engine.playing) 42.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
        label = "playKeyCorner",
    )
    Column(
        Modifier.clickable(interactionSource = shield, indication = null) {},
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 0.1.13 第 13 项：标题行（迷你条 / 大标题）用 AnimatedContent
        // 切换——迷你条淡入 + 从 0.94 放大，大标题反向。
        AnimatedContent(
            targetState = playerView != PlayerView.Cover,
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 400f), initialScale = 0.94f)) togetherWith
                    (fadeOut(tween(200)) + scaleOut(spring(dampingRatio = 0.75f, stiffness = 400f), targetScale = 0.94f))
            },
            label = "titleRow",
        ) { mini ->
            if (mini) {
                // 0.1.12：歌词与队列视图下标题行收成迷你条（小封面 +
                // 歌名/歌手 + 喜欢/更多）。
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 第五轮第 20(a)/21 项：迷你封面，点它回封面视图。
                    AsyncCover(
                        song.picUrl,
                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPlayerViewChange(PlayerView.Cover) },
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                    SongTitleBlock(
                        song,
                        Modifier.weight(1f),
                        textColor = onCover, dimColor = onCoverDim,
                        onOpenArtist = openPlayerArtist,
                    )
                    TitleActions(liked, { state.toggleLikeSong(song.id) }, buttonTint = onCover, buttonBg = buttonBg) { onShowMore() }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SongTitleBlock(
                        song,
                        Modifier.weight(1f),
                        textColor = onCover, dimColor = onCoverDim,
                        onOpenArtist = openPlayerArtist,
                    )
                    TitleActions(liked, { state.toggleLikeSong(song.id) }, buttonTint = onCover, buttonBg = buttonBg) { onShowMore() }
                }
            }
        }
        // 进度条：T 形滑块（竖线手柄穿过横线）。SliderState 版才有 thumb
        // 插槽；拖拽中不同步播放进度，松手后恢复跟随。
        // 0128 第 15 条（不跟手根因）：拖拽期间 SliderState 是唯一真相源，
        // onValueChange 不 seek、不写 pos；时间文本拖拽中直接读
        // sliderState；松手才提交一次 seek 并回写 pos；提交后 700ms 内
        // 轮询的旧位置不回灌滑块（seek 生效守卫）。
        val sliderInteraction = remember { MutableInteractionSource() }
        val sliderDragging by sliderInteraction.collectIsDraggedAsState()
        val sliderState = remember(song.id, song.durationMs) {
            SliderState(value = 0f, steps = 0, valueRange = 0f..song.durationMs.coerceAtLeast(1).toFloat())
        }
        var seekGuardUntilMs by remember { mutableLongStateOf(0L) }
        LaunchedEffect(pos) {
            if (!sliderDragging && System.currentTimeMillis() >= seekGuardUntilMs) {
                sliderState.value = pos.toFloat()
            }
        }
        // 提交点：Android 的 SliderState 版有 onValueChangeFinished，
        // CMP material3 的 state 重载没有这个回调——用拖拽结束沿等价
        // （松手瞬间提交一次 seek + 置 700ms 防抖窗，语义与 Android 一致）。
        var wasDragging by remember { mutableStateOf(false) }
        LaunchedEffect(sliderDragging) {
            if (wasDragging && !sliderDragging) {
                val target = sliderState.value.toLong()
                engine.seekTo(target)
                onSeekCommitted(target)
                seekGuardUntilMs = System.currentTimeMillis() + 700L
            }
            wasDragging = sliderDragging
        }
        Column {
            Slider(
                state = sliderState,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = onCover,
                    activeTrackColor = onCover,
                    inactiveTrackColor = onCover.copy(alpha = 0.3f),
                ),
                interactionSource = sliderInteraction,
                thumb = {
                    Box(
                        Modifier.size(width = 4.dp, height = 28.dp)
                            .background(onCover, RoundedCornerShape(2.dp)),
                    )
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TokiText(
                    formatClock(if (sliderDragging) sliderState.value.toLong() else pos),
                    style = MaterialTheme.typography.labelLarge, color = onCover,
                )
                TokiText(formatClock(song.durationMs), style = MaterialTheme.typography.labelLarge, color = onCoverDim)
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TokiLongPressLabel("上一首") {
                CircleArtButton(Icons.Rounded.SkipPrevious, onCover, size = 72.dp, iconSize = 36.dp, bgColor = buttonBg) { state.previousTrack() }
            }
            Spacer(Modifier.width(28.dp))
            TokiLongPressLabel(playLabel) {
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier.size(width = 128.dp, height = 84.dp)
                        .clip(RoundedCornerShape(playCorner))
                        .background(TokiPlayKey)
                        .clickable(interactionSource = interaction, indication = ripple()) { engine.toggle() }
                        .pressRebound(interaction),
                    contentAlignment = Alignment.Center,
                ) {
                    // 0.1.18 第 6 项：播放/暂停 icon 切换补淡入淡出 + 缩放。
                    AnimatedContent(
                        targetState = engine.playing,
                        transitionSpec = {
                            (fadeIn(tween(200)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 400f), initialScale = 0.8f)) togetherWith
                                (fadeOut(tween(200)) + scaleOut(spring(dampingRatio = 0.75f, stiffness = 400f), targetScale = 0.8f))
                        },
                        label = "playKeyIcon",
                    ) { playing ->
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = playLabel,
                            tint = TokiPlayKeyIcon,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(28.dp))
            TokiLongPressLabel("下一首") {
                CircleArtButton(Icons.Rounded.SkipNext, onCover, size = 72.dp, iconSize = 36.dp, bgColor = buttonBg) { state.nextTrack() }
            }
        }
        // 第六轮第 28 项：底部钮行——SpaceBetween、16dp 横向、6dp 纵向；
        // 歌词钮恒实心引号，队列钮实心。0.1.13 第 14 项：三钮永远只有
        // 图标、无背景。桌面差异：中间的声音钮是 Android 系统音量面板
        // 快捷键，桌面无等价物且引擎无音量 API，省略（两端钮位置不变）。
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TokiLongPressLabel(if (playerView == PlayerView.Lyrics) "返回封面" else "歌词") {
                CircleArtButton(
                    Icons.Rounded.FormatQuote, onCover,
                    bgColor = Color.Transparent,
                ) { onPlayerViewChange(if (playerView == PlayerView.Lyrics) PlayerView.Cover else PlayerView.Lyrics) }
            }
            TokiLongPressLabel("播放队列") {
                CircleArtButton(
                    Icons.Rounded.QueueMusic, onCover,
                    bgColor = Color.Transparent,
                ) { onPlayerViewChange(if (playerView == PlayerView.Queue) PlayerView.Cover else PlayerView.Queue) }
            }
        }
    }
}

/**
 * 歌名跑马灯的左右淡边决策（Android 0127 第 14 条，纯函数）：淡出是
 * 「显示区域」的遮罩，按滚动偏移决定——不溢出都不淡；未滚动只淡右缘；
 * 滚过一段左右都淡；滚到尾只淡左缘。返回 (left, right)。
 */
internal fun marqueeEdgeFades(overflow: Boolean, offsetPx: Float, maxOffsetPx: Float): Pair<Boolean, Boolean> {
    if (!overflow || maxOffsetPx <= 0f) return false to false
    return (offsetPx > 0f) to (offsetPx < maxOffsetPx)
}

/**
 * 无缝循环跑马灯的等效偏移（Android 0128 第 6 条，纯函数）：标题渲染
 * 两份（间隔固定），偏移在一个 cycle（字宽 + 间隔）内线性增长；到
 * cycle 时第二份恰好落在第一份的原位，偏移取模回 0 视觉无跳变。
 */
internal fun marqueeWrappedOffset(offsetPx: Float, cyclePx: Float): Float {
    if (cyclePx <= 0f || offsetPx <= 0f) return 0f
    return offsetPx % cyclePx
}

// 歌名 / 歌手过长自动轮播（Android SongTitleBlock）：歌名快（60dp/s）、
// 歌手慢（30dp/s），初次延迟 1s；歌名走自维护 Animatable 偏移 + 区域
// 遮罩淡边（0127 第 14 条）+ 无缝循环双份标题（0128 第 6 条）；歌手行
// 不带淡边，保持 basicMarquee。
@Composable
private fun SongTitleBlock(song: Song, modifier: Modifier = Modifier, textColor: Color = Color.White, dimColor: Color = Color.White.copy(alpha = 0.7f), onOpenArtist: ((Long) -> Unit)? = null) {
    var titleTextWidthPx by remember { mutableIntStateOf(0) }
    var titleBoxWidthPx by remember { mutableIntStateOf(0) }
    val titleOverflow = titleTextWidthPx > 0 && titleBoxWidthPx > 0 && titleTextWidthPx > titleBoxWidthPx
    // 0.1.20 第 1 项：标题恒显示歌名。
    val titleText = song.name
    val titleScroll = remember { Animatable(0f) }
    val density = LocalDensity.current
    // 0128 第 6 条：无缝循环——标题渲染两份（间隔 48dp），偏移 0 → cycle
    // 匀速滚动；每轮回到首字处停 1s 再滚。不溢出时静态。
    val marqueeGapPx = with(density) { 48.dp.toPx() }
    val marqueeCyclePx = if (titleTextWidthPx > 0) titleTextWidthPx + marqueeGapPx else 0f
    LaunchedEffect(titleText, titleOverflow, marqueeCyclePx) {
        titleScroll.snapTo(0f)
        if (!titleOverflow || marqueeCyclePx <= 0f) return@LaunchedEffect
        val velocityPxPerSec = with(density) { 60.dp.toPx() }
        while (true) {
            delay(1000)
            val durationMs = (marqueeCyclePx / velocityPxPerSec * 1000).toInt().coerceAtLeast(1)
            titleScroll.animateTo(marqueeCyclePx, tween(durationMillis = durationMs, easing = LinearEasing))
            titleScroll.snapTo(0f)
        }
    }
    // 淡边开关只在跨越 0 / cycle 边界时变化——derivedStateOf 保证滚动
    // 动画期间不逐帧重组。lambda 内必须直接读原始状态。
    val titleFades by remember {
        derivedStateOf {
            val overflowNow = titleTextWidthPx > 0 && titleBoxWidthPx > 0 && titleTextWidthPx > titleBoxWidthPx
            val cycleNow = if (titleTextWidthPx > 0) titleTextWidthPx + marqueeGapPx else 0f
            marqueeEdgeFades(overflowNow, marqueeWrappedOffset(titleScroll.value, cycleNow), cycleNow)
        }
    }
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth()
                .onSizeChanged { titleBoxWidthPx = it.width }
                .then(
                    if (titleOverflow) {
                        Modifier.fadingEdges(horizontal = true, edge = 24.dp, left = titleFades.first, right = titleFades.second)
                    } else {
                        Modifier
                    },
                )
                .clipToBounds(),
        ) {
            Row(
                Modifier
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(-titleScroll.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 0128 第 20 条：标题走 fontFamilyForText（与播放器其它表面同口径）。
                TokiText(
                    titleText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamilyForText(titleText),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { titleTextWidthPx = it.size.width },
                )
                if (titleOverflow) {
                    Spacer(Modifier.width(48.dp))
                    TokiText(
                        titleText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamilyForText(titleText),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
        // 第六轮第 36 项：歌手行可点进歌手页（多歌手时进第一个）。不传
        // onOpenArtist 时是普通文本。
        val artistModifier = if (onOpenArtist != null && song.artists.isNotEmpty()) {
            Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                song.artists.firstOrNull()?.let { onOpenArtist(it.id) }
            }
        } else {
            Modifier
        }
        TokiText(
            song.artistText,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = fontFamilyForText(song.artistText),
            color = dimColor,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 3000, initialDelayMillis = 1000, velocity = 30.dp).then(artistModifier),
        )
    }
}

@Composable
private fun RowScope.TitleActions(liked: Boolean, onToggleLike: () -> Unit, buttonTint: Color = Color.White, buttonBg: Color = Color.White.copy(alpha = 0.14f), onMore: () -> Unit) {
    TokiLongPressLabel(if (liked) "取消喜欢" else "喜欢") {
        CircleArtButton(if (liked) Icons.Rounded.Star else Icons.Rounded.StarBorder, buttonTint, bgColor = buttonBg, onClick = onToggleLike)
    }
    Spacer(Modifier.width(12.dp))
    TokiLongPressLabel("更多") {
        CircleArtButton(Icons.Rounded.MoreHoriz, buttonTint, bgColor = buttonBg, onClick = onMore)
    }
}

/** Round translucent button used over the artwork background (Android CircleArtButton). */
@Composable
private fun CircleArtButton(icon: ImageVector, tint: Color, size: Dp = 48.dp, iconSize: Dp = 24.dp, bgColor: Color = Color.White.copy(alpha = 0.14f), onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(size)
            .clip(RoundedCornerShape(percent = 50))
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = ripple()) { onClick() }
            // 第六轮第 32 项：按压回弹。
            .pressRebound(interaction),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * 队列视图（Android QueueView，0.1.12 播放器升级）：与封面、歌词平级的
 * 全屏视图——顶部三个模式 pill（顺序 / 随机 / 循环，同一时间只能选一个，
 * 点已激活的回顺序播放；0135 第三段 = 单曲循环 RepeatOne）+ “继续播放”
 * + 来源副标题 + 队列列表（上下边缘淡入淡出）；底部仍是共用的控制簇。
 * 点行跳转后留在本视图。
 */
@Composable
private fun QueueView(
    queue: List<Song>,
    currentIndex: Int,
    isPlaying: Boolean,
    sourceName: String?,
    playMode: PlayMode,
    onModeTap: (PlayMode) -> Unit,
    coverColors: CoverColors,
    onJump: (Int) -> Unit,
    onLongPressSong: (Song) -> Unit = {},
) {
    val onCover = coverColors.onCoverText()
    val onCoverDim = coverColors.onCoverTextDim()
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        // 0124 第 5 项：顶部模式改分段单选控件——一个胶囊容器里三段
        // （顺序 / 随机 / 循环）；未选中段透明底 + onCover 图标，选中段
        // 实底 onCover + 深色图标。点按语义走 nextModeAfterTap。
        val segment = queueModeSegment(playMode)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).height(56.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(onCover.copy(alpha = 0.22f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            QueueModeSegment(0, segment, Icons.Rounded.FormatListNumbered, "顺序播放", onCover, coverColors.bottom) { onModeTap(PlayMode.Sequential) }
            QueueModeSegment(1, segment, Icons.Rounded.Shuffle, "随机播放", onCover, coverColors.bottom) { onModeTap(PlayMode.Shuffle) }
            QueueModeSegment(2, segment, Icons.Rounded.RepeatOne, "循环", onCover, coverColors.bottom) { onModeTap(PlayMode.RepeatOne) }
        }
        Spacer(Modifier.height(16.dp))
        TokiText("继续播放", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = onCover)
        if (sourceName != null) {
            TokiText(
                "来自 $sourceName",
                style = MaterialTheme.typography.bodyMedium,
                color = onCoverDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        // 0.1.13 第 17 项：队列列表上下边缘淡入淡出。0.1.18 第 11 项：
        // 顶部淡出只在列表已滚动时才生效；底部淡出保持原样。
        val queueListState = rememberLazyListState()
        val queueScrolled = queueListState.firstVisibleItemIndex > 0 || queueListState.firstVisibleItemScrollOffset > 0
        LazyColumn(
            Modifier.weight(1f).fadingEdges(vertical = true, edge = 32.dp, top = queueScrolled),
            state = queueListState,
        ) {
            itemsIndexed(queue) { i, song ->
                QueueListRow(
                    song = song,
                    rowState = queueRowState(currentIndex, i, reverse = playMode == PlayMode.Reverse),
                    isPlaying = isPlaying,
                    onCover = onCover,
                    onCoverDim = onCoverDim,
                    highlightBg = coverColors.onCoverButtonBg(),
                    onClick = { onJump(i) },
                    onLongPress = { onLongPressSong(song) },
                )
            }
        }
    }
}

/** 队列顶部分段单选的一段（Android QueueModeSegment，0124 第 5 项）：选中 = 实底 onCover + 深色图标；未选中透明底 + onCover 图标。 */
@Composable
private fun RowScope.QueueModeSegment(
    index: Int,
    selectedIndex: Int,
    icon: ImageVector,
    label: String,
    onCover: Color,
    activeIconColor: Color,
    onClick: () -> Unit,
) {
    val active = index == selectedIndex
    val interaction = remember { MutableInteractionSource() }
    // 0128 第 16 条（根因）：weight 必须挂在 Row 的直接子 Box（普通布局
    // 节点）上，TooltipBox（桌面 TooltipArea）只包段内容本身——挂在标签
    // 组件上会被吞，第一段吃满整行。
    Box(Modifier.weight(1f).fillMaxHeight()) {
        TokiLongPressLabel(label, Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (active) onCover else Color.Transparent)
                    .clickable(interactionSource = interaction, indication = ripple()) { onClick() }
                    .pressRebound(interaction),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = if (active) activeIconColor else onCover, modifier = Modifier.size(28.dp))
            }
        }
    }
}

/**
 * 队列列表行（Android QueueListRow，0.1.12）：56dp 封面 + 歌名粗体 +
 * 歌手名（不显示序号与时长）；正在播的行封面上有均衡器动画 + 圆角
 * 高亮，已播放的行变暗（queueRowState 语义）。
 */
@Composable
private fun QueueListRow(
    song: Song,
    rowState: QueueRowState,
    isPlaying: Boolean,
    onCover: Color,
    onCoverDim: Color,
    highlightBg: Color,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val isCurrent = rowState == QueueRowState.Current
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(if (isCurrent) highlightBg else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .alpha(if (rowState == QueueRowState.Played) 0.45f else 1f)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))) {
            AsyncCover(song.picUrl, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            if (isCurrent) {
                Box(
                    Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) { EqualizerBars(active = isPlaying) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            TokiText(song.name, fontFamily = fontFamilyForText(song.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onCover, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TokiText(song.artistText, fontFamily = fontFamilyForText(song.artistText), style = MaterialTheme.typography.bodySmall, color = onCoverDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 封面上的均衡器动画（Android EqualizerBars，0.1.12 队列视图）：4 根白条错峰跳动；暂停时静止在低位。 */
@Composable
private fun EqualizerBars(active: Boolean) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "equalizer")
    val bar0 by transition.animateFloat(4f, 16f, androidx.compose.animation.core.infiniteRepeatable(tween(520), androidx.compose.animation.core.RepeatMode.Reverse), label = "eq0")
    val bar1 by transition.animateFloat(4f, 14f, androidx.compose.animation.core.infiniteRepeatable(tween(640, delayMillis = 130), androidx.compose.animation.core.RepeatMode.Reverse), label = "eq1")
    val bar2 by transition.animateFloat(4f, 17f, androidx.compose.animation.core.infiniteRepeatable(tween(470, delayMillis = 260), androidx.compose.animation.core.RepeatMode.Reverse), label = "eq2")
    val bar3 by transition.animateFloat(4f, 13f, androidx.compose.animation.core.infiniteRepeatable(tween(580, delayMillis = 90), androidx.compose.animation.core.RepeatMode.Reverse), label = "eq3")
    val heights = listOf(bar0, bar1, bar2, bar3)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(18.dp),
    ) {
        heights.forEach { h ->
            Box(
                Modifier.width(3.dp).height((if (active) h else 4f).dp)
                    .background(Color.White, RoundedCornerShape(1.5.dp)),
            )
        }
    }
}

/** Android formatClock：mm:ss（显式 Locale.US，与 formatDuration 同款）。 */
fun formatClock(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d".format(java.util.Locale.US, s / 60, s % 60)
}
