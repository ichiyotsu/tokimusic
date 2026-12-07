package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.data.lyric.LyricLine
import com.tokimusic.desktop.data.lyric.YrcParser
import com.tokimusic.desktop.ui.components.CoverImage
import com.tokimusic.desktop.ui.components.formatDuration
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiPlayKey
import com.tokimusic.desktop.ui.theme.TokiPlayKeyIcon
import com.tokimusic.desktop.ui.theme.TokiSpace
import com.tokimusic.desktop.ui.theme.TokiWarmBottom
import com.tokimusic.desktop.ui.theme.TokiWarmTop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Player (0132 item 5 + 0136 item 5): 5:5 on Pad/Wide — the left column takes half the
 * width (376 floor), the cover is 80% of the inner width (328 floor), and ALL controls
 * live in a container exactly as wide as the cover. Lyrics on the right: YRC word-by-word,
 * left-aligned, translation under the line. The page background is the cover-derived
 * solid gradient, not glass (TokiUI for Music). Compact stacks cover over lyrics.
 */
@Composable
fun PlayerScreen(state: AppState) {
    val engine = state.engine
    @Suppress("UNUSED_EXPRESSION") state.playerTick // re-read engine fields when the tick changes
    val song = engine.current
    var positionMs by remember { mutableStateOf(engine.positionMs) }
    var lines by remember(song?.id) { mutableStateOf<List<LyricLine>>(emptyList()) }

    LaunchedEffect(song?.id) {
        lines = emptyList()
        val id = song?.id ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching { state.client.lyric(id) }.getOrNull()?.let { payload ->
                lines = YrcParser.parse(payload.yrc, payload.lrc, payload.tlyric, payload.romalrc)
            }
        }
    }
    LaunchedEffect(engine) {
        while (true) {
            positionMs = engine.positionMs
            delay(200)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(TokiWarmTop, TokiWarmBottom))),
    ) {
        val windowWidth = maxWidth
        val pad = LayoutMath.isPadLayout(windowWidth.value)
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = TokiSpace.lg, vertical = TokiSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { state.page = Page.Home }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Text(song?.name ?: "暂无播放", style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
            }
            if (song == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("从任意列表点一首歌开始播放", color = Color.White.copy(alpha = 0.8f))
                }
                return@Column
            }
            if (pad) {
                val leftWidth = LayoutMath.playerLeftWidth(windowWidth.value)
                Row(Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin)) {
                    PlayerControls(state, song.picUrl, positionMs, Modifier.width(leftWidth.dp).fillMaxHeight())
                    LyricsPane(lines, positionMs, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin)) {
                    item { PlayerControls(state, song.picUrl, positionMs, Modifier.fillMaxWidth()) }
                    item {
                        LyricsPane(lines, positionMs, Modifier.fillMaxWidth().height(480.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerControls(state: AppState, picUrl: String, positionMs: Long, modifier: Modifier) {
    val engine = state.engine
    val song = engine.current ?: return
    BoxWithConstraints(modifier) {
        val innerWidth = maxWidth.value - 48f
        val cover = LayoutMath.playerCoverWidth(innerWidth)
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(TokiSpace.lg))
            CoverImage(picUrl, cover.dp, 20.dp)
            Spacer(Modifier.height(TokiSpace.xl))
            // Controls container: exactly the cover's width (0136 item 5).
            Column(Modifier.width(cover.dp)) {
                Text(song.name, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
                Text(song.artistText, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
                Spacer(Modifier.height(TokiSpace.md))
                Slider(
                    value = if (song.durationMs > 0) positionMs.toFloat() / song.durationMs else 0f,
                    onValueChange = { frac -> engine.seekTo((frac * song.durationMs).toLong()) },
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(formatDuration(positionMs), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(song.durationMs), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(TokiSpace.md))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { engine.previous() }, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "上一首", tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                    // Play key: cream pill, 42dp radius playing / 28dp paused (TokiUI for Music).
                    Box(
                        Modifier.size(width = 128.dp, height = 84.dp)
                            .clip(RoundedCornerShape(if (engine.playing) 42.dp else 28.dp))
                            .background(TokiPlayKey)
                            .padding(0.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(onClick = { engine.toggle() }, modifier = Modifier.size(84.dp)) {
                            Icon(
                                if (engine.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (engine.playing) "暂停" else "播放",
                                tint = TokiPlayKeyIcon,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }
                    IconButton(onClick = { engine.next() }, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "下一首", tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                }
                engine.error?.let {
                    Spacer(Modifier.height(TokiSpace.sm))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun LyricsPane(lines: List<LyricLine>, positionMs: Long, modifier: Modifier) {
    val listState = rememberLazyListState()
    val currentIndex = lines.indexOfLast { it.startMs <= positionMs }.coerceAtLeast(0)
    LaunchedEffect(currentIndex) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(currentIndex)
    }
    if (lines.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("暂无歌词", color = Color.White.copy(alpha = 0.7f))
        }
        return
    }
    LazyColumn(modifier.padding(horizontal = TokiSpace.lg), state = listState) {
        items(lines) { line ->
            val isCurrent = line.startMs <= positionMs && positionMs < line.endMs
            Column(Modifier.padding(vertical = 6.dp)) {
                // Word-by-word: elapsed words full white, the rest dimmed (YRC semantics).
                Row {
                    line.words.forEach { word ->
                        val done = positionMs >= word.startMs + word.durationMs
                        val active = positionMs >= word.startMs && !done
                        Text(
                            word.text,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                            color = when {
                                done || active -> Color.White
                                isCurrent -> Color.White.copy(alpha = 0.55f)
                                else -> Color.White.copy(alpha = 0.45f)
                            },
                        )
                    }
                }
                line.translation?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = if (isCurrent) 0.8f else 0.5f))
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

// Keep CircleShape import used by future queue button work; referenced to avoid accidental removal.
@Suppress("unused")
private val unusedShapes = listOf(CircleShape)
