package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.data.Album
import com.tokimusic.desktop.data.Artist
import com.tokimusic.desktop.data.DemoData
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.player.DetailPlayButtonState
import com.tokimusic.desktop.player.PlayMode
import com.tokimusic.desktop.player.detailPlayButtonState
import com.tokimusic.desktop.player.nextModeAfterSingleButtonTap
import com.tokimusic.desktop.player.shuffleStartIndex
import com.tokimusic.desktop.ui.components.AsyncCover
import com.tokimusic.desktop.ui.components.DetailPlayControls
import com.tokimusic.desktop.ui.components.DetailScaffold
import com.tokimusic.desktop.ui.components.DetailSongRow
import com.tokimusic.desktop.ui.components.DetailTitle
import com.tokimusic.desktop.ui.components.TokiDialog
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.formatTotalDurationMs
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.CoverColors
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.tokiPageColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ArtistSection { Songs, Albums }

/**
 * 歌手页（Android ui/artist/ArtistScreen.kt 逐值移植，0141 节点 4）：
 * 与歌单详情共用 DetailScaffold——Pad 5:5（0136 第 7 条）、渐变末端与
 * 底部淡出走页面色；标题块 = 歌手名 + 统计行（歌曲数 · 专辑数 · 已
 * 关注 X 天）+ 简介（默认 3 行、溢出可展开）+ 播放控制组与统计行；
 * 「歌曲 x/x · 专辑」pill 行一份两用（流内第一项 + 滚过后悬浮替身
 * 钉在顶栏下方，floatingHeader 机制），Pad 停靠 top 与流内停靠位置
 * 同值（artistPillListTopPaddingDp，与顶栏关注钮同行居中），歌曲行
 * 从关注钮下方开始。x = 本页歌曲与网易云累计听歌榜的交集（未登录
 * x=0），y = 歌手全部歌曲数 musicSize。关注态经 onFollowAction 上报
 * 壳顶栏（已关注先弹取关确认框再切换）。桌面单源（网易云）：Android
 * 的 QQ 分支不移植。
 */
@Composable
fun ArtistScreen(
    state: AppState,
    page: Page.ArtistDetail,
    topPadding: Dp,
    bottomPadding: Dp,
    pad: Boolean,
    onTitle: (String) -> Unit,
    onHeaderVisible: (Boolean) -> Unit,
    onFollowAction: (Pair<Boolean, () -> Unit>?) -> Unit,
) {
    val artistId = page.id
    var artist by remember(artistId) { mutableStateOf<Artist?>(null) }
    var allSongs by remember(artistId) { mutableStateOf<List<Song>>(emptyList()) }
    var albums by remember(artistId) { mutableStateOf<List<Album>>(emptyList()) }
    var loadError by remember(artistId) { mutableStateOf(false) }
    // 歌曲是否已拉完（成功或失败都算）——空态只在拉完仍无歌时显示。
    var songsLoaded by remember(artistId) { mutableStateOf(false) }
    var reloadKey by remember(artistId) { mutableStateOf(0) }
    LaunchedEffect(artistId, reloadKey) {
        loadError = false
        songsLoaded = false
        if (state.demoMode) {
            // 桌面专有离线回退：demo 歌手与歌曲（专辑无 demo 数据，
            // 专辑分支呈空态，不编造）。
            artist = listOf(DemoData.artistA, DemoData.artistB).firstOrNull { it.id == artistId } ?: DemoData.artistA
            allSongs = DemoData.songs
            albums = emptyList()
            songsLoaded = true
            return@LaunchedEffect
        }
        // 本页源已关闭时不加载——零联网，停在空态（Android 口径）。
        if (state.profile != null && !state.neteaseEnabled) {
            songsLoaded = true
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val detail = runCatching { state.client.artistDetail(artistId) }
                .onFailure { loadError = true }.getOrNull()
            if (detail != null) {
                artist = detail
                // 全量歌单：拉不到时回退热门 50 首（不断页）。
                allSongs = runCatching { state.client.artistSongs(artistId) }
                    .recoverCatching { state.client.artistTopSongs(artistId) }
                    .getOrDefault(emptyList())
                albums = runCatching { state.client.artistAlbums(artistId) }.getOrDefault(emptyList())
                songsLoaded = true
            }
        }
    }
    val a = artist
    LaunchedEffect(a?.name) { onTitle(a?.name ?: "歌手") }
    // 关注态：进页时同步已关注列表，歌手加载后向外层报告
    // (是否已关注, 切换)，顶栏右侧显示关注图标按钮。
    LaunchedEffect(Unit) { state.ensureFollowedArtists() }
    val isFollowed = a?.let { it.id in state.followedArtistIds } ?: false
    // 取消关注二次确认（对话框归本页所有，顶栏按钮只调上报的 lambda）。
    var showUnfollowConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(a, isFollowed) {
        onFollowAction(
            if (a == null) {
                null
            } else {
                isFollowed to { if (isFollowed) showUnfollowConfirm = true else state.toggleFollowArtist(artistId) }
            },
        )
    }
    if (showUnfollowConfirm && a != null) {
        TokiDialog(
            icon = Icons.Rounded.PersonRemove,
            title = "取消关注${a.name}？",
            onDismiss = { showUnfollowConfirm = false },
            confirmText = "取消关注",
            onConfirm = { showUnfollowConfirm = false; state.toggleFollowArtist(artistId) },
            confirmDestructive = true,
        )
    }
    val coverColors = rememberCoverColors(a?.picUrl ?: "")
    val playMode = state.playMode
    val artistPageKey = "artist:$artistId"
    val detailButtonState = detailPlayButtonState(
        state.queueSourceKey, artistPageKey, state.engine.playing, state.engine.queue.isEmpty(),
    )
    // x = 本页歌曲与网易云累计听歌榜的交集；y = musicSize。
    val listenedIds = remember(state.record) {
        state.record.filter { it.playCount > 0 }.map { it.song.id }.toSet()
    }
    val listenedCount = allSongs.count { it.id in listenedIds }
    val totalCount = if ((a?.musicSize ?: 0) > 0) a!!.musicSize else allSongs.size
    val totalMs = allSongs.sumOf { it.durationMs }
    var section by remember { mutableStateOf(ArtistSection.Songs) }
    // pill 行一份两用：流内是列表第一项，滚过它之后同一份内容作悬浮
    // 替身钉在顶栏下方（DetailScaffold 的 floatingHeader 机制）。
    val artistPillRow: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionPill(
                text = "歌曲 $listenedCount/$totalCount",
                selected = section == ArtistSection.Songs,
                coverColors = coverColors,
                onClick = { section = ArtistSection.Songs },
            )
            SectionPill(
                text = "专辑",
                selected = section == ArtistSection.Albums,
                coverColors = coverColors,
                onClick = { section = ArtistSection.Albums },
            )
        }
    }
    DetailScaffold(
        coverUrl = a?.picUrl ?: "",
        coverName = a?.name ?: "",
        coverColors = coverColors,
        gradientBottom = tokiPageColor(),
        pad = pad,
        // Pad 歌手页 5:5（左半歌手信息、右半歌曲/专辑列表）。
        padInfoWeight = 5f,
        padListWeight = 5f,
        floatingHeader = artistPillRow,
        floatingHeaderTopPadding = if (pad) {
            LayoutMath.artistPillListTopPaddingDp(topPadding.value).dp
        } else {
            topPadding
        },
        padListTopPadding = if (pad) {
            LayoutMath.artistPillListTopPaddingDp(topPadding.value).dp
        } else {
            topPadding
        },
        bottomFadeTo = tokiPageColor(),
        bottomFadeHeight = 32.dp,
        bottomPadding = bottomPadding,
        onHeaderVisible = onHeaderVisible,
        loadError = loadError && a == null,
        errorContent = {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TokiText("歌手加载失败", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                TokiText("请检查网络后重试", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = { reloadKey++ }, Modifier.height(56.dp)) { TokiText("重试") }
            }
        },
        titleBlock = {
            DetailTitle(a?.name ?: "加载中…", coverColors.onCoverText())
            val counts = a?.let {
                listOf(
                    if (it.musicSize > 0) "${it.musicSize} 首歌曲" else "",
                    if (it.albumSize > 0) "${it.albumSize} 张专辑" else "",
                    // 已关注时在统计行末尾加「已关注 X 天」——天数按本地
                    // 记录的关注时间算；补记（seeded）的记录是首次同步
                    // 时刻、不是真实关注时刻，不显示（0136 第 4 条）。
                    if (isFollowed) {
                        val followMs = state.artistFollowTimeMs(it.id)
                        if (followMs > 0L && !state.artistFollowSeeded(it.id)) {
                            "已关注 ${followDays(followMs, System.currentTimeMillis())} 天"
                        } else {
                            ""
                        }
                    } else {
                        ""
                    },
                ).filter { s -> s.isNotBlank() }.joinToString(" · ")
            } ?: ""
            if (counts.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                TokiText(counts, style = MaterialTheme.typography.bodyMedium, color = coverColors.onCoverTextDim())
            }
            a?.briefDesc?.takeIf { it.isNotBlank() }?.let { desc ->
                Spacer(Modifier.height(8.dp))
                var expanded by remember { mutableStateOf(false) }
                var overflow by remember { mutableStateOf(false) }
                Column(
                    Modifier.fillMaxWidth()
                        .let { if (overflow) it.clickable { expanded = !expanded } else it },
                ) {
                    TokiText(
                        desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = coverColors.onCoverTextDim(),
                        maxLines = if (expanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (it.hasVisualOverflow) overflow = true },
                    )
                    if (overflow) {
                        Spacer(Modifier.height(4.dp))
                        TokiText(
                            if (expanded) "收起" else "展开",
                            style = MaterialTheme.typography.bodySmall,
                            color = coverColors.onCoverTextDim(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (allSongs.isNotEmpty()) {
                    DetailPlayControls(
                        playMode = playMode,
                        modeButtonBg = coverColors.onCoverButtonBg(),
                        modeIconTint = coverColors.onCoverText(),
                        buttonState = detailButtonState,
                        onPlayAll = {
                            if (detailButtonState == DetailPlayButtonState.Play) {
                                state.playSongs(
                                    allSongs,
                                    if (playMode == PlayMode.Shuffle) shuffleStartIndex(allSongs.size) else 0,
                                    artistPageKey, a?.name,
                                )
                            } else {
                                state.engine.toggle()
                            }
                        },
                        onToggleMode = { state.playMode = nextModeAfterSingleButtonTap(playMode) },
                    )
                    Spacer(Modifier.width(16.dp))
                }
                TokiText(
                    "${allSongs.size} 首 · ${formatTotalDurationMs(totalMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = coverColors.onCoverTextDim(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        listContent = {
            item {
                artistPillRow()
            }
            if (section == ArtistSection.Songs) {
                itemsIndexed(allSongs) { i, song ->
                    DetailSongRow(
                        song, i, allSongs.size,
                        rowBackground = coverColors.onCoverButtonBg(),
                        onOpenArtist = { id -> state.openArtist(id) },
                        onLongPress = { state.openSongActions(it) },
                        onClick = { state.playSongs(allSongs, i, artistPageKey, a?.name) },
                    )
                }
                if (a != null && songsLoaded && allSongs.isEmpty()) {
                    item {
                        TokiText(
                            "暂无歌曲",
                            Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = coverColors.onCoverTextDim(),
                        )
                    }
                }
            } else if (albums.isNotEmpty()) {
                item {
                    LazyRow(
                        Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(albums) { album ->
                            AlbumCard(album, coverColors.onCoverText(), coverColors.onCoverTextDim()) {
                                state.openAlbum(album.id)
                            }
                        }
                    }
                }
            } else {
                item {
                    TokiText(
                        "暂无专辑",
                        Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = coverColors.onCoverTextDim(),
                    )
                }
            }
        },
    )
}

@Composable
private fun SectionPill(text: String, selected: Boolean, coverColors: CoverColors, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) coverColors.onCoverText() else coverColors.onCoverButtonBg())
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        TokiText(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) (if (coverColors.isLight()) Color.White else Color.Black) else coverColors.onCoverText(),
            maxLines = 1,
        )
    }
}

@Composable
private fun AlbumCard(album: Album, textColor: Color, dimColor: Color, onClick: () -> Unit) {
    Column(Modifier.width(140.dp).clickable(onClick = onClick)) {
        AsyncCover(
            album.coverUrl,
            Modifier.size(140.dp).clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.height(8.dp))
        TokiText(album.name, style = MaterialTheme.typography.bodyMedium, fontFamily = fontFamilyForText(album.name), color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val albumCardSubtitle = if (album.trackCount > 0) "${album.trackCount} 首" else album.artistText
        TokiText(
            albumCardSubtitle,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = fontFamilyForText(albumCardSubtitle),
            color = dimColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 关注天数（Android ArtistScreen.followDays 逐字移植）：按日历天算——
 * 关注当天 = 1 天，之后每过一个日历天 +1（不是满 24 小时才 +1）；
 * 记录时间在未来（时钟偏差）也按 1 天算。
 */
internal fun followDays(followMs: Long, nowMs: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Int {
    val followDate = java.time.Instant.ofEpochMilli(followMs).atZone(zone).toLocalDate()
    val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return (java.time.temporal.ChronoUnit.DAYS.between(followDate, today) + 1).toInt().coerceAtLeast(1)
}
