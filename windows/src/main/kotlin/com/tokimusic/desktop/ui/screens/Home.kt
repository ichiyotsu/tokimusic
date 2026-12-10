package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.components.AsyncCover
import com.tokimusic.desktop.ui.components.PlaylistCard
import com.tokimusic.desktop.ui.components.SmallRoundPlayButton
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.LocalDarkTheme
import com.tokimusic.desktop.ui.theme.coverBottomFadeColor
import com.tokimusic.desktop.ui.theme.tokiPageColor

/**
 * Home, ported from Android ui/home/HomeScreen.kt (0141 port). The component
 * tree, order and every value follow the Android composable:
 * - LazyColumn: contentPadding top = topPadding + 8 / bottom = bottomPadding,
 *   items spacedBy 16; 32dp page-colour fade bands at both edges.
 * - Recommend blocks: fixed-width cells (Pad: content width split by
 *   PAD_RECOMMEND_COLUMNS = 4, left-aligned), rows/cells spacedBy 16, page
 *   padding 24. Desktop data has one block (NetEase daily; radar / QQ blocks
 *   need sources the desktop data layer does not have — see NOTES).
 * - Recommended playlists: in-page title (titleLarge, padding h24) + spacer 8
 *   + a 2-row LazyHorizontalGrid (height from homeRecommendGridHeightDp,
 *   contentPadding h24, spacing 16/16), columns by the 128dp cover rule,
 *   visible count = columns x 2.
 * - New songs: title + per-source label ("NeteaseMusic", titleMedium,
 *   onSurfaceVariant) + NewSongsGrid (3 rows, height 220, spacing 16/8,
 *   row width by the 280..520 row rule).
 * - The floating header title follows the section titles' positions
 *   (onSectionTitle), exactly Android's round-3-item-20 mechanism.
 * Desktop differences are listed in 0141 NOTES (pull-to-refresh, drag
 * reorder of the blocks, source icons, retrospective section).
 */
@Composable
fun HomeScreen(
    state: AppState,
    topPadding: Dp,
    bottomPadding: Dp,
    pad: Boolean,
    onSectionTitle: (String) -> Unit = {},
) {
    val density = LocalDensity.current
    var playlistsTitleY by remember { mutableStateOf(Float.MAX_VALUE) }
    var newSongsTitleY by remember { mutableStateOf(Float.MAX_VALUE) }
    val topBarBottomPx = with(density) { topPadding.toPx() }
    val activeSection by remember {
        derivedStateOf {
            when {
                newSongsTitleY <= topBarBottomPx -> "推荐新歌"
                playlistsTitleY <= topBarBottomPx -> "推荐歌单"
                else -> "Home"
            }
        }
    }
    LaunchedEffect(activeSection) { onSectionTitle(activeSection) }

    val hasContent = state.dailySongs.isNotEmpty() || state.recommend.isNotEmpty() || state.newSongs.isNotEmpty()
    val loggedIn = state.profile != null || state.demoMode

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val screenWidthDp = maxWidth.value
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!hasContent) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    return@LazyColumn
                }
                // ---- recommend blocks (daily) ----
                if (state.dailySongs.isNotEmpty() || !loggedIn) {
                    item {
                        val recommendContentWidthDp = screenWidthDp - 48f
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                val cellModifier = if (pad) {
                                    Modifier.width(LayoutMath.recommendCardWidthDp(recommendContentWidthDp, LayoutMath.PAD_RECOMMEND_COLUMNS).dp)
                                } else {
                                    Modifier.weight(1f)
                                }
                                RecommendCard(
                                    title = "每日推荐",
                                    songs = state.dailySongs,
                                    loggedIn = loggedIn,
                                    // Android onOpenLogin：只打开设置页，
                                    // 登录弹窗由设置页内入口触发。
                                    onLogin = { state.openMine() },
                                    onOpen = { state.playSongs(state.dailySongs, 0) },
                                    modifier = cellModifier,
                                )
                            }
                        }
                    }
                }
                // ---- recommended playlists ----
                if (state.recommend.isNotEmpty()) {
                    item {
                        TokiText(
                            "推荐歌单",
                            Modifier.padding(horizontal = 24.dp)
                                .onGloballyPositioned { playlistsTitleY = it.positionInRoot().y },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                        val recommendContentWidthDp = screenWidthDp - 48f
                        val padCellWidthDp = if (pad) {
                            LayoutMath.gridCellWidthDp(recommendContentWidthDp, LayoutMath.COVER_MIN_DP, LayoutMath.COVER_MAX_DP)
                        } else {
                            LayoutMath.PLAYLIST_CARD_DP
                        }
                        val visiblePlaylists = if (pad) {
                            state.recommend.take(LayoutMath.homeRecommendPlaylistVisibleCount(recommendContentWidthDp))
                        } else {
                            state.recommend
                        }
                        LazyHorizontalGrid(
                            rows = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxWidth().height(LayoutMath.homeRecommendGridHeightDp(padCellWidthDp).dp),
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(visiblePlaylists, key = { it.id }) { playlist ->
                                PlaylistCard(playlist, cardWidth = padCellWidthDp.dp) {
                                    state.page = Page.PlaylistDetail(playlist.id, com.tokimusic.desktop.PlaylistOrigin.Home)
                                }
                            }
                        }
                    }
                }
                // ---- retrospective (0148 任务 3 ④): past months with
                // enough plays get a generated-cover card; the detail is
                // the virtual playlist -(100 + monthKey). Data is the
                // local PlayEventLog + monthly aggregates — months below
                // the ≥10 distinct-songs threshold simply never appear. ----
                if (state.retrospectiveMonths.isNotEmpty()) {
                    item {
                        TokiText(
                            "回顾",
                            Modifier.padding(horizontal = 24.dp),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.foundation.lazy.LazyRow(
                            Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(state.retrospectiveMonths, key = { it.first }) { (monthKey, _) ->
                                val colors = com.tokimusic.desktop.player.Retrospective
                                    .coverColors(monthKey, state.darkTheme)
                                Box(
                                    Modifier.width(140.dp).height(140.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                                        .background(
                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                colors,
                                                start = androidx.compose.ui.geometry.Offset.Zero,
                                                end = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                                            ),
                                        )
                                        .clickable {
                                            state.page = Page.PlaylistDetail(
                                                com.tokimusic.desktop.player.Retrospective.playlistId(monthKey),
                                                com.tokimusic.desktop.PlaylistOrigin.Home,
                                            )
                                        }
                                        .padding(16.dp),
                                ) {
                                    Column {
                                        TokiText(
                                            com.tokimusic.desktop.player.Retrospective.coverTitle(monthKey),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = androidx.compose.ui.graphics.Color.White,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        )
                                        TokiText(
                                            com.tokimusic.desktop.player.Retrospective.coverSubtitle(monthKey),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // ---- new songs (NetEase block) ----
                if (state.newSongs.isNotEmpty()) {
                    item {
                        TokiText(
                            "推荐新歌",
                            Modifier.padding(horizontal = 24.dp)
                                .onGloballyPositioned { newSongsTitleY = it.positionInRoot().y },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                        NewSongsSourceLabel("NeteaseMusic")
                        Spacer(Modifier.height(8.dp))
                        NewSongsGrid(state.newSongs, state)
                    }
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(32.dp).align(Alignment.TopCenter).background(
                Brush.verticalGradient(listOf(tokiPageColor(), Color.Transparent)),
            ),
        )
        Box(
            Modifier.fillMaxWidth().height(32.dp).align(Alignment.BottomCenter).background(
                Brush.verticalGradient(listOf(Color.Transparent, tokiPageColor())),
            ),
        )
    }
}

/** Android NewSongsSourceLabel: titleMedium, onSurfaceVariant, padding h24. */
@Composable
private fun NewSongsSourceLabel(text: String) {
    TokiText(
        text,
        Modifier.padding(horizontal = 24.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Android NewSongsGrid: LazyHorizontalGrid Fixed(3), height 220,
 * contentPadding h24, horizontal spacing 16, vertical spacing 8; each cell
 * is a SongRow (horizontalPadding 0) in a box of the clamped row width, with
 * a SmallRoundPlayButton as the trailing action. (Android also puts the
 * source icon after the title — the desktop build bundles no source brand
 * icons; see NOTES.)
 */
@Composable
private fun NewSongsGrid(songs: List<Song>, state: AppState) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val rowWidthDp = LayoutMath.gridCellWidthDp(
            maxWidth.value - 48f,
            LayoutMath.ROW_MIN_DP,
            LayoutMath.ROW_MAX_DP,
        )
        LazyHorizontalGrid(
            rows = GridCells.Fixed(3),
            modifier = Modifier.fillMaxWidth().height(220.dp),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(count = songs.size, key = { songs[it].id }) { index ->
                val song = songs[index]
                Box(Modifier.width(rowWidthDp.dp)) {
                    SongRow(
                        song,
                        onOpenArtist = { id -> if (id > 0) state.openArtist(id) },
                        onLongPress = { state.openSongActions(it) },
                        horizontalPadding = 0.dp,
                        trailingAction = {
                            SmallRoundPlayButton { state.playSongs(songs, index) }
                        },
                    ) { state.playSongs(songs, index) }
                }
            }
        }
    }
}

/**
 * Android RecommendCard: aspect 200/260, radius 20, surfaceContainerLow;
 * cover full-bleed with a bottom fade in the cover's own colours
 * (coverBottomFadeColor) or the neutral black scrim; text block padding 24,
 * spacedBy 4 — title titleLarge in the cover-adaptive colour, artist line
 * bodyMedium dim, max 2 lines. Logged out: centred MusicNote icon (56dp,
 * onSurfaceVariant 50%) + title + login hint. (Android's extra 132dp blur
 * strip over the cover's bottom is Haze — desktop omits it, see NOTES.)
 */
@Composable
private fun RecommendCard(
    title: String,
    songs: List<Song>,
    loggedIn: Boolean,
    onLogin: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasCover = loggedIn && songs.isNotEmpty()
    val coverColors = if (hasCover) rememberCoverColors(songs.first().picUrl) else null
    val textColor = coverColors?.onCoverText() ?: Color.White
    val dimColor = coverColors?.onCoverTextDim() ?: Color.White.copy(alpha = 0.8f)
    val lightMode = !LocalDarkTheme.current
    Card(
        onClick = if (loggedIn) onOpen else onLogin,
        modifier = modifier.fillMaxWidth().aspectRatio(200f / 260f),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
            if (hasCover) {
                AsyncCover(
                    songs.first().picUrl,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    Modifier.matchParentSize().background(
                        if (coverColors != null) {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.5f to Color.Transparent,
                                    1f to coverBottomFadeColor(coverColors.top, coverColors.bottom, lightMode = lightMode),
                                ),
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.8f)),
                            )
                        },
                    ),
                )
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TokiText(title, style = MaterialTheme.typography.titleLarge, color = textColor)
                    TokiText(
                        artistLine(songs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = dimColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TokiText(title, style = MaterialTheme.typography.titleLarge)
                    TokiText(
                        "登录后查看",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Android artistLine: distinct artists, first 4 joined by "，", "等" suffix beyond 4. */
private fun artistLine(songs: List<Song>): String {
    val artists = songs.flatMap { it.artists }.map { it.name }.distinct()
    return if (artists.size > 4) {
        artists.take(4).joinToString("，") + "等"
    } else {
        artists.joinToString("，")
    }
}
