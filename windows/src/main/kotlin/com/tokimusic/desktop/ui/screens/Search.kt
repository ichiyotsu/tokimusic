package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.PlaylistOrigin
import com.tokimusic.desktop.data.MusicSource
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.components.Avatar
import com.tokimusic.desktop.ui.components.PlaylistCard
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import kotlinx.coroutines.delay

/** 搜索结果类型筛选（Android SearchFilter 同四档）：单曲 / 歌单 / 歌手 / 歌词。 */
private enum class SearchFilter(val label: String) {
    Songs("单曲"), Playlists("歌单"), Artists("歌手"), Lyrics("歌词"),
}

/**
 * 搜索独立页（0148 任务 3 ①；Android ui/search/SearchScreen.kt 的桌面
 * 移植）：搜索框 + 类型筛选 chips + 结果列表。搜索机制走
 * [AppState.search]（400ms 防抖）——各源保持自己的机制：网易云
 * cloudsearch（歌词走 type=1006）、QQ CGI 搜索（0145 的 QIMEI 自愈
 * 在客户端内）、YouTubeMusic InnerTube 搜索（只有歌曲一路）。
 * 源选择器在顶栏右侧（壳的 trailing 槽，≥2 个在线源开启时出现，
 * 与 Android 同位）。QQ 没有歌词搜索、YT 没有歌单/歌手搜索——对应
 * 筛选下如实提示不支持，不造假结果。
 */
@Composable
fun SearchScreen(
    state: AppState,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    val query = state.searchQuery
    var filter by remember { mutableStateOf(SearchFilter.Songs) }
    LaunchedEffect(query) {
        delay(400)
        state.search(query)
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(300)
        runCatching { focusRequester.requestFocus() }
    }
    val noOnlineSource = state.enabledOnlineSources().isEmpty()
    val source = state.searchSource
    var lyricResults by remember { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(query, filter, source) {
        if (filter == SearchFilter.Lyrics) {
            delay(400)
            state.searchLyrics(query) { lyricResults = it }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(
                Modifier.padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    query,
                    { state.searchQuery = it },
                    Modifier.fillMaxWidth().focusRequester(focusRequester),
                    placeholder = { TokiText(if (noOnlineSource) "搜索本地音乐" else "搜索歌曲、歌手、歌单") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(percent = 50),
                    enabled = !noOnlineSource,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchFilter.entries.forEach { f ->
                        val selected = filter == f
                        Box(
                            Modifier.clip(RoundedCornerShape(percent = 50))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                )
                                .clickable { filter = f }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            TokiText(
                                f.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        if (noOnlineSource) {
            item {
                TokiText(
                    "所有在线音乐源都已关闭，搜索不可用。在「我的」里开启至少一个源后再搜索。",
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LazyColumn
        }
        if (state.searching) {
            item {
                TokiText(
                    "搜索中…",
                    Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LazyColumn
        }
        if (query.isBlank()) return@LazyColumn
        when (filter) {
            SearchFilter.Songs -> {
                if (state.searchResults.isEmpty()) {
                    item { SearchEmptyHint() }
                } else {
                    itemsIndexed(state.searchResults) { i, song ->
                        SongRow(
                            song,
                            onOpenArtist = if (source == MusicSource.NETEASE) {
                                { id -> state.openArtist(id) }
                            } else {
                                null
                            },
                            onLongPress = { state.openSongActions(it) },
                            trailingAction = {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .clickable { state.playSongs(state.searchResults, i) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "播放", modifier = Modifier.size(24.dp))
                                }
                            },
                        ) { state.playSongs(state.searchResults, i) }
                    }
                }
            }
            SearchFilter.Playlists -> {
                if (source == MusicSource.YOUTUBEMUSIC) {
                    item { SearchUnsupportedHint("YouTubeMusic 没有歌单搜索。") }
                } else if (state.searchPlaylists.isEmpty()) {
                    item { SearchEmptyHint() }
                } else {
                    item {
                        LazyRow(
                            Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.searchPlaylists) { playlist ->
                                PlaylistCard(playlist) {
                                    state.page = Page.PlaylistDetail(playlist.id, PlaylistOrigin.Other)
                                }
                            }
                        }
                    }
                }
            }
            SearchFilter.Artists -> {
                if (source == MusicSource.YOUTUBEMUSIC) {
                    item { SearchUnsupportedHint("YouTubeMusic 没有歌手搜索。") }
                } else if (state.searchArtists.isEmpty()) {
                    item { SearchEmptyHint() }
                } else {
                    items(state.searchArtists) { artist ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (source == MusicSource.QQ) {
                                    if (artist.mid.isNotBlank()) state.openQqArtist(artist.mid)
                                } else {
                                    state.openArtist(artist.id)
                                }
                            }
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Avatar(artist.picUrl, 48)
                            TokiText(
                                artist.name,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = fontFamilyForText(artist.name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            SearchFilter.Lyrics -> {
                if (source != MusicSource.NETEASE) {
                    item {
                        SearchUnsupportedHint(
                            if (source == MusicSource.QQ) "QQ 音乐没有歌词搜索。" else "YouTubeMusic 没有歌词搜索。",
                        )
                    }
                } else if (lyricResults.isEmpty()) {
                    item { SearchEmptyHint() }
                } else {
                    itemsIndexed(lyricResults) { i, song ->
                        SongRow(
                            song,
                            onOpenArtist = { id -> state.openArtist(id) },
                            onLongPress = { state.openSongActions(it) },
                        ) { state.playSongs(lyricResults, i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyHint() {
    TokiText(
        "没有找到结果",
        Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SearchUnsupportedHint(text: String) {
    TokiText(
        text,
        Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
