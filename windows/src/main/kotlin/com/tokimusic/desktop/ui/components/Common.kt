package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.theme.TokiWarmBottom
import com.tokimusic.desktop.ui.theme.TokiWarmTop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.Image as SkiaImage
import androidx.compose.ui.graphics.toComposeImageBitmap

/**
 * Shared TokiUI components for TokiMusic (desktop). Radii, sizes and veil recipes are
 * the TokiUI for Music values (see the spec folder and the Android implementation).
 */

/** In-app glass: Compose Desktop cannot sample the window backdrop portably, so glass
 *  surfaces use the TokiUI sampling-unavailable recipe (veil tint + 1dp border) — the
 *  same fallback Android uses when haze sampling is unavailable. The window-level
 *  backdrop itself is the OS's Mica/Acrylic (platform layer). */
@Composable
fun TokiGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    strong: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background == Color.Black
    val veil = when {
        dark && strong -> Color.White.copy(alpha = 0.30f)
        dark -> Color.Black.copy(alpha = 0.45f)
        strong -> Color.White.copy(alpha = 0.72f)
        else -> Color(0xFF2A2622).copy(alpha = 0.16f)
    }
    val base = if (dark) Color(0xFF2C2C2E).copy(alpha = if (strong) 0.55f else 0.35f)
    else Color.White.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(base)
            .background(veil)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), shape),
    ) { content() }
}

private val coverHttp = OkHttpClient()
private val coverCache = mutableMapOf<String, ImageBitmap>()

/** Cover art with an in-memory cache; warm-gradient placeholder (TokiUI player fallback colours). */
@Composable
fun CoverImage(url: String, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    var bitmap by remember(url) { mutableStateOf(coverCache[url]) }
    LaunchedEffect(url) {
        if (url.isBlank() || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
                coverHttp.newCall(req).execute().use { res ->
                    val bytes = res.body?.bytes() ?: return@runCatching null
                    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            coverCache[url] = loaded
            bitmap = loaded
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(TokiWarmTop, TokiWarmBottom))),
    ) {
        bitmap?.let {
            Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary) }
    }
}

/** Song row (TokiUI values: 48dp cover, 14dp radius, 15sp title, 13sp artist). */
@Composable
fun SongRow(
    song: Song,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(song.picUrl, 48.dp, 14.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                maxLines = 1,
                color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                song.artistText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.secondary, maxLines = 1,
            )
        }
        Text(
            formatDuration(song.durationMs), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

/** Playlist card: cover radius 20dp (TokiUI playlist-card value), name below. */
@Composable
fun PlaylistCard(playlist: Playlist, width: Dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.width(width).clickable(onClick = onClick)) {
        CoverImage(playlist.coverUrl, width, 20.dp)
        Spacer(Modifier.height(8.dp))
        Text(playlist.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
        if (playlist.trackCount > 0) {
            Text("${playlist.trackCount}首", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0) return ""
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
