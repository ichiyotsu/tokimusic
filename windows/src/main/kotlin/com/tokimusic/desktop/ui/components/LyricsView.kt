package com.tokimusic.desktop.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.data.lyric.LyricLine
import com.tokimusic.desktop.data.lyric.YrcParser
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.InterFamily
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.withInterRuns
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Immersive lyrics, ported from Android ui/player/LyricsScreen.kt (0141
 * player batch) — LEFT-ALIGNED on purpose (TokiMusic spec). Drawn over the
 * player's cover-color gradient: the active line sits anchored about 20%
 * down the viewport (with a 92dp floor), lines further away fade and blur
 * by distance. Word-by-word: sung characters are solid, unsung dimmed;
 * without YRC the whole line highlights at once. Active line 28sp Bold,
 * translation 16sp (bodyLarge) below it, romaji in between.
 *
 * Desktop adaptations (0141 NOTES platform differences):
 * - The two Haze glass fade bands (Android tokiGlassFade over the list's
 *   top/bottom) are omitted — CMP has no backdrop sampling; the colour
 *   gradient fade bands above them are ported unchanged.
 * - Android's MD3E motionScheme specs become the equivalent spring/tween:
 *   spatial = spring(dampingRatio 0.75, stiffness 400) (the values Android's
 *   own comments record for its spec), effects = tween(200). Animation
 *   specs are not layout values.
 * - The settings-backed parameters keep Android's surface; callers pass
 *   the Android store defaults until the settings batch lands.
 */
@Composable
fun LyricsView(
    lines: List<LyricLine>,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
    showTranslation: Boolean = true,
    // 第五轮第 26 项：罗马音显示（默认关；有 romalrc 的行才显示）。
    showRomaji: Boolean = false,
    // 0.1.12：卡拉 OK 逐字高亮开关。关时当前行整行实色，不逐字扫过。
    karaokeHighlight: Boolean = true,
    // 0124 第 17 项：歌词距离模糊开关。关时只关模糊，alpha 淡化/逐字
    // 扫光/平滑滚动不受影响（0128 第 7 条：关 = 歌词区无任何模糊）。
    distanceBlurEnabled: Boolean = true,
    coverColors: CoverColors? = null,
    // 第三轮第 8 项：切页时首屏行 stagger 入场（只触发一次）。
    animateEntrance: Boolean = false,
    // 第三轮第 16 项：歌词字体预设（默认 InterFamily，与主题一致）。
    fontFamily: FontFamily = InterFamily,
    /**
     * 底部淡出层的不透明端色。默认取 coverColors.bottom；调用方应传入
     * 歌词区底部位置的真实背景色（coverColors.colorAt(f)），否则淡出端
     * 比身后背景深，会露出一道黑条（0.1.7 真机反馈）。
     */
    bottomFadeColor: Color? = null,
    // 第五轮第 6 项：点歌词行跳到该行开头（行级跳转）。
    onSeek: (Long) -> Unit = {},
    // 第五轮第 17 项：沉浸式——“回到当前行”按钮弹到最底（16dp）。
    immersive: Boolean = false,
    // 0132 第 5 条：按钮底边距覆盖。Pad 播放器传 24dp——按钮右距 = 歌词
    // 区横向边距 24dp + end 0dp，底距同为 24dp，两距相等（用户口径）。
    focusButtonBottom: Dp? = null,
    // 0.1.13 第 3 项（发热）：暂停时逐字轮询降频用。
    isPlaying: Boolean = true,
    // 0.1.15 第 6 项：逐字时序偏移（毫秒），0 = 跟随原时间轴。
    timingOffsetMs: Int = 0,
) {
    val textColor = coverColors?.onCoverText() ?: Color.White
    val dimColor = coverColors?.onCoverTextDim() ?: Color.White.copy(alpha = 0.7f)
    if (lines.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            TokiText("暂无歌词", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = fontFamily, color = dimColor)
        }
        return
    }
    // 逐字动画用 50ms 轮询；只有当前行读取位置状态，其他行不重组。
    // 0.1.13 第 3 项（发热）：暂停时降到 1000ms。
    val posState = remember { mutableLongStateOf(positionProvider()) }
    LaunchedEffect(isPlaying) {
        while (true) {
            posState.longValue = positionProvider()
            delay(if (isPlaying) 50 else 1000)
        }
    }
    // 第三轮第 8 项：切页入场窗口只在切入后约 700ms 内打开。
    var entranceWindow by remember { mutableStateOf(false) }
    LaunchedEffect(animateEntrance) {
        if (!animateEntrance) return@LaunchedEffect
        entranceWindow = true
        delay(700)
        entranceWindow = false
    }
    // 0.1.15 第 6 项：偏移后的位置（行进度与当前行判定共用）。
    val effPosState = remember(timingOffsetMs) { derivedStateOf { posState.longValue + timingOffsetMs } }
    val active by remember(lines) { derivedStateOf { YrcParser.activeLineIndex(lines, effPosState.value) } }
    val listState = rememberLazyListState()
    var viewportH by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // 第六轮第 16 项：歌词锚点 20%；0128 第 7 条：锚点加下限（64dp 淡化
    // 带 + 半行高 28dp = 92dp），短视口里当前行不落进顶部淡化带。
    val anchorMinPx = with(density) { 92.dp.toPx() }.toInt()
    val anchorPx = lyricAnchorPx(viewportH, anchorMinPx)
    // 第六轮第 16 项：首行弹簧入场——首次播放 / 切歌时，首行从锚点下约
    // 120dp、透明起步，弹簧落到锚点；弹簧期间行进度保持 0、自动跟随暂停。
    val springOffsetY = remember { Animatable(0f) }
    val springAlpha = remember { Animatable(1f) }
    var springRunning by remember { mutableStateOf(false) }
    LaunchedEffect(lines) {
        springRunning = true
        springOffsetY.snapTo(with(density) { 120.dp.toPx() })
        springAlpha.snapTo(0f)
        launch { springOffsetY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 400f, visibilityThreshold = 0.5f)) }
        springAlpha.animateTo(1f, tween(200))
        springRunning = false
    }
    // 第六轮第 26 项：按屏上位置淡化——上下渐隐带内的行模糊/变淡。
    // 顶带 64dp；0.1.15 第 1 项：下带加宽到 96dp（与上半段同观感强度）。
    val fadeBandPx = with(density) { 64.dp.toPx() }
    val bottomFadeBandPx = with(density) { 96.dp.toPx() }
    val rowFade by remember {
        derivedStateOf {
            val vh = viewportH
            if (vh <= 0) return@derivedStateOf emptyMap<Int, Pair<Float, Float>>()
            val map = mutableMapOf<Int, Pair<Float, Float>>()
            for (item in listState.layoutInfo.visibleItemsInfo) {
                val center = (item.offset + item.size / 2).toFloat()
                val topF = ((fadeBandPx - center) / fadeBandPx).coerceIn(0f, 1f)
                val bottomF = ((center - (vh - bottomFadeBandPx)) / bottomFadeBandPx).coerceIn(0f, 1f)
                val f = maxOf(topF, bottomF)
                val blur = ((f * 8f).roundToInt().coerceIn(0, 8) / 2 * 2).toFloat()
                val alpha = ((1f - f * 0.82f) * 10).roundToInt() / 10f
                map[item.index] = blur to alpha.coerceIn(0.18f, 1f)
            }
            map
        }
    }
    // 第五轮第 7 项（A）：用户手动拖动后暂停自动跟随，直到点“回到当前行”。
    var userBrowsing by remember { mutableStateOf(false) }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragged) { if (isDragged) userBrowsing = true }
    LaunchedEffect(active, viewportH, userBrowsing, springRunning) {
        if (active >= 0 && viewportH > 0 && !userBrowsing && !springRunning) {
            // 0.1.21 第 6 项：跟随滚动改平滑——当前行已在视口内时用
            // animateScrollBy 按像素差走 450ms 缓动；不在视口内（切歌/
            // 大幅跳行）仍走 animateScrollToItem 直接定位。目标位置与
            // 原规则一致（当前行顶端落在锚点）。
            val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == active }
            if (visible != null) {
                val delta = (visible.offset - anchorPx).toFloat()
                if (delta != 0f) {
                    listState.animateScrollBy(delta, tween(450, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
                }
            } else {
                listState.animateScrollToItem(active, scrollOffset = -anchorPx)
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().onSizeChanged { viewportH = it.height },
            contentPadding = PaddingValues(
                top = if (viewportH > 0) with(density) { anchorPx.toDp() } else 120.dp,
                bottom = if (viewportH > 0) with(density) { (viewportH * 0.6f).toInt().toDp() } else 240.dp,
            ),
        ) {
            itemsIndexed(lines) { i, line ->
                val isActive = i == active
                // 距离以焦点行为准（active<0 时焦点是第 0 行，见
                // lyricFocusIndex），首行不再被算成距离 1 糊掉。
                val distance = lyricLineDistance(i, active, lines.size)
                val rawFade = rowFade[i] ?: (0f to 1f)
                LyricLineRow(
                    line, isActive, distance, effPosState, showTranslation, showRomaji, textColor, dimColor,
                    // 0.1.21：原词行逐行按语言选字体。
                    fontFamily = fontFamilyForText(line.text, fontFamily) ?: fontFamily,
                    karaokeHighlight = karaokeHighlight,
                    // 0.1.15 第 1 项：已播放过的行透明度 75%，未播放 0.85，当前行 1.0。
                    isPlayed = active >= 0 && i < active,
                    entranceWindow = entranceWindow,
                    // 以当前行为中心向外辐射，每行间隔 40ms（最多 6 行）。
                    entranceDelayMs = minOf(distance, 6) * 40L,
                    // 位置淡化；滚动中模糊分量归 0；0128 第 7 条：歌词
                    // 模糊关时位置淡化的模糊分量也归 0（alpha 保留）。
                    fade = if (listState.isScrollInProgress || !distanceBlurEnabled) 0f to rawFade.second else rawFade,
                    // 手动翻看期间距离模糊整体关；歌词模糊开关关时同样关。
                    suppressDistanceBlur = userBrowsing || !distanceBlurEnabled,
                    // 第六轮第 16 项：弹簧期间当前行进度保持 0。
                    freezeProgress = springRunning,
                    // 首行才接弹簧入场（其余行只走 stagger 入场）。
                    springOffset = if (i == 0) springOffsetY else null,
                    springAlpha = if (i == 0) springAlpha else null,
                    onSeek = onSeek,
                )
            }
        }
        if (coverColors != null) {
            // 上下淡出到封面渐变的上下端色；淡出层不处理触摸，不挡滚动。
            // （Android 另有上下两段 Haze 玻璃磨砂带，桌面无背景采样，
            // 省略——见文件头平台差异。）
            Box(
                Modifier.fillMaxWidth().height(64.dp).align(Alignment.TopCenter).background(
                    Brush.verticalGradient(listOf(coverColors.top, Color.Transparent)),
                ),
            )
            Box(
                Modifier.fillMaxWidth().height(96.dp).align(Alignment.BottomCenter).background(
                    Brush.verticalGradient(listOf(Color.Transparent, bottomFadeColor ?: coverColors.bottom)),
                ),
            )
        }
        // 第五轮第 7 项：手动翻看后暂停跟随，右下角出“回到当前行”按钮。
        // 第六轮第 17 项：48dp 圆形图标钮——当前行在可视区上方用上箭头、
        // 下方用下箭头；长按（桌面悬停）提示“回到当前行”。
        // 0.1.18 第 4 项：按钮 end = 0dp——歌词区容器本身已有 horizontal
        // 24dp 边距，按钮右边缘贴歌词区右边缘，与标题行更多钮同竖线。
        // 0.1.15 第 9 项：align + padding 放在作为歌词区直接子元素的普通
        // Box 上（Android 的 TooltipBox 会吞 BoxScope.align；桌面
        // TokiLongPressLabel 同理只包按钮本身）。
        if (userBrowsing && active >= 0) {
            val backToCurrentBottom by animateDpAsState(
                targetValue = focusButtonBottom ?: if (immersive) 16.dp else 4.dp,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
                label = "backToCurrentBottom",
            )
            val arrowUp by remember {
                derivedStateOf {
                    val vh = viewportH
                    val info = listState.layoutInfo.visibleItemsInfo
                    val item = info.firstOrNull { it.index == active }
                    if (item != null) {
                        (item.offset + item.size / 2) < vh / 2
                    } else if (info.isNotEmpty()) {
                        active < info.first().index
                    } else {
                        true
                    }
                }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 0.dp, bottom = backToCurrentBottom),
            ) {
                TokiLongPressLabel("回到当前行") {
                    Box(
                        Modifier.size(48.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(textColor.copy(alpha = 0.14f))
                            .clickable { userBrowsing = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (arrowUp) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "回到当前行",
                            tint = textColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 点歌词跳转的目标时间：行首（行级跳转，第五轮第 6 项）。纯函数。 */
fun lyricSeekTargetMs(line: LyricLine): Long = line.startMs

/** 一行歌词里的一个视觉行（折行后的每一段），字符偏移按原行文本计。 */
data class VisualLineSegment(val startChar: Int, val endChar: Int)

/**
 * 歌词距离模糊（0.1.21，纯函数）：以当前行为焦点，非当前行按行距分级
 * 模糊——每远一行 +3.5px、封顶 14px；当前行恒 0。
 */
internal fun lyricDistanceBlurPx(distance: Int): Float =
    if (distance <= 0) 0f else minOf(distance * 3.5f, 14f)

/**
 * 歌词焦点行（纯函数）：active 是 YrcParser.activeLineIndex 的结果，-1
 * 表示还没唱到第一行。焦点在 active<0 时落到第 0 行：首行距离 0、恒清晰。
 */
internal fun lyricFocusIndex(activeIndex: Int, lineCount: Int): Int =
    if (lineCount <= 0) 0 else activeIndex.coerceIn(0, lineCount - 1)

/** 第 [index] 行与焦点行的距离（纯函数）。 */
internal fun lyricLineDistance(index: Int, activeIndex: Int, lineCount: Int): Int =
    abs(index - lyricFocusIndex(activeIndex, lineCount))

/**
 * 歌词锚点（0128 第 7 条，纯函数）：常规取视口高的 20%，但不得低于
 * [minAnchorPx]（调用方按「带宽 64dp + 半行高约 28dp」给 92dp 的像素值）。
 */
internal fun lyricAnchorPx(viewportHeightPx: Int, minAnchorPx: Int): Int =
    maxOf((viewportHeightPx * 0.20f).toInt(), minAnchorPx)

/**
 * 折行歌词按视觉行分段扫过（第六轮第 31 项，纯函数）：每段的进度只看
 * 该段已唱字符数占段长的比例；不折行时只有一段，与整行扫过一致。
 */
fun visualLineProgresses(sungChars: Float, segments: List<VisualLineSegment>): List<Float> =
    segments.map { seg ->
        val len = (seg.endChar - seg.startChar).coerceAtLeast(1)
        ((sungChars - seg.startChar) / len).coerceIn(0f, 1f)
    }

/** 一段视觉行的进度（0.1.21 第 5 项，字数口径，纯函数）：段内每字进度的平均。无像素量测时的回退口径。 */
fun segmentCharProgress(charProgresses: List<Float>, segment: VisualLineSegment): Float {
    val len = (segment.endChar - segment.startChar).coerceAtLeast(1)
    var sum = 0f
    for (i in segment.startChar until segment.endChar) sum += charProgresses.getOrElse(i) { 0f }
    return (sum / len).coerceIn(0f, 1f)
}

/** 一段视觉行的进度（0.1.21 第 5 项，像素口径，纯函数）：扫动边界 = Σ（每字进度 × 该字像素宽）/ 段总宽。 */
fun segmentPixelProgress(charProgresses: List<Float>, charWidthsPx: List<Float>, segment: VisualLineSegment): Float {
    var edge = 0f
    var total = 0f
    for (i in segment.startChar until segment.endChar) {
        val w = charWidthsPx.getOrElse(i) { 0f }
        edge += charProgresses.getOrElse(i) { 0f } * w
        total += w
    }
    return if (total <= 0f) segmentCharProgress(charProgresses, segment) else (edge / total).coerceIn(0f, 1f)
}

/** 单行歌词（Android LyricLineRow）：只有当前行订阅位置状态（50ms tick 只重组这一行）。 */
@Composable
private fun LyricLineRow(
    line: LyricLine,
    isActive: Boolean,
    distance: Int,
    posState: State<Long>,
    showTranslation: Boolean,
    showRomaji: Boolean,
    textColor: Color,
    dimColor: Color,
    fontFamily: FontFamily = InterFamily,
    // 0.1.12：卡拉 OK 逐字高亮开关（关时当前行整行实色）。
    karaokeHighlight: Boolean = true,
    // 0.1.15 第 1 项：是否已播放过的行——非当前行时透明度 0.75（未播放 0.85）。
    isPlayed: Boolean = false,
    entranceWindow: Boolean = false,
    entranceDelayMs: Long = 0L,
    // 第六轮第 26 项：按屏上位置的（模糊 px，alpha），中间净区 (0f, 1f)。
    fade: Pair<Float, Float> = 0f to 1f,
    // 第六轮第 16 项：弹簧入场期间，当前行进度保持 0。
    freezeProgress: Boolean = false,
    // 用户手动翻看歌词时为 true——距离模糊目标恒 0。
    suppressDistanceBlur: Boolean = false,
    // 第六轮第 16 项：首行弹簧入场的位移 / 透明度（只传首行）。
    springOffset: Animatable<Float, AnimationVector1D>? = null,
    springAlpha: Animatable<Float, AnimationVector1D>? = null,
    onSeek: (Long) -> Unit = {},
) {
    val pos = if (isActive) posState.value else 0L
    val density = LocalDensity.current
    // 第六轮第 27 项：文本实宽（onTextLayout 量），可点区 = 实宽 + 8dp、
    // 贴向文本一侧；右侧空白不接点击，透传给父级手势。
    var textWidthPx by remember { mutableIntStateOf(0) }
    var rowHeightPx by remember { mutableIntStateOf(0) }
    // 第六轮第 26 项：位置淡化（fade）；0.1.21 起再叠加距离模糊——两者
    // 取大。距离模糊随焦点移动用 300ms tween 平滑过渡；施加时用
    // TileMode.Clamp 避免 Decal 在行边缘切字。
    val distanceBlur by animateFloatAsState(
        targetValue = if (suppressDistanceBlur) 0f else lyricDistanceBlurPx(distance),
        animationSpec = tween(300),
        label = "lyricDistanceBlur",
    )
    val blurPx = maxOf(fade.first, distanceBlur)
    val rowAlpha = fade.second
    // 0.1.13 第 6 项：当前行进出时的缩放过渡——当前行 1f、非当前行约
    // 0.8f，锚点左中。0.1.14 第 11 条：缩放只做视觉，行高（排版）两态
    // 一致（两态都按 28sp 排版），行距不再变。
    val rowScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.8f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
        label = "lyricRowScale",
    )
    // 第三轮第 8 项：切页入场——窗口期内组成的行从透明 + 24px 下移逐行淡入。
    val enterAlpha = remember { Animatable(if (entranceWindow) 0f else 1f) }
    val enterOffsetY = remember { Animatable(if (entranceWindow) 24f else 0f) }
    LaunchedEffect(Unit) {
        if (!entranceWindow) return@LaunchedEffect
        delay(entranceDelayMs)
        launch { enterAlpha.animateTo(1f, tween(200)) }
        launch { enterOffsetY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 400f)) }
    }
    Box(
        Modifier.fillMaxWidth()
            .onSizeChanged { rowHeightPx = it.height }
            .graphicsLayer {
                alpha = enterAlpha.value * (springAlpha?.value ?: 1f) * rowAlpha
                translationY = enterOffsetY.value + (springOffset?.value ?: 0f)
                scaleX = rowScale
                scaleY = rowScale
                transformOrigin = TransformOrigin(0f, 0.5f)
                renderEffect = if (blurPx > 0f) BlurEffect(blurPx, blurPx, if (distanceBlur > 0f) TileMode.Clamp else TileMode.Decal) else null
            },
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (isActive) {
                // 第五轮第 18 项：当前行双层逐字高亮——底层整行 45% 透明 +
                // 顶层实色，顶层用横向渐变 Brush 做连续扫过的遮罩，边界随
                // 词时间轴像素级流动。非当前行仍是单层 dim 色。
                val activeStyle = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp)
                BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    val widthPx = with(density) { maxWidth.toPx() }
                    // 第六轮第 31 项：折行按视觉行分段扫过——用 TextMeasurer
                    // 按 28sp 样式量出每段的字符范围，每段独立算进度、独立画
                    // 双层；不折行时只有一段，与原来完全一致。
                    val measurer = rememberTextMeasurer()
                    // 0.1.15 第 6 项：逐字扫过宽度用每段实测的文本宽做渐变宽，
                    // 扫过边界落在文本末端；同一量测顺带给出各段字符范围。
                    // 0136 第 2 条：量测与渲染同口径——量测改量分段（withInterRuns）
                    // 后的 AnnotatedString。
                    val measured: Pair<List<Pair<VisualLineSegment, Float>>, TextLayoutResult?> = remember(line.text, widthPx, fontFamily) {
                        if (widthPx <= 0f || line.text.isEmpty()) {
                            listOf(VisualLineSegment(0, line.text.length) to widthPx) to null
                        } else {
                            val result = measurer.measure(
                                text = AnnotatedString(line.text).withInterRuns(),
                                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily),
                                constraints = Constraints(maxWidth = widthPx.toInt()),
                            )
                            val mapped: List<Pair<VisualLineSegment, Float>> = (0 until result.lineCount).map { k ->
                                VisualLineSegment(result.getLineStart(k), result.getLineEnd(k)) to (result.getLineRight(k) - result.getLineLeft(k))
                            }.filter { it.first.endChar > it.first.startChar }
                            (if (mapped.isEmpty()) listOf(VisualLineSegment(0, line.text.length) to widthPx) else mapped) to result
                        }
                    }
                    val segmentsWithWidths = measured.first
                    val segments = segmentsWithWidths.map { it.first }
                    val segmentWidths = segmentsWithWidths.map { it.second }
                    // 0.1.21 第 5 项：逐字进度——段进度 = Σ（字进度 × 字像素宽）
                    // / 段宽（segmentPixelProgress）；无量测时退字数口径；LRC 行
                    // charProgresses 为空，继续 lineProgress 行级回退。
                    // 第六轮第 16 项：弹簧期间进度保持 0；0.1.12：话筒关时整行实色。
                    val progresses: List<Float> = when {
                        freezeProgress -> visualLineProgresses(0f, segments)
                        !karaokeHighlight -> visualLineProgresses(line.text.length.toFloat(), segments)
                        else -> {
                            val charProgs = YrcParser.charProgresses(line, pos)
                            val layout = measured.second
                            when {
                                charProgs.isEmpty() -> visualLineProgresses(YrcParser.lineProgress(line, pos) * line.text.length, segments)
                                layout == null -> segments.map { seg -> segmentCharProgress(charProgs, seg) }
                                else -> {
                                    val charWidthsPx = (0 until line.text.length).map { ci ->
                                        (layout.getHorizontalPosition(ci + 1, true) - layout.getHorizontalPosition(ci, true)).coerceAtLeast(0f)
                                    }
                                    segments.map { seg -> segmentPixelProgress(charProgs, charWidthsPx, seg) }
                                }
                            }
                        }
                    }
                    // 第 27 项的文本实宽取最长视觉行的宽。
                    val onSegmentLayout: (TextLayoutResult) -> Unit = { textWidthPx = maxOf(textWidthPx, it.size.width) }
                    Column(Modifier.fillMaxWidth()) {
                        segments.forEachIndexed { k, seg ->
                            SungSegmentText(
                                line.text.substring(seg.startChar, seg.endChar),
                                progresses[k], segmentWidths[k], activeStyle, fontFamily, textColor,
                                onTextLayout = onSegmentLayout,
                            )
                        }
                    }
                }
            } else {
                // 0.1.14 第 11 条：非当前行也按 28sp 排版（与当前行同高），
                // 视觉缩小只靠外层 graphicsLayer 的 0.8 缩放。
                // 0128 第 21 条：非当前行不折行——maxLines = 1 + 省略号截断；
                // 只有当前行允许折成两行。
                TokiText(
                    line.text,
                    textAlign = TextAlign.Start,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp),
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    // 第六轮第 26 项：中间净区非当前行固定 0.85；0.1.15 第 1 项：
                    // 已播放过的行 0.75。
                    color = textColor.copy(alpha = if (isPlayed) 0.75f else 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    onTextLayout = { textWidthPx = it.size.width },
                )
            }
            // 第五轮第 26 项：罗马音行夹在原文与翻译之间，与翻译行同款式
            // （bodyLarge 粗体），不参与逐字高亮；三行之间不另加间距。
            // 0128 第 21 条：罗马音/翻译行在非当前行同样不折行。
            if (showRomaji && !line.romaji.isNullOrBlank()) TokiText(
                line.romaji!!,
                textAlign = TextAlign.Start,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                // 0.1.21：罗马音行按自身文本判定（拉丁走 Inter）。
                fontFamily = fontFamilyForText(line.romaji!!, InterFamily),
                // 0.1.15 第 1 项：已播放行的翻译/罗马音同比例再淡（0.4 → 0.3）。
                color = if (isActive) dimColor else textColor.copy(alpha = if (isPlayed) 0.3f else 0.4f),
                maxLines = if (isActive) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showTranslation && !line.translation.isNullOrBlank()) TokiText(
                line.translation!!,
                textAlign = TextAlign.Start,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                // 0.1.21：翻译行按自身文本判定。
                fontFamily = fontFamilyForText(line.translation!!, InterFamily),
                color = if (isActive) dimColor else textColor.copy(alpha = if (isPlayed) 0.3f else 0.4f),
                maxLines = if (isActive) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // 第六轮第 27 项：点歌词行跳到行首——只有文本区可点（实宽 + 8dp
        // 容差）；右侧空白留给父级手势。无水波纹。
        if (textWidthPx > 0 && rowHeightPx > 0) {
            Box(
                Modifier.align(Alignment.TopStart)
                    .width(with(density) { (textWidthPx + 8.dp.toPx()).toDp() })
                    .height(with(density) { rowHeightPx.toDp() })
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSeek(lyricSeekTargetMs(line)) },
            )
        }
    }
}

/**
 * 一段视觉行的双层逐字高亮（第六轮第 31 项）：底层整段 45% 透明 + 顶层
 * 实色，顶层用横向渐变 Brush 做连续扫过的遮罩。翻译/罗马音行不走这里。
 */
@Composable
private fun SungSegmentText(
    text: String,
    progress: Float,
    widthPx: Float,
    style: TextStyle,
    fontFamily: FontFamily,
    textColor: Color,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val density = LocalDensity.current
    // 0.1.15 第 6 项：渐变范围按文本实宽（调用方传入的 widthPx 已是该段
    // 实测文本宽）——扫过边界落在文本末端；宽 ≤0 时（未量到）全透明。
    val sungBrush = if (widthPx <= 0f) {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    } else {
        val fadePx = with(density) { 2.dp.toPx() }
        val w = (widthPx * progress).coerceIn(0f, widthPx)
        val fadeStart = ((w - fadePx).coerceAtLeast(0f) / widthPx).coerceIn(0f, 1f)
        val fadeEnd = (w / widthPx).coerceIn(0f, 1f)
        Brush.horizontalGradient(
            0f to textColor,
            fadeStart to textColor,
            fadeEnd to textColor.copy(alpha = 0f),
            1f to textColor.copy(alpha = 0f),
            startX = 0f,
            endX = widthPx,
        )
    }
    Box(Modifier.fillMaxWidth()) {
        TokiText(text, textAlign = TextAlign.Start, style = style, fontWeight = FontWeight.Bold, fontFamily = fontFamily, color = textColor.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth(), onTextLayout = onTextLayout)
        TokiText(text, textAlign = TextAlign.Start, style = style.copy(brush = sungBrush), fontWeight = FontWeight.Bold, fontFamily = fontFamily, modifier = Modifier.fillMaxWidth())
    }
}
