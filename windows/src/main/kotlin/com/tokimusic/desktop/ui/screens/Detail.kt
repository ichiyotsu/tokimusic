package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.data.Artist
import com.tokimusic.desktop.data.DemoData
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.components.CoverImage
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Playlist detail. From Home on Pad/Wide windows: 1:4:5 (0136 item 6) — a covers-only
 * rail (the selected cover wears its own blurred halo border), the info pane, and the
 * song list. From Library: 2:3:5 (0132 item 3). Compact windows collapse to a single
 * column (info header over the list), the phone form.
 */
@Composable
fun PlaylistDetailScreen(state: AppState, page: Page.PlaylistDetail) {
    var playlist by remember(page.id) { mutableStateOf(state.playlistById(page.id) ?: DemoData.playlists.first()) }
    var tracks by remember(page.id) { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(page.id) {
        if (state.demoMode) {
            tracks = DemoData.songs
        } else {
            withContext(Dispatchers.IO) {
                runCatching { state.client.playlistDetail(page.id) }.getOrNull()?.let { (p, t) ->
                    playlist = p
                    tracks = t
                }
            }
            if (tracks.isEmpty()) tracks = DemoData.songs
        }
    }
    val railPlaylists = if (page.fromHome) state.recommend.ifEmpty { DemoData.playlists } else state.myPlaylists.ifEmpty { DemoData.playlists }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val pad = LayoutMath.isPadLayout(windowWidth.value)
        Column(Modifier.fillMaxSize()) {
            DetailTopBar(playlist.name) { state.page = if (page.fromHome) Page.Home else Page.Library }
            if (pad) {
                val weights = if (page.fromHome) floatArrayOf(1f, 4f, 5f) else floatArrayOf(2f, 3f, 5f)
                val widths = LayoutMath.paneWidths(windowWidth.value - 32f, 16f, *weights)
                Row(
                    Modifier.fillMaxSize().padding(horizontal = TokiSpace.lg),
                    horizontalArrangement = Arrangement.spacedBy(TokiSpace.lg),
                ) {
                    // Rail (1 or 2 shares): covers only; selection = blurred halo of the same image.
                    LazyColumn(
                        Modifier.width(widths[0].dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(TokiSpace.md),
                    ) {
                        items(railPlaylists) { item ->
                            val selected = item.id == playlist.id
                            Box(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                    .clickable { state.page = Page.PlaylistDetail(item.id, page.fromHome) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    CoverImage(item.coverUrl, (widths[0] - 8f).dp, 18.dp, Modifier.scale(1.12f).blur(12.dp))
                                }
                                CoverImage(item.coverUrl, (widths[0] - 24f).dp, 18.dp)
                            }
                        }
                    }
                    PlaylistInfoPane(playlist, tracks.size, Modifier.width(widths[1].dp)) {
                        if (tracks.isNotEmpty()) state.playSongs(tracks, 0)
                    }
                    SongListPane(state, tracks, Modifier.width(widths[2].dp).fillMaxHeight())
                }
            } else {
                PlaylistInfoPane(playlist, tracks.size, Modifier.fillMaxWidth().padding(horizontal = TokiSpace.pageMargin)) {
                    if (tracks.isNotEmpty()) state.playSongs(tracks, 0)
                }
                SongListPane(state, tracks, Modifier.fillMaxSize().padding(horizontal = TokiSpace.detailListMargin))
            }
        }
    }
}

@Composable
private fun PlaylistInfoPane(playlist: Playlist, trackCount: Int, modifier: Modifier = Modifier, onPlayAll: () -> Unit) {
    Column(modifier.padding(vertical = TokiSpace.lg)) {
        BoxWithConstraints {
            val coverSize = minOf(maxWidth.value, 280f).dp
            CoverImage(playlist.coverUrl, coverSize, 20.dp)
        }
        Spacer(Modifier.height(TokiSpace.lg))
        Text(playlist.name, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(TokiSpace.sm))
        Text(
            "${playlist.creatorName} · ${if (trackCount > 0) trackCount else playlist.trackCount}首" +
                if (playlist.playCount > 0) " · ${playlist.playCount}次播放" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (playlist.description.isNotBlank()) {
            Spacer(Modifier.height(TokiSpace.sm))
            Text(playlist.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary, maxLines = 6)
        }
        Spacer(Modifier.height(TokiSpace.lg))
        FilledIconButton(onClick = onPlayAll, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "播放全部")
        }
    }
}

/** Song list with the TokiUI segmented corners (large 20 / small 8) on surfaceContainer. */
@Composable
private fun SongListPane(state: AppState, tracks: List<Song>, modifier: Modifier = Modifier) {
    if (tracks.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("加载中…", color = MaterialTheme.colorScheme.secondary)
        }
        return
    }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(tracks) { index, song ->
            val shape = when {
                tracks.size == 1 -> RoundedCornerShape(20.dp)
                index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                index == tracks.lastIndex -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                else -> RoundedCornerShape(8.dp)
            }
            Box(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)) {
                SongRow(song, playing = state.engine.current?.id == song.id) {
                    state.playSongs(tracks, index)
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = TokiSpace.lg, vertical = TokiSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}

/**
 * Artist page: 5:5 on Pad/Wide (0136 item 7) — left the artist info, right the songs;
 * the （歌曲 x/x · 专辑） pill row floats under the title on both forms. Compact stacks.
 */
@Composable
fun ArtistScreen(state: AppState, page: Page.ArtistDetail) {
    var artist by remember(page.id) { mutableStateOf<Artist?>(null) }
    var songs by remember(page.id) { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(page.id) {
        if (state.demoMode) {
            artist = DemoData.artistA
            songs = DemoData.songs
        } else {
            withContext(Dispatchers.IO) {
                runCatching { state.client.artistDetail(page.id) }.getOrNull()?.let { artist = it }
                runCatching { state.client.artistSongs(page.id) }.getOrNull()?.let { songs = it }
            }
            if (artist == null) artist = DemoData.artistA
            if (songs.isEmpty()) songs = DemoData.songs
        }
    }
    val a = artist ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val pad = LayoutMath.isPadLayout(windowWidth.value)
        Column(Modifier.fillMaxSize()) {
            DetailTopBar(a.name) { state.page = Page.Home }
            // Floating pill row (sticky under the title, both forms).
            Row(
                Modifier.padding(horizontal = TokiSpace.pageMargin, vertical = TokiSpace.sm),
                horizontalArrangement = Arrangement.spacedBy(TokiSpace.sm),
            ) {
                ArtistPill("歌曲 ${songs.size}/${a.musicSize}")
                ArtistPill("专辑 ${a.albumSize}")
            }
            if (pad) {
                val widths = LayoutMath.paneWidths(windowWidth.value - 48f, 24f, 5f, 5f)
                Row(
                    Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin),
                    horizontalArrangement = Arrangement.spacedBy(TokiSpace.xl),
                ) {
                    Column(Modifier.width(widths[0].dp)) {
                        CoverImage(a.picUrl, minOf(widths[0], 320f).dp, 20.dp)
                        Spacer(Modifier.height(TokiSpace.lg))
                        Text(a.name, style = MaterialTheme.typography.headlineSmall)
                        if (a.briefDesc.isNotBlank()) {
                            Spacer(Modifier.height(TokiSpace.sm))
                            Text(a.briefDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary, maxLines = 8)
                        }
                    }
                    SongListPane(state, songs, Modifier.width(widths[1].dp).fillMaxHeight())
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin)) {
                    item {
                        CoverImage(a.picUrl, 160.dp, 20.dp)
                        Spacer(Modifier.height(TokiSpace.lg))
                        if (a.briefDesc.isNotBlank()) {
                            Text(a.briefDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary, maxLines = 4)
                            Spacer(Modifier.height(TokiSpace.lg))
                        }
                    }
                    items(songs) { song ->
                        SongRow(song, playing = state.engine.current?.id == song.id) {
                            state.playSongs(songs, songs.indexOf(song))
                        }
                    }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ArtistPill(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
