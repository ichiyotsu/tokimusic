package com.tokimusic.desktop.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.data.PlaylistGroup
import com.tokimusic.desktop.data.PlaylistGrouping
import com.tokimusic.desktop.ui.components.CoverImage
import com.tokimusic.desktop.ui.components.PlaylistCard
import com.tokimusic.desktop.ui.components.SectionTitle
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiFonts
import com.tokimusic.desktop.ui.theme.TokiSpace

private enum class LibraryEntry { Playlists, Daily, Recent, Ranking }

/**
 * Library (Android 0132 item 10 + 0136 item 8): on Pad/Wide the page itself is 4:6 —
 * left the level summary and the entries, right the opened entry's content (entries
 * open IN the right pane; the left column never moves). The playlists view is a cover
 * grid by the 128..200 rule; 听歌排行 is a fixed 2-column row layout. Compact windows
 * stack the entries over the content (the phone form navigates instead; on desktop the
 * same column simply scrolls).
 */
@Composable
fun LibraryScreen(state: AppState) {
    var entry by remember { mutableStateOf(LibraryEntry.Playlists) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = LayoutMath.isPadLayout(maxWidth.value)
        if (pad) {
            val widths = LayoutMath.paneWidths(maxWidth.value - 48f, 24f, 4f, 6f)
            Row(
                Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin),
                horizontalArrangement = Arrangement.spacedBy(TokiSpace.xl),
            ) {
                LibraryLeftColumn(state, entry, Modifier.width(widths[0].dp).fillMaxHeight()) { entry = it }
                Box(Modifier.width(widths[1].dp).fillMaxHeight()) {
                    LibraryEntryContent(state, entry, widths[1])
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin)) {
                item {
                    Spacer(Modifier.height(TokiSpace.xl))
                    LibraryHeader(state)
                }
                item { LibraryEntries(state, entry) { entry = it } }
                item {
                    Spacer(Modifier.height(TokiSpace.lg))
                    LibraryEntryContent(state, entry, maxWidth.value - 48f)
                }
                item { Spacer(Modifier.height(120.dp)) }
            }
        }
    }
}

@Composable
private fun LibraryHeader(state: AppState) {
    Text(
        "Library",
        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = TokiFonts.pageNameFamily),
    )
    Spacer(Modifier.height(TokiSpace.sm))
    val level = state.profile?.level ?: 0
    Text(
        if (state.demoMode) "演示数据" else "音乐等级 Lv.$level · 累计听歌 ${state.profile?.listenSongs ?: 0} 首",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
}

@Composable
private fun LibraryEntries(state: AppState, selected: LibraryEntry, onSelect: (LibraryEntry) -> Unit) {
    val entries = listOf(
        LibraryEntry.Playlists to "我的歌单",
        LibraryEntry.Daily to "每日推荐",
        LibraryEntry.Recent to "最近播放",
        LibraryEntry.Ranking to "听歌排行",
    )
    Column(verticalArrangement = Arrangement.spacedBy(TokiSpace.sm)) {
        entries.forEach { (e, label) ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(e) }.padding(vertical = 14.dp, horizontal = 4.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (e == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun LibraryLeftColumn(
    state: AppState,
    selected: LibraryEntry,
    modifier: Modifier,
    onSelect: (LibraryEntry) -> Unit,
) {
    LazyColumn(modifier) {
        item {
            Spacer(Modifier.height(TokiSpace.xl))
            LibraryHeader(state)
            Spacer(Modifier.height(TokiSpace.lg))
        }
        item { LibraryEntries(state, selected, onSelect) }
    }
}

@Composable
private fun LibraryEntryContent(state: AppState, entry: LibraryEntry, contentWidth: Float) {
    when (entry) {
        LibraryEntry.Playlists -> {
            val groups = PlaylistGrouping.group(state.myPlaylists, state.profile?.uid ?: 0)
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                item { Spacer(Modifier.height(TokiSpace.xl)) }
                groups.forEach { (group, lists) ->
                    if (lists.isEmpty()) return@forEach
                    item { SectionTitle(PlaylistGrouping.title(group)) }
                    item {
                        val cols = LayoutMath.coverColumns(contentWidth)
                        val cell = LayoutMath.coverCellWidth(contentWidth, cols)
                        Column(verticalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                            lists.chunked(cols).forEach { rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                                    rowItems.forEach { playlist ->
                                        PlaylistCard(playlist, cell.dp) {
                                            state.page = Page.PlaylistDetail(playlist.id, fromHome = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(120.dp)) }
            }
        }
        LibraryEntry.Daily -> SongEntryList(state, state.dailySongs, "每日推荐", contentWidth)
        LibraryEntry.Recent -> SongEntryList(state, state.recentSongs, "最近播放", contentWidth)
        LibraryEntry.Ranking -> {
            // 听歌排行: fixed 2 columns, cells by the fixed-column rule (max clamp only).
            val cell = LayoutMath.fixedColumnsCellWidth(contentWidth, 2)
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TokiSpace.sm)) {
                item {
                    Spacer(Modifier.height(TokiSpace.xl))
                    SectionTitle("听歌排行", trailing = if (state.demoMode) "演示数据" else "本地与网易云合并")
                }
                items(state.recentSongs.chunked(2)) { rowSongs ->
                    Row(horizontalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                        rowSongs.forEach { song ->
                            Box(Modifier.width(cell.dp)) {
                                SongRow(song, playing = state.engine.current?.id == song.id) {
                                    state.playSongs(state.recentSongs, state.recentSongs.indexOf(song))
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(120.dp)) }
            }
        }
    }
}

@Composable
private fun SongEntryList(state: AppState, songs: List<com.tokimusic.desktop.data.Song>, title: String, contentWidth: Float) {
    val cols = LayoutMath.rowColumns(contentWidth)
    val cell = LayoutMath.rowCellWidth(contentWidth, cols)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TokiSpace.sm)) {
        item {
            Spacer(Modifier.height(TokiSpace.xl))
            SectionTitle(title)
        }
        items(songs.chunked(cols)) { rowSongs ->
            Row(horizontalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                rowSongs.forEach { song ->
                    Box(Modifier.width(cell.dp)) {
                        SongRow(song, playing = state.engine.current?.id == song.id) {
                            state.playSongs(songs, songs.indexOf(song))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

/** Small avatar used by the Mine page header (kept here to avoid a second components file). */
@Composable
fun AvatarImage(url: String, size: androidx.compose.ui.unit.Dp) {
    CoverImage(url, size, size / 2)
}
