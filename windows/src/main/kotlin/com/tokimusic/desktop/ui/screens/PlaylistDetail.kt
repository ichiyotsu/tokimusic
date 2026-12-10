package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.PlaylistOrigin
import com.tokimusic.desktop.data.DemoData
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.player.DetailPlayButtonState
import com.tokimusic.desktop.player.detailPlayButtonState
import com.tokimusic.desktop.player.nextModeAfterSingleButtonTap
import com.tokimusic.desktop.ui.components.DetailPlayControls
import com.tokimusic.desktop.ui.components.DetailScaffold
import com.tokimusic.desktop.ui.components.DetailSongRow
import com.tokimusic.desktop.ui.components.PlaylistCoverRail
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.formatTotalDurationMs
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Playlist detail, ported from Android ui/playlists/PlaylistsScreen.kt +
 * the TokiMusicApp Pad composition (0141 detail batch).
 *
 * Pad compositions by origin (Android 0136 items 6/9 + 0132 item 3):
 * - Home / LibraryRecent: 1:4:5 — a covers-only rail (selected cover wears
 *   its own blurred halo; hover shows the name) + the detail at 4:5.
 * - Library: 2:3:5 — the 2-share Library master pane (LibraryMasterPane,
 *   landed with the Library batch, 0141 node 3) + the detail at 8 shares
 *   with its 3:5 info/list split; the pane collapses via its top-end
 *   chevron and re-expands via the detail's padInfoTopAction.
 * - Other / Compact: the scaffold's plain form (Pad 4:6, phone collapsing
 *   cover).
 *
 * Desktop data differences (0141 NOTES): single NetEase source — no
 * virtual daily/radar playlists, no QQ playlists, no per-song blocked
 * labels, no playlist download; the rail's Home data is the single
 * recommend list (Android interleaves two sources).
 */
@Composable
fun PlaylistDetailRoute(
    state: AppState,
    page: Page.PlaylistDetail,
    topPadding: Dp,
    bottomPadding: Dp,
    pad: Boolean,
    onTitle: (String) -> Unit,
    onHeaderVisible: (Boolean) -> Unit,
    onFavoriteAction: (Pair<Boolean, () -> Unit>?) -> Unit,
) {
    val onOpenArtist: (Long) -> Unit = { state.openArtist(it) }
    if (pad && (page.origin == PlaylistOrigin.Home || page.origin == PlaylistOrigin.LibraryRecent)) {
        // Android 0136 第 6 + 9 条：1:4:5 封面栏布局——最左「1」是纯封面
        // 窄栏，详情占「9」并以 4:5 分信息/列表。Home 的栏数据 = 主页
        // 推荐歌单（桌面单源）；LibraryRecent 的栏数据 = myPlaylists。
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().padding(top = topPadding)) {
                PlaylistCoverRail(
                    playlists = if (page.origin == PlaylistOrigin.Home) {
                        state.recommend.ifEmpty { DemoData.playlists }
                    } else {
                        state.myPlaylists.ifEmpty { DemoData.playlists }
                    },
                    selectedId = page.id,
                    onOpenPlaylist = { state.page = Page.PlaylistDetail(it, page.origin) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(Modifier.weight(9f).fillMaxHeight()) {
                PlaylistDetailScreen(
                    state, page, bottomPadding, topPadding,
                    pad = true, padInfoWeight = 4f, padListWeight = 5f,
                    onTitle = onTitle, onHeaderVisible = onHeaderVisible,
                    onFavoriteAction = onFavoriteAction, onOpenArtist = onOpenArtist,
                )
            }
        }
    } else if (pad && page.origin == PlaylistOrigin.Library) {
        // Android 0132 第 3 条（TokiMusicApp 组合逐值）：Row［主栏 2 +
        // 详情 8（内 3:5）］。主栏默认展开（按歌单 id 记忆）；收起钮 =
        // 主栏右上玻璃钮（ChevronLeft，end 8 / top = 壳 topPadding），
        // 展开钮 = 详情信息列顶的 padInfoTopAction（ChevronRight）。
        // 主栏点入口 → 退出详情、回资料库打开对应分区（Android
        // onOpenSection = { librarySection = it; playlistId = null }）。
        var masterPaneVisible by remember(page.id) { mutableStateOf(true) }
        Row(Modifier.fillMaxSize()) {
            if (masterPaneVisible) {
                Box(Modifier.weight(2f).fillMaxHeight()) {
                    LibraryMasterPane(
                        state,
                        modifier = Modifier.fillMaxSize().padding(top = topPadding),
                        onOpenSection = { section ->
                            state.librarySection = section
                            state.page = Page.Library
                        },
                    )
                    Box(Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = topPadding)) {
                        com.tokimusic.desktop.ui.components.TokiGlassIconButton(
                            icon = Icons.Rounded.ChevronLeft,
                            label = "收起",
                            strong = true,
                            onClick = { masterPaneVisible = false },
                        )
                    }
                }
            }
            Box(Modifier.weight(8f).fillMaxHeight()) {
                PlaylistDetailScreen(
                    state, page, bottomPadding, topPadding,
                    pad = true, padInfoWeight = 3f, padListWeight = 5f,
                    padInfoTopAction = if (!masterPaneVisible) {
                        {
                            com.tokimusic.desktop.ui.components.TokiGlassIconButton(
                                icon = Icons.Rounded.ChevronRight,
                                label = "展开",
                                strong = true,
                                onClick = { masterPaneVisible = true },
                            )
                        }
                    } else {
                        null
                    },
                    onTitle = onTitle, onHeaderVisible = onHeaderVisible,
                    onFavoriteAction = onFavoriteAction, onOpenArtist = onOpenArtist,
                )
            }
        }
    } else {
        PlaylistDetailScreen(
            state, page, bottomPadding, topPadding,
            pad = pad,
            onTitle = onTitle, onHeaderVisible = onHeaderVisible,
            onFavoriteAction = onFavoriteAction, onOpenArtist = onOpenArtist,
        )
    }
}

/**
 * 歌单页大标题（Android 0.1.20 第 10 项）：与 DetailTitle 同排版；文本
 * 溢出（被省略号截断）时可点——点一下展开全文（不限行数），再点收回
 * 单行。不溢出时点按无反应；没有任何提示文字、图标或引导元素。
 */
@Composable
private fun ExpandableDetailTitle(text: String, color: androidx.compose.ui.graphics.Color) {
    var expanded by remember(text) { mutableStateOf(false) }
    var overflowed by remember(text) { mutableStateOf(false) }
    TokiText(
        text, fontFamily = fontFamilyForText(text),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = if (expanded) Int.MAX_VALUE else 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!expanded) overflowed = it.hasVisualOverflow },
        modifier = if (overflowed || expanded) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { expanded = !expanded }
        } else {
            Modifier
        },
    )
}

@Composable
fun PlaylistDetailScreen(
    state: AppState,
    page: Page.PlaylistDetail,
    bottomPadding: Dp,
    topPadding: Dp,
    pad: Boolean = false,
    padInfoWeight: Float = 4f,
    padListWeight: Float = 6f,
    padInfoTopAction: (@Composable () -> Unit)? = null,
    onTitle: (String) -> Unit,
    onHeaderVisible: (Boolean) -> Unit,
    onFavoriteAction: (Pair<Boolean, () -> Unit>?) -> Unit,
    onOpenArtist: (Long) -> Unit,
) {
    var detail by remember(page.id) { mutableStateOf<Pair<Playlist, List<Song>>?>(null) }
    var loadError by remember(page.id) { mutableStateOf(false) }
    var reloadKey by remember(page.id) { mutableStateOf(0) }
    LaunchedEffect(page.id, reloadKey) {
        loadError = false
        // 0148：先分流虚拟/异源歌单（回顾月度歌单 + QQ 歌单/排行榜），
        // 它们不在网易云 id 空间里，不能走 client.playlistDetail。
        val retroMonth = com.tokimusic.desktop.player.Retrospective.monthKeyOfPlaylist(page.id)
        val known = state.playlistById(page.id)
        when {
            retroMonth != null -> {
                val songs = withContext(Dispatchers.IO) { state.retrospectiveSongs(retroMonth) }
                val retroPlaylist = com.tokimusic.desktop.data.Playlist(
                    id = page.id,
                    name = "${com.tokimusic.desktop.player.Retrospective.yearOf(retroMonth)}年${com.tokimusic.desktop.player.Retrospective.monthOf(retroMonth)}月回顾",
                    trackCount = songs.size,
                    description = com.tokimusic.desktop.player.Retrospective.coverSubtitle(retroMonth),
                )
                detail = retroPlaylist to songs
            }
            known?.source == com.tokimusic.desktop.data.MusicSource.QQ -> {
                val fetched = withContext(Dispatchers.IO) {
                    runCatching {
                        val topId = com.tokimusic.desktop.data.QqPlaylistIds.topIdOf(page.id)
                        if (topId != null) {
                            val (title, songs) = state.qqClient.toplistDetail(topId)
                            com.tokimusic.desktop.data.Playlist(
                                id = page.id,
                                name = title.ifBlank { known.name },
                                coverUrl = known.coverUrl,
                                trackCount = songs.size,
                                source = com.tokimusic.desktop.data.MusicSource.QQ,
                                sourceId = topId.toString(),
                            ) to songs
                        } else {
                            state.qqClient.playlistDetail(known.sourceId.toLongOrNull() ?: 0L)
                        }
                    }
                }
                fetched.onSuccess { detail = it }.onFailure { loadError = true }
            }
            state.demoMode -> {
                val p = known ?: DemoData.playlists.first()
                detail = p to DemoData.songs
            }
            else -> {
                val fetched = withContext(Dispatchers.IO) {
                    runCatching { state.client.playlistDetail(page.id) }
                }
                fetched.onSuccess { detail = it }.onFailure { loadError = true }
            }
        }
    }
    // 未加载完前的信息来源：已加载列表里的同一歌单（封面/名字已知），
    // 否则用 Android 同款占位（「加载中」+ 空列表）。
    val initial = remember(page.id) { state.playlistById(page.id) ?: Playlist(page.id, "加载中") }
    val pl = detail?.first ?: initial
    val tracks = detail?.second ?: emptyList()
    // 0.1.21 播放门控的展示侧在桌面不存在（单源、无源开关）：全部曲目可播。
    val detailButtonState = detailPlayButtonState(
        state.queueSourceKey, "playlist:${page.id}", state.engine.playing, state.engine.queue.isEmpty(),
    )
    LaunchedEffect(pl.name) { onTitle(pl.name) }
    val coverColors = rememberCoverColors(pl.coverUrl)
    val totalMs = tracks.sumOf { it.durationMs }
    val count = if (tracks.isNotEmpty()) tracks.size else pl.trackCount
    val playMode = state.playMode
    // 0.1.13 第 25 项 + 0.1.17 第 3 项：收藏移到顶栏——详情加载完后向
    // 外层报告 (是否已收藏, 切换)；收藏态 = 本地收藏 || 服务端已订阅
    // （AppState.isFavoritePlaylist）。
    val isFavDetail = detail?.let { state.isFavoritePlaylist(it.first) } ?: false
    LaunchedEffect(detail, isFavDetail) {
        onFavoriteAction(if (detail == null) null else isFavDetail to { state.toggleFavoritePlaylist(pl) })
    }
    DetailScaffold(
        coverUrl = pl.coverUrl,
        coverName = pl.name,
        coverColors = coverColors,
        gradientBottom = coverColors.bottom,
        pad = pad,
        padInfoWeight = padInfoWeight,
        padListWeight = padListWeight,
        padListTopPadding = topPadding,
        padInfoTopAction = padInfoTopAction,
        // 封面下缘淡出色由脚手架统一计算（整页渐变在封面底边处的真实色）。
        bottomFadeTo = coverColors.bottom,
        bottomFadeHeight = 32.dp,
        bottomPadding = bottomPadding,
        onHeaderVisible = onHeaderVisible,
        loadError = loadError && detail == null,
        errorContent = {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TokiText("加载失败", style = MaterialTheme.typography.titleMedium)
                TokiText("请检查网络后重试", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = { reloadKey++ }, Modifier.height(56.dp)) { TokiText("重试") }
            }
        },
        titleBlock = { titleFraction ->
            // 第三轮第 6 项：小标题（作者）→ 大标题 → 胶囊播放键 + 曲目
            // 统计；颜色按封面亮度自适应。
            if (pl.creatorName.isNotBlank()) {
                TokiText(
                    pl.creatorName,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = fontFamilyForText(pl.creatorName),
                    color = coverColors.onCoverTextDimAt(titleFraction),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
            }
            // 0.1.20 第 10 项：标题过长被截断时，点标题展开全文。
            ExpandableDetailTitle(pl.name, coverColors.onCoverTextAt(titleFraction))
            Spacer(Modifier.height(16.dp))
            // 播放控制组（56dp 白 pill + 顺序/随机单按钮）= 共用的
            // DetailPlayControls（0.1.18 第 18/21 项，歌手页同款）。
            // 桌面无整单下载数据层，onDownload 传 null（不渲染下载钮）。
            if (tracks.isNotEmpty()) {
                DetailPlayControls(
                    playMode = playMode,
                    modeButtonBg = coverColors.onCoverButtonBg(),
                    modeIconTint = coverColors.onCoverTextAt(titleFraction),
                    buttonState = detailButtonState,
                    onPlayAll = {
                        if (detailButtonState == DetailPlayButtonState.Play) {
                            state.playSongs(tracks, 0, "playlist:${page.id}", pl.name)
                        } else {
                            state.engine.toggle()
                        }
                    },
                    onToggleMode = { state.playMode = nextModeAfterSingleButtonTap(playMode) },
                    onDownload = null,
                )
                Spacer(Modifier.height(12.dp))
            }
            // 曲目统计移到控制行下方做描述行（0.1.12 参考图同款位置）。
            TokiText(
                "$count 首 · ${formatTotalDurationMs(totalMs)}",
                style = MaterialTheme.typography.bodyMedium,
                color = coverColors.onCoverTextDimAt(titleFraction),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (pl.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                TokiText(
                    pl.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = fontFamilyForText(pl.description),
                    color = coverColors.onCoverTextDimAt(titleFraction),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        listContent = {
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
            itemsIndexed(tracks) { i, song ->
                DetailSongRow(
                    song, i, tracks.size,
                    rowBackground = coverColors.onCoverButtonBg(),
                    onOpenArtist = onOpenArtist,
                    // 长按开歌曲操作面板，带歌单上下文（Android
                    // openSongActions(song, playlistId, isOwnPlaylist)；
                    // 「我喜欢的音乐」不算可删歌单）。
                    onLongPress = {
                        val isOwnPlaylist = pl.creatorId != 0L && pl.creatorId == state.profile?.uid &&
                            !pl.name.contains("喜欢的音乐")
                        state.openSongActions(it, page.id, isOwnPlaylist)
                    },
                    onClick = {
                        state.playSongs(tracks, i, "playlist:${page.id}", pl.name)
                    },
                )
            }
        },
    )
}
