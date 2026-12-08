package com.tokimusic.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.theme.CjkBoldFamily
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.CoverColorsFallback
import com.tokimusic.desktop.ui.theme.TokiWarmBottom
import com.tokimusic.desktop.ui.theme.TokiWarmTop
import com.tokimusic.desktop.ui.theme.coverColorsFromPixels
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.withInterRuns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.Image as SkiaImage
import kotlin.math.roundToInt

/**
 * Shared components, ported from Android ui/components/Common.kt (0141 port).
 * Every size / padding / radius / text style below is the Android value; the
 * header of each component names its Android source. Android-only machinery
 * (Coil, Haze, motionScheme) is replaced by desktop equivalents with the same
 * visual structure (see 0141 NOTES platform differences).
 */

// ---------------------------------------------------------------------------
// Edge fading (Android ui/components/Common.kt fadingEdges, verbatim port):
// the content's alpha is masked by a gradient at its edges so scrolling does
// not cut it off hard. DstIn MUST run inside a saveLayer — otherwise the
// gradient's transparent zone erases the parent background too (Android
// 0.1.14 item 11). Per-edge switches (0.1.18 item 11 / 0127 item 14): the
// queue list disables the top fade while parked at the top; the marquee
// title mask decides left/right by scroll position. The modifier must sit
// on the DISPLAY-AREA container (its draw size anchors the gradient).
// ---------------------------------------------------------------------------

fun Modifier.fadingEdges(
    horizontal: Boolean = false,
    vertical: Boolean = false,
    edge: Dp = 32.dp,
    top: Boolean = true,
    bottom: Boolean = true,
    left: Boolean = true,
    right: Boolean = true,
): Modifier = this
    // Desktop implementation note: Android wraps the DstIn passes in a
    // canvas saveLayer; CMP's DrawScope has no drawIntoCanvas/saveLayer,
    // so the element is composited into an offscreen graphicsLayer first —
    // the DstIn rects then mask only this element's own pixels, which is
    // exactly what the saveLayer achieved. Visual result identical.
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val e = edge.toPx()
        if (vertical && e > 0f && (top || bottom) && size.height > (if (top) e else 0f) + (if (bottom) e else 0f)) {
            val stops = ArrayList<Pair<Float, Color>>(4)
            if (top) {
                stops.add(0f to Color.Transparent)
                stops.add(e / size.height to Color.Black)
            } else {
                stops.add(0f to Color.Black)
            }
            if (bottom) {
                stops.add((size.height - e) / size.height to Color.Black)
                stops.add(1f to Color.Transparent)
            } else {
                stops.add(1f to Color.Black)
            }
            drawRect(
                brush = Brush.verticalGradient(*stops.toTypedArray()),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
        }
        if (horizontal && e > 0f && (left || right) && size.width > (if (left) e else 0f) + (if (right) e else 0f)) {
            val stops = ArrayList<Pair<Float, Color>>(4)
            if (left) {
                stops.add(0f to Color.Transparent)
                stops.add(e / size.width to Color.Black)
            } else {
                stops.add(0f to Color.Black)
            }
            if (right) {
                stops.add((size.width - e) / size.width to Color.Black)
                stops.add(1f to Color.Transparent)
            } else {
                stops.add(1f to Color.Black)
            }
            drawRect(
                brush = Brush.horizontalGradient(*stops.toTypedArray()),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
        }
    }

// ---------------------------------------------------------------------------
// Press feedback (Android ui/Dest.kt pressScale / pressRebound; the spatial
// spec is a 150ms tween on desktop — motionScheme does not exist in CMP M3).
// ---------------------------------------------------------------------------

@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.92f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(150),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        clip = true
    }
}

@Composable
fun Modifier.pressRebound(interaction: MutableInteractionSource, pressedScale: Float = 0.89f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) tween(150) else spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "pressRebound",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        clip = true
    }
}

// ---------------------------------------------------------------------------
// Cover loading (Android: Coil). Desktop: OkHttp + Skia, in-memory caches.
// rememberCoverColors rasterises to 48x48 exactly like Android's
// extractCoverColors and runs the same coverGradientFromPixels.
// ---------------------------------------------------------------------------

object CoverImageLoader {
    private val http = OkHttpClient()
    private val bitmapCache = mutableMapOf<String, ImageBitmap>()
    private val colorsCache = mutableMapOf<String, CoverColors>()

    fun cachedBitmap(url: String): ImageBitmap? = bitmapCache[url]
    fun cachedColors(url: String): CoverColors? = colorsCache[url]

    private fun fetchBytes(url: String): ByteArray? = runCatching {
        // Local-file branch (0141 node 3): a custom avatar path is a plain
        // filesystem path, not an http URL — Android's loader reads both.
        val asFile = java.io.File(url)
        if (asFile.isFile) return@runCatching asFile.readBytes()
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        http.newCall(req).execute().use { res -> if (res.isSuccessful) res.body?.bytes() else null }
    }.getOrNull()

    suspend fun bitmap(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        bitmapCache[url]?.let { return it }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = fetchBytes(url) ?: return@runCatching null
                SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) bitmapCache[url] = loaded
        return loaded
    }

    suspend fun colors(url: String): CoverColors {
        if (url.isBlank()) return CoverColorsFallback
        colorsCache[url]?.let { return it }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = fetchBytes(url) ?: return@runCatching CoverColorsFallback
                val src = SkiaImage.makeFromEncoded(bytes)
                val bmp = org.jetbrains.skia.Bitmap()
                bmp.allocN32Pixels(48, 48)
                val canvas = org.jetbrains.skia.Canvas(bmp)
                canvas.drawImageRect(
                    src,
                    org.jetbrains.skia.Rect.makeWH(src.width.toFloat(), src.height.toFloat()),
                    org.jetbrains.skia.Rect.makeWH(48f, 48f),
                    org.jetbrains.skia.SamplingMode.DEFAULT,
                    org.jetbrains.skia.Paint(),
                    true,
                )
                canvas.close()
                val pixmap = bmp.peekPixels() ?: return@runCatching CoverColorsFallback
                val pixels = IntArray(48 * 48)
                var i = 0
                for (y in 0 until 48) {
                    for (x in 0 until 48) {
                        pixels[i++] = pixmap.getColor(x, y)
                    }
                }
                coverColorsFromPixels(pixels)
            }.getOrDefault(CoverColorsFallback)
        }
        colorsCache[url] = result
        return result
    }
}

/** Android rememberCoverColors: warm fallback until the cover's colours load. */
@Composable
fun rememberCoverColors(picUrl: String): CoverColors {
    var colors by remember(picUrl) { mutableStateOf(CoverImageLoader.cachedColors(picUrl) ?: CoverColorsFallback) }
    LaunchedEffect(picUrl) {
        if (picUrl.isBlank()) {
            colors = CoverColorsFallback
        } else {
            colors = CoverImageLoader.colors(picUrl)
        }
    }
    return colors
}

/** Android AsyncImage (Coil, Crop): the caller clips, like Android call sites. */
@Composable
fun AsyncCover(url: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    var bitmap by remember(url) { mutableStateOf(CoverImageLoader.cachedBitmap(url)) }
    LaunchedEffect(url) {
        if (bitmap == null) bitmap = CoverImageLoader.bitmap(url)
    }
    Box(modifier) {
        bitmap?.let {
            Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = contentScale)
        }
    }
}

/** Legacy fixed-size cover used by not-yet-ported screens (0138 API). */
@Composable
fun CoverImage(url: String, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(TokiWarmTop, TokiWarmBottom))),
    ) {
        AsyncCover(url, Modifier.fillMaxSize())
    }
}

/** Android Avatar: circle-cropped image (40dp default, 48 in the header). */
@Composable
fun Avatar(url: String, size: Int = 40) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (url.isNotBlank()) AsyncCover(url, Modifier.fillMaxSize())
    }
}

// ---------------------------------------------------------------------------
// Section / settings building blocks (Android Common.kt).
// ---------------------------------------------------------------------------

/** Android SectionTitle: titleLarge, padding start/end 24, top 24, bottom 8. */
@Composable
fun SectionTitle(title: String, note: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp)) {
        TokiText(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        if (note != null) TokiText(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Android SettingsRow: min height 64, title titleMedium, supporting bodySmall. */
@Composable
fun SettingsRow(
    headline: String,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    horizontalPadding: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    headlineColor: Color = Color.Unspecified,
) {
    Row(
        Modifier.fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .heightIn(min = 64.dp)
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            TokiText(headline, style = MaterialTheme.typography.titleMedium, color = headlineColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (supporting != null) TokiText(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

enum class SegmentPosition { First, Middle, Last, Single }

fun positionOf(index: Int, size: Int): SegmentPosition = when {
    size <= 1 -> SegmentPosition.Single
    index == 0 -> SegmentPosition.First
    index == size - 1 -> SegmentPosition.Last
    else -> SegmentPosition.Middle
}

fun segmentedCorners(position: SegmentPosition, large: Dp, small: Dp = 4.dp): RoundedCornerShape = when (position) {
    SegmentPosition.First -> RoundedCornerShape(topStart = large, topEnd = large, bottomStart = small, bottomEnd = small)
    SegmentPosition.Middle -> RoundedCornerShape(small)
    SegmentPosition.Last -> RoundedCornerShape(topStart = small, topEnd = small, bottomStart = large, bottomEnd = large)
    SegmentPosition.Single -> RoundedCornerShape(large)
}

/** Android TokiSettingsCard: segmented 28/4 corners, surfaceContainer, inner padding h24/v8, horizontal margin 4. */
@Composable
fun TokiSettingsCard(
    position: SegmentPosition = SegmentPosition.Single,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    horizontalMargin: Dp = 4.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardModifier = Modifier.fillMaxWidth().padding(horizontal = horizontalMargin)
    val cardShape = segmentedCorners(position, 28.dp)
    val cardColors = CardDefaults.cardColors(containerColor = containerColor)
    val cardContent: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), content = content)
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = cardModifier, shape = cardShape, colors = cardColors, content = cardContent)
    } else {
        Card(modifier = cardModifier, shape = cardShape, colors = cardColors, content = cardContent)
    }
}

/** Android TokiCardRow (Library entries / Mine entries): card inset by
 *  [horizontalPadding] (24 on pages, 4 in sheets), radius 20, surfaceContainer,
 *  min height 64, inner padding h16/v12, icon 24 + spacer 16, chevron. */
@Composable
fun TokiCardRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    horizontalPadding: Dp = 24.dp,
    backgroundColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .clip(RoundedCornerShape(20.dp))
            .background(backgroundColor ?: MaterialTheme.colorScheme.surfaceContainer)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            TokiText(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) TokiText(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Android TokiPillGroup: 28dp container (surfaceContainer, padding 4), 36dp
 *  pills, selected = sliding primaryContainer block + onPrimaryContainer text. */
@Composable
fun TokiPillGroup(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var containerWidthPx by remember { mutableStateOf(0) }
    val pillCount = options.size.coerceAtLeast(1)
    val innerPadding = 4.dp
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pillWidthPx = if (containerWidthPx > 0) (containerWidthPx - with(density) { innerPadding.toPx() } * 2) / pillCount else 0f
    val indicatorOffsetPx by animateFloatAsState(
        targetValue = pillWidthPx * selectedIndex.coerceIn(0, pillCount - 1),
        animationSpec = tween(250),
        label = "pillOffset",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(innerPadding)
            .onSizeChanged { containerWidthPx = it.width },
    ) {
        if (pillWidthPx > 0f) {
            Box(
                Modifier
                    .offset { IntOffset(indicatorOffsetPx.roundToInt(), 0) }
                    .size(width = with(density) { pillWidthPx.toDp() }, height = 36.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
        }
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(percent = 50))
                        .clickable(interactionSource = interaction, indication = null) { onSelect(index) }
                        .pressScale(interaction, 0.96f),
                    contentAlignment = Alignment.Center,
                ) {
                    TokiText(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Android SmallRoundPlayButton: 40dp circle, surfaceContainer, 24dp play icon. */
@Composable
fun SmallRoundPlayButton(onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = "播放", modifier = Modifier.size(24.dp))
    }
}

// ---------------------------------------------------------------------------
// SongRow / PlaylistCard (Android Common.kt).
// ---------------------------------------------------------------------------

/**
 * Android SongRow: padding horizontal [horizontalPadding] (24 default) /
 * vertical 10; optional index number (labelLarge, 28dp wide); cover 48dp
 * radius 14; spacer 12; title titleMedium (language-routed family); subtitle
 * bodySmall onSurfaceVariant "artist / artist · album" (artist names tappable
 * when [onOpenArtist] is given); trailing = [trailingText] or duration
 * (labelLarge, onSurfaceVariant); [trailingAction] after a 12dp spacer;
 * [titleTrailing] sits 6dp after the (ellipsised) title text.
 * Desktop model has no source field, so Android's source badge (only shown
 * with >= 2 sources enabled) never applies — single-source app.
 */
@Composable
fun SongRow(
    song: Song,
    index: Int? = null,
    trailingText: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    onOpenArtist: ((Long) -> Unit)? = null,
    onLongPress: ((Song) -> Unit)? = null,
    horizontalPadding: Dp = 24.dp,
    titleTrailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val subtitle = remember(song) {
        buildAnnotatedString {
            song.artists.forEachIndexed { i, artist ->
                if (i > 0) append(" / ")
                pushStringAnnotation("artist", artist.id.toString())
                append(artist.name)
                pop()
            }
            if (song.albumName.isNotBlank()) {
                if (song.artists.isNotEmpty()) append(" · ")
                append(song.albumName)
            }
        }.withInterRuns()
    }
    val rowModifier = if (onLongPress != null) {
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = { onLongPress(song) })
    } else {
        Modifier.fillMaxWidth().clickable(onClick = onClick)
    }
    Row(rowModifier.padding(horizontal = horizontalPadding, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (index != null) {
            TokiText("${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
        }
        Box(Modifier.size(48.dp)) {
            AsyncCover(song.picUrl, Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TokiText(song.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium, fontFamily = fontFamilyForText(song.name), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (titleTrailing != null) {
                    Spacer(Modifier.width(6.dp))
                    titleTrailing()
                }
            }
            if (onOpenArtist != null) {
                ClickableText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = fontFamilyForText(subtitle.text)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onClick = { offset ->
                        val ann = subtitle.getStringAnnotations("artist", offset, offset).firstOrNull()
                        if (ann != null) ann.item.toLongOrNull()?.let { onOpenArtist(it) } else onClick()
                    },
                )
            } else {
                TokiText(subtitle.text, style = MaterialTheme.typography.bodySmall, fontFamily = fontFamilyForText(subtitle.text), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailingText != null) {
            TokiText(trailingText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (song.durationMs > 0) {
            TokiText(formatDuration(song.durationMs), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailingAction != null) {
            Spacer(Modifier.width(12.dp))
            trailingAction()
        }
    }
}

/** Android PlaylistCard: column of [cardWidth]; square cover radius 20;
 *  spacer 8; name bodyMedium (CJK-bold-first family) max 2 lines; count
 *  bodySmall onSurfaceVariant. Total height budget = width + 76. */
@Composable
fun PlaylistCard(playlist: Playlist, cardWidth: Dp = 140.dp, onClick: () -> Unit) {
    Column(Modifier.width(cardWidth).clickable(onClick = onClick)) {
        Box(Modifier.size(cardWidth)) {
            AsyncCover(playlist.coverUrl, Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)))
        }
        Spacer(Modifier.height(8.dp))
        TokiText(playlist.name, style = MaterialTheme.typography.bodyMedium, fontFamily = fontFamilyForText(playlist.name, CjkBoldFamily), maxLines = 2, overflow = TextOverflow.Ellipsis)
        TokiText("${playlist.trackCount}首", style = MaterialTheme.typography.bodySmall, fontFamily = CjkBoldFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------
// Formatters (Android Common.kt, verbatim).
// ---------------------------------------------------------------------------

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(java.util.Locale.US, s / 60, s % 60)
}

/** Playlist total duration: always "x分y秒", even past an hour (Android round 2 item 8). */
fun formatTotalDurationMs(ms: Long): String {
    val s = ms / 1000
    return "%1\$d分%2\$02d秒".format(java.util.Locale.US, s / 60, s % 60)
}

/** Compact hours: whole hours "1537h", else one decimal ("1537.5h"). */
fun formatHours(totalMinutes: Long): String {
    val hours = totalMinutes / 60
    val tenths = ((totalMinutes % 60) * 10 + 30) / 60
    val (h, t) = if (tenths == 10L) Pair(hours + 1, 0L) else Pair(hours, tenths)
    return if (t == 0L) "${h}h" else "$h.${t}h"
}

fun daysSince(firstMs: Long, nowMs: Long): Long = ((nowMs - firstMs) / 86_400_000L).coerceAtLeast(0L)

/**
 * 底部弹窗容器（Android TokiSheetContainer，TokiNote SheetContainer 配方）：
 * 手机形态 = ModalBottomSheet（容器色 surfaceContainerLow、顶部圆角 32dp、
 * 内容横向内边距 24dp、底部 28dp、组间距 4dp、skipPartiallyExpanded）；
 * Pad 停靠形态（0132 第 12 条 (2)，与「更多」页停靠面板同款）= 应用内
 * 全屏层（0.32 黑遮罩，点按关闭）+ 右下停靠面板（宽 420dp、距右/底
 * 24dp、四角 28dp、底色 containerColor、内容上 24 / 下 28 / 横 24、
 * 间距 4dp）。桌面无 motionScheme，进出动画按 0141 差异清单第 5 条
 * 以即时显隐替代（与 MiniPlayer Pro 桌面形态一致）。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TokiSheetContainer(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    docked: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (docked) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            )
            Box(
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 24.dp)
                    .width(420.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(containerColor),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 24.dp).padding(bottom = 28.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                    content = content,
                )
            }
        }
        return
    }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = containerColor,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        modifier = modifier,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}
