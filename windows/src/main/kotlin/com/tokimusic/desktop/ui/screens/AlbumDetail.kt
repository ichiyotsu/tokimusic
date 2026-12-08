package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.data.Album
import com.tokimusic.desktop.data.DemoData
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.components.AsyncCover
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.formatTotalDurationMs
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.theme.TokiPlayKey
import com.tokimusic.desktop.ui.theme.TokiPlayKeyIcon
import com.tokimusic.desktop.ui.theme.detailGradientColorAt
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.tokiPageColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 专辑详情页（Android ui/albums/AlbumDetailScreen.kt 逐值移植，0141
 * 节点 4 补上 Library 专辑行与歌手页专辑卡的落点）：与歌单详情同款
 * 视觉语言——封面占视口 1/4（固定，不折叠，下缘按整页渐变在 0.25
 * 处的真实颜色淡出融合）、标题区三行（歌手小标题（可点进歌手页）→
 * 专辑大标题 → 纯图标胶囊播放键 + 曲目统计）、歌曲列表（SongRow，
 * 点按播放、长按开操作面板）。标题行滑出后悬浮标题出现；加载失败
 * 有空态与重试。Android 源码本身没有 Pad 分栏分支（TokiMusicApp
 * 调用处不传 pad），Pad 与紧凑形态同构——此即其 Pad 形态。
 * 桌面单源（网易云）：Android 的 QQ 分支不移植。
 */
@Composable
fun AlbumDetailScreen(
    state: AppState,
    page: Page.AlbumDetail,
    bottomPadding: Dp,
    onTitle: (String) -> Unit,
    onHeaderVisible: (Boolean) -> Unit,
) {
    val albumId = page.id
    var detail by remember(albumId) { mutableStateOf<Pair<Album, List<Song>>?>(null) }
    var loadError by remember(albumId) { mutableStateOf(false) }
    var reloadKey by remember(albumId) { mutableStateOf(0) }
    LaunchedEffect(albumId, reloadKey) {
        loadError = false
        if (state.demoMode) {
            // 桌面专有离线回退：按 demo 歌曲自带的专辑名组装（专辑名
            // 取自被点开的 id 对应条目不可得时用第一张 demo 专辑）。
            val albumSongs = DemoData.songs.filter { it.albumName.isNotBlank() }
            val name = albumSongs.firstOrNull()?.albumName ?: ""
            detail = Album(albumId, name, artistText = DemoData.artistA.name, trackCount = albumSongs.size) to albumSongs
            return@LaunchedEffect
        }
        // 本页源已关闭时不加载——零联网，停在错误页（可返回）。
        if (state.profile != null && !state.neteaseEnabled) {
            loadError = true
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            // 加载失败是带重试的错误页，绝不回退 Demo 数据（Android 口径）。
            detail = runCatching { state.client.albumDetail(albumId) }
                .onFailure { loadError = true }.getOrNull()
        }
    }
    val (album, tracks) = detail ?: (Album(albumId, "加载中…") to emptyList())
    LaunchedEffect(album.name) { onTitle(album.name) }
    val coverColors = rememberCoverColors(album.coverUrl)
    val listState = rememberLazyListState()
    // 标题行（第 0 项）滑出可视区后，通知外层显示悬浮标题。
    val showFloatingTitle by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    LaunchedEffect(showFloatingTitle) { onHeaderVisible(showFloatingTitle) }
    val totalMs = tracks.sumOf { it.durationMs }
    val count = if (tracks.isNotEmpty()) tracks.size else album.trackCount
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(coverColors.top, coverColors.bottom, tokiPageColor())),
        ),
    ) {
        val coverHeight = maxHeight * 0.25f
        Column(Modifier.fillMaxSize()) {
            // 封面占视口 1/4、完整显示；下缘向页面背景渐隐融合，终点取
            // 整页渐变在封面底边（0.25）处的真实颜色，不留硬分割线。
            Box(Modifier.fillMaxWidth().height(coverHeight)) {
                AsyncCover(album.coverUrl, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.55f to Color.Transparent,
                                1f to detailGradientColorAt(
                                    coverColors.top, coverColors.bottom, tokiPageColor(), 0.25f,
                                ),
                            ),
                        ),
                    ),
                )
            }
            // 歌曲列表：上下各 32dp 淡出（淡出层不挡滚动）。
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (loadError && detail == null) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TokiText("专辑加载失败", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        TokiText("请检查网络后重试", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
                        FilledTonalButton(onClick = { reloadKey++ }, Modifier.height(56.dp)) { TokiText("重试") }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomPadding),
                    ) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                                // 头部歌手名可点进歌手页：Album 本身不带
                                // 歌手 id，用首曲的首位歌手；无曲目时纯文本。
                                val albumArtistId = tracks.firstOrNull()?.artists?.firstOrNull()?.id
                                if (album.artistText.isNotBlank()) {
                                    TokiText(
                                        album.artistText,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = coverColors.onCoverTextDim(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = if (albumArtistId != null) {
                                            Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { state.openArtist(albumArtistId) }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                                TokiText(
                                    album.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamilyForText(album.name),
                                    color = coverColors.onCoverText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    if (tracks.isNotEmpty()) {
                                        // 纯图标胶囊播放键（与歌单详情同款）。
                                        Box(
                                            Modifier
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(percent = 50))
                                                .background(TokiPlayKey)
                                                .clickable { state.playSongs(tracks, 0, null, album.name) }
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "播放全部", tint = TokiPlayKeyIcon, modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.width(16.dp))
                                    }
                                    TokiText(
                                        "$count 首 · ${formatTotalDurationMs(totalMs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = coverColors.onCoverTextDim(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        itemsIndexed(tracks) { i, song ->
                            SongRow(
                                song, i,
                                onOpenArtist = { id -> state.openArtist(id) },
                                onLongPress = { state.openSongActions(it) },
                            ) { state.playSongs(tracks, i, null, album.name) }
                        }
                        if (detail != null && tracks.isEmpty()) {
                            item {
                                TokiText(
                                    "暂无歌曲",
                                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = coverColors.onCoverTextDim(),
                                )
                            }
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().height(32.dp).align(Alignment.TopCenter).background(
                            Brush.verticalGradient(listOf(coverColors.top, Color.Transparent)),
                        ),
                    )
                    Box(
                        Modifier.fillMaxWidth().height(32.dp).align(Alignment.BottomCenter).background(
                            Brush.verticalGradient(listOf(Color.Transparent, tokiPageColor())),
                        ),
                    )
                }
            }
        }
    }
}
