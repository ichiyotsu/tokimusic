package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.ui.components.PlaylistCard
import com.tokimusic.desktop.ui.components.SectionTitle
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiFonts
import com.tokimusic.desktop.ui.theme.TokiSpace

/**
 * Home (Android Home): page-name title in Fredoka SemiBold (0133), recommend playlists
 * as a width-driven grid (columns from the 140dp card rule, exactly 2 rows visible —
 * 0132 item 8 / 0134 full-pool columns), then song sections laid out by the
 * GridCellMath row rule (280..520 cells).
 */
@Composable
fun HomeScreen(state: AppState) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val contentWidth = maxWidth.value - 48f
        val columns = LayoutMath.recommendColumns(contentWidth)
        val visible = state.recommend.take(columns * 2)
        val cardWidth = LayoutMath.recommendCardWidth(contentWidth, columns)
        val rowCols = LayoutMath.rowColumns(contentWidth)
        val rowWidth = LayoutMath.rowCellWidth(contentWidth, rowCols)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin),
            verticalArrangement = Arrangement.spacedBy(TokiSpace.lg),
        ) {
            item {
                Spacer(Modifier.height(TokiSpace.xl))
                Text(
                    "Home",
                    style = MaterialTheme.typography.headlineLarge.copy(fontFamily = TokiFonts.pageNameFamily),
                )
                if (state.demoMode) {
                    Text(
                        "演示数据 · 登录后显示你的推荐",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (visible.isNotEmpty()) {
                item { SectionTitle("推荐歌单") }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                        visible.chunked(columns).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(TokiSpace.lg)) {
                                rowItems.forEach { playlist ->
                                    PlaylistCard(playlist, cardWidth.dp) {
                                        state.page = Page.PlaylistDetail(playlist.id, fromHome = true)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (state.dailySongs.isNotEmpty()) {
                item { SectionTitle("每日推荐") }
                items(state.dailySongs.chunked(rowCols)) { rowSongs ->
                    Row {
                        rowSongs.forEach { song ->
                            Box(Modifier.width(rowWidth.dp)) {
                                SongRow(song, playing = state.engine.current?.id == song.id) {
                                    state.playSongs(state.dailySongs, state.dailySongs.indexOf(song))
                                }
                            }
                        }
                    }
                }
            }
            if (state.newSongs.isNotEmpty()) {
                item { SectionTitle("新歌速递") }
                items(state.newSongs.chunked(rowCols)) { rowSongs ->
                    Row {
                        rowSongs.forEach { song ->
                            Box(Modifier.width(rowWidth.dp)) {
                                SongRow(song, playing = state.engine.current?.id == song.id) {
                                    state.playSongs(state.newSongs, state.newSongs.indexOf(song))
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(120.dp)) }
        }
    }
}
