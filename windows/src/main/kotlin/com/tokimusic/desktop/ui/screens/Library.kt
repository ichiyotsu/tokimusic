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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Star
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
import com.tokimusic.desktop.LibrarySection
import com.tokimusic.desktop.LibraryStatsSource
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.PlaylistOrigin
import com.tokimusic.desktop.data.Album
import com.tokimusic.desktop.data.PlaylistGrouping
import com.tokimusic.desktop.data.RecordItem
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.ui.components.AsyncCover
import com.tokimusic.desktop.ui.components.Avatar
import com.tokimusic.desktop.ui.components.SectionTitle
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.components.TokiCardRow
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.formatHours
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import com.tokimusic.desktop.ui.theme.tokiPageColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 资料库页（Android ui/library/LibraryScreen.kt 逐值移植，0141 节点 3）。
 *
 * Pad 主从（0136 第 8 条）：左栏（4）恒为等级块 + 六入口（不随分区
 * 动），右区（6）随分区切换——无分区 = 最近添加 + 听歌排行；有分区
 * = 分区内容直接在右区打开；本地是独立组合、同样进右区。点左栏另一
 * 入口即换右区内容；返回（壳标题栏）关分区后右区回到最近添加 +
 * 听歌排行。Compact = Android 手机三分支：本地整页 / 分区整页 /
 * 一级页单列（sideItems + 最近添加与排行）。
 *
 * 桌面数据差异（0141 NOTES 缺口清单）：单网易云源（QQ/YT 分支不可
 * 达）；最近播放只读本机 PlayEventLog；歌手关注天数无本地记录恒不
 * 显示；专辑详情页未移植（行只展示不点开）；本地分区无导入实现。
 */
@Composable
fun LibraryScreen(
    state: AppState,
    topPadding: Dp,
    bottomPadding: Dp,
    pad: Boolean,
    onSectionTitle: (String) -> Unit = {},
) {
    val section = state.librarySection
    LaunchedEffect(section) { state.ensureLibrarySection(section) }
    // 分区标题追踪（Android 0120 第 4 项，与主页同款机制）：「最近
    // 添加」/「听歌排行」的页内标题上沿越过顶栏下沿即接管悬浮标题。
    val density = LocalDensity.current
    var recentTitleY by remember { mutableStateOf(Float.MAX_VALUE) }
    var recordTitleY by remember { mutableStateOf(Float.MAX_VALUE) }
    val topBarBottomPx = with(density) { topPadding.toPx() }
    val activeLibraryTitle by remember {
        derivedStateOf {
            when {
                recordTitleY <= topBarBottomPx -> "听歌排行"
                recentTitleY <= topBarBottomPx -> "最近添加"
                else -> "Library"
            }
        }
    }
    LaunchedEffect(activeLibraryTitle) { onSectionTitle(activeLibraryTitle) }

    Box(Modifier.fillMaxSize()) {
        if (pad) {
            Row(Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.weight(4f).fillMaxHeight(),
                    contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    librarySideItems(state) { state.librarySection = it }
                }
                Box(Modifier.weight(6f).fillMaxHeight()) {
                    when {
                        section == null -> BoxWithConstraints(Modifier.fillMaxSize()) {
                            val contentWidth = maxWidth.value - 48f
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                libraryRecentAndRankingItems(
                                    state, contentWidth, rankingColumns = 2,
                                    onRecentTitleY = { recentTitleY = it },
                                    onRecordTitleY = { recordTitleY = it },
                                )
                            }
                        }
                        section == LibrarySection.Local -> LocalLibraryContent(state, topPadding, bottomPadding)
                        else -> LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            librarySectionItems(state, section)
                        }
                    }
                }
            }
        } else if (section == LibrarySection.Local) {
            LocalLibraryContent(state, topPadding, bottomPadding)
        } else if (section != null) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                librarySectionItems(state, section)
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val contentWidth = maxWidth.value - 48f
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    librarySideItems(state) { state.librarySection = it }
                    libraryRecentAndRankingItems(
                        state, contentWidth, rankingColumns = 1,
                        onRecentTitleY = { recentTitleY = it },
                        onRecordTitleY = { recordTitleY = it },
                    )
                }
            }
        }
        // 上下边缘 32dp 淡出（与主页、歌单详情同款）。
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

/**
 * 资料库一级页左栏内容（Android librarySideItems 逐字移植）：等级块
 * （StatsPair）+ 六个分区入口。手机单列、Pad 左栏（4）、歌单详情主栏
 * （LibraryMasterPane）三处共用同一份实现。
 *
 * 桌面单源口径：effectiveStats 只可能是 NETEASE（源开）或 LOCAL
 * （源关）；BOTH/QQ 分支不可达。NETEASE 行的听歌时长点按在 Android
 * 进收听报告页、LOCAL 行的听歌时长进听歌统计页——两页均未移植，
 * onMinutesClick 传 null（StatCard 无点按态，不造假入口，见 NOTES）；
 * LOCAL 行的等级点按进等级详情页（已移植）。
 */
internal fun LazyListScope.librarySideItems(
    state: AppState,
    onOpenSection: (LibrarySection) -> Unit,
) {
    val loggedIn = state.profile != null
    val anyLoggedIn = loggedIn
    val localMode = !state.neteaseEnabled
    val effectiveStats = state.effectiveStatsSource()
    val likedCount = if (loggedIn) state.likedSongIds.size else 0
    val playlistCount = if (loggedIn) state.myPlaylists.size else 0
    val statsVisible = when (effectiveStats) {
        LibraryStatsSource.NETEASE -> loggedIn
        LibraryStatsSource.QQ -> false
        LibraryStatsSource.BOTH -> loggedIn
        LibraryStatsSource.LOCAL -> true
    }
    if (statsVisible) {
        item {
            when (effectiveStats) {
                LibraryStatsSource.NETEASE -> StatsPair(
                    level = state.neteaseLevel?.let { "Lv.$it" } ?: "—",
                    minutes = if (loggedIn) formatHours(state.estimatedListeningMinutes) else "—",
                    // 0148 ③：网易云听歌时长 → 收听报告页（周/年两档）。
                    onMinutesClick = { state.page = Page.NeteaseReport },
                    // 0136 第 4 条：估算徽章（网易云无权威总时长字段）。
                    minutesBadge = "估算",
                )
                else -> StatsPair(
                    level = "Lv.${state.localStats.level}",
                    minutes = state.localStats.minutes?.let { formatHours(it) } ?: "—",
                    // 0148 ③：本地听歌时长 → 听歌统计页（本机数据）。
                    onMinutesClick = { state.page = Page.ListeningStats },
                    onLevelClick = { state.page = Page.LevelDetail },
                    levelBadge = "beta",
                    // Android 是 ic_local_music  drawable；桌面未打包该
                    // 资源，用同语义的 Material 音符图标占位（视觉替换，
                    // 见 NOTES 平台差异）。
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                    },
                )
            }
        }
    }
    item {
        Spacer(Modifier.height(8.dp))
        TokiCardRow(
            Icons.Rounded.Star, "收藏",
            if (anyLoggedIn) "$likedCount 首" else "登录后查看",
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Liked) else state.openMine() }
    }
    item {
        TokiCardRow(
            Icons.Rounded.QueueMusic, "歌单",
            if (anyLoggedIn) "$playlistCount 个歌单" else "登录后查看",
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Playlists) else state.openMine() }
    }
    item {
        TokiCardRow(
            Icons.Rounded.Mic, "歌手",
            if (anyLoggedIn) "我关注的歌手" else "登录后查看",
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Artists) else state.openMine() }
    }
    item {
        TokiCardRow(
            Icons.Rounded.Album, "专辑",
            if (anyLoggedIn) "我收藏的专辑" else "登录后查看",
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Albums) else state.openMine() }
    }
    item {
        // 最近播放来自本机 PlayEventLog（全源），与登录无关——副文案
        // 恒显本地条数，点开也不再要求登录（Android 0124 第 22 项）。
        TokiCardRow(
            Icons.Rounded.MusicNote, "歌曲",
            "${state.recentSongs.size} 首最近播放",
        ) { if (anyLoggedIn || localMode || state.recentSongs.isNotEmpty()) onOpenSection(LibrarySection.Songs) else state.openMine() }
    }
    item {
        if (localMode) Spacer(Modifier.height(8.dp))
        TokiCardRow(
            Icons.Rounded.FolderOpen, "本地",
            "读取 NeteaseMusic / QQMusic 与 Device 的本地文件",
        ) { onOpenSection(LibrarySection.Local) }
    }
}

/**
 * 资料库一级页右栏内容（Android libraryRecentAndRankingItems 逐字
 * 移植）：「最近添加」歌单封面格 + 「听歌排行」。封面格走 GridCellMath
 * 钳制（COVER 128–200）；排行 Pad 右区 2 列（行格钳制上限 ROW_MAX），
 * 手机 1 列整幅。未登录时整块不出现（Android 口径）。
 */
internal fun LazyListScope.libraryRecentAndRankingItems(
    state: AppState,
    contentWidthDp: Float,
    rankingColumns: Int,
    onRecentTitleY: (Float) -> Unit,
    onRecordTitleY: (Float) -> Unit,
) {
    if (state.profile == null) return
    val myPlaylists = state.myPlaylists
    val record = state.record
    item {
        Box(
            Modifier.onGloballyPositioned { onRecentTitleY(it.positionInRoot().y) },
        ) { SectionTitle("最近添加") }
    }
    val coverColumns = LayoutMath.gridColumnsFor(contentWidthDp, LayoutMath.COVER_MIN_DP)
    val coverCellDp = LayoutMath.gridCellWidthDp(contentWidthDp, LayoutMath.COVER_MIN_DP, LayoutMath.COVER_MAX_DP)
    items(myPlaylists.chunked(coverColumns)) { pair ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            pair.forEach { playlist ->
                Column(
                    Modifier.width(coverCellDp.dp).clickable {
                        // 最近添加开歌单走 LibraryRecent 来源（1:4:5）。
                        state.page = Page.PlaylistDetail(playlist.id, PlaylistOrigin.LibraryRecent)
                    },
                ) {
                    Box(Modifier.width(coverCellDp.dp).aspectRatio(1f)) {
                        AsyncCover(
                            playlist.coverUrl,
                            Modifier.matchParentSize().clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TokiText(
                        playlist.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = fontFamilyForText(playlist.name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    item {
        Box(
            Modifier.onGloballyPositioned { onRecordTitleY(it.positionInRoot().y) },
        ) { SectionTitle("听歌排行") }
    }
    // 排行右侧显示播放次数（RecordItem.playCount），不显示时长。
    val top = record.take(10)
    if (rankingColumns <= 1) {
        itemsIndexed(top) { i, r ->
            LibraryRankingRow(state, r, i, top, horizontalPadding = 24.dp)
        }
    } else {
        val cellDp = LayoutMath.fixedColumnsCellWidthDp(contentWidthDp, rankingColumns, LayoutMath.ROW_MAX_DP)
        itemsIndexed(top.chunked(rankingColumns)) { rowIndex, pair ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                pair.forEachIndexed { j, r ->
                    Box(Modifier.width(cellDp.dp)) {
                        LibraryRankingRow(state, r, rowIndex * rankingColumns + j, top, horizontalPadding = 0.dp)
                    }
                }
            }
        }
    }
}

/** 听歌排行单行（手机整幅与 Pad 2 列共用；2 列时行内横向边距归 0）。 */
@Composable
private fun LibraryRankingRow(
    state: AppState,
    r: RecordItem,
    index: Int,
    top: List<RecordItem>,
    horizontalPadding: Dp,
) {
    SongRow(
        r.song, index,
        trailingText = "${r.playCount} 次",
        onOpenArtist = { state.openArtist(it) },
        onLongPress = { state.openSongActions(it) },
        horizontalPadding = horizontalPadding,
    ) {
        val playable = top.map { it.song }
        val idx = playable.indexOf(r.song)
        if (idx >= 0) state.playSongs(playable, idx, null, "听歌排行")
    }
}

/**
 * 资料库分区内容（Android librarySectionItems 逐字移植）：五个分区
 * （本地是独立组合、不在此列）一份两用——手机整页分区列表与 Pad
 * 右区（6）分区列表共用。桌面差异：无源置灰（blockedLabel）；行长按
 * 开歌曲操作面板（0141 节点 4 已接，与 Android 同落点），行点按播放
 * 的过滤集即全量列表。
 */
internal fun LazyListScope.librarySectionItems(
    state: AppState,
    section: LibrarySection?,
) {
    val onOpenArtist: (Long) -> Unit = { state.openArtist(it) }
    when (section) {
        LibrarySection.Liked -> {
            val likedSongs = state.likedSongs
            if (likedSongs.isEmpty() && state.qqFavSongs.isEmpty()) {
                item { LibraryEmptyText("还没有喜欢的歌曲，在播放器里点星标收藏") }
            } else {
                itemsIndexed(likedSongs) { i, song ->
                    SongRow(song, i, onOpenArtist = onOpenArtist, onLongPress = { state.openSongActions(it) }) {
                        val idx = likedSongs.indexOf(song)
                        if (idx >= 0) state.playSongs(likedSongs, idx, null, "收藏")
                    }
                }
                // 0148 ⑥：QQ 喜欢的歌曲（QQ 登录后同步，独立分组呈现，
                // 与网易云喜欢分开计数/播放队列）。
                if (state.qqFavSongs.isNotEmpty()) {
                    item {
                        TokiText(
                            "QQMusic 喜欢的歌曲",
                            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    itemsIndexed(state.qqFavSongs) { i, song ->
                        SongRow(song, i, onLongPress = { state.openSongActions(it) }) {
                            state.playSongs(state.qqFavSongs, i, null, "QQMusic 收藏")
                        }
                    }
                }
            }
        }
        LibrarySection.Playlists -> {
            val groups = PlaylistGrouping.group(state.myPlaylists, state.profile?.uid ?: 0)
            if (groups.all { it.value.isEmpty() } && state.qqPlaylists.isEmpty()) {
                item { LibraryEmptyText("还没有歌单") }
            } else {
                groups.forEach { (group, list) ->
                    if (list.isEmpty()) return@forEach
                    item {
                        TokiText(
                            PlaylistGrouping.title(group),
                            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(list) { playlist ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { state.page = Page.PlaylistDetail(playlist.id, PlaylistOrigin.Library) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(56.dp)) {
                                AsyncCover(
                                    playlist.coverUrl,
                                    Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                TokiText(
                                    playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = fontFamilyForText(playlist.name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TokiText(
                                    "${playlist.trackCount} 首 · ${playlist.creatorName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                // 0148 ⑥：QQ 歌单（自建 + 收藏，QQ 登录后同步），独立
                // 分组；点开走 PlaylistDetailRoute 的 QQ 分支取歌。
                if (state.qqPlaylists.isNotEmpty()) {
                    item {
                        TokiText(
                            "QQMusic 歌单",
                            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(state.qqPlaylists) { playlist ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { state.page = Page.PlaylistDetail(playlist.id, PlaylistOrigin.Library) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(56.dp)) {
                                AsyncCover(
                                    playlist.coverUrl,
                                    Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                TokiText(
                                    playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = fontFamilyForText(playlist.name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TokiText(
                                    "${playlist.trackCount} 首 · ${playlist.creatorName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        LibrarySection.Artists -> {
            val artists = state.artists
            if (artists.isEmpty()) {
                item { LibraryEmptyText("还没有关注的歌手") }
            } else {
                items(artists) { artist ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { state.openArtist(artist.id) }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Avatar(artist.picUrl, 48)
                        Column(Modifier.weight(1f)) {
                            TokiText(
                                artist.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = fontFamilyForText(artist.name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            // 关注天数（Android followDaysLabel 逐值）：只对
                            // 有本地关注记录且非补记（seeded）的歌手显示
                            // 「ID {id} · 已关注 X 天」；补记批次的关注时刻
                            // 不是真实时刻，不显天数（0136 第 4 条口径，
                            // 0141 节点 4 接真记录后结清原差异 #24）。
                            val followMs = state.artistFollowTimeMs(artist.id)
                            val daysLabel = if (followMs > 0L && !state.artistFollowSeeded(artist.id)) {
                                "已关注 ${followDays(followMs, System.currentTimeMillis())} 天"
                            } else {
                                null
                            }
                            TokiText(
                                if (daysLabel != null) "ID ${artist.id} · $daysLabel" else "ID ${artist.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        LibrarySection.Albums -> {
            val albums = state.albums
            if (albums.isEmpty()) {
                item { LibraryEmptyText("还没有收藏的专辑") }
            } else {
                items(albums) { album -> AlbumRow(state, album) }
            }
        }
        LibrarySection.Songs -> {
            val recent = state.recentSongs
            if (recent.isEmpty()) {
                item { LibraryEmptyText("还没有播放过歌曲") }
            } else {
                itemsIndexed(recent) { i, song ->
                    SongRow(song, i, onOpenArtist = onOpenArtist, onLongPress = { state.openSongActions(it) }) {
                        val idx = recent.indexOf(song)
                        if (idx >= 0) state.playSongs(recent, idx, null, "歌曲")
                    }
                }
            }
        }
        else -> {}
    }
}

/** 分区空态文案（Android 各分区同款：h24/v16、bodyMedium、变淡色）。 */
@Composable
private fun LibraryEmptyText(text: String) {
    TokiText(
        text,
        Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AlbumRow(state: AppState, album: Album) {
    // 专辑详情页已随 0141 节点 4 落地（AlbumDetailScreen）：行可点进入。
    Row(
        Modifier.fillMaxWidth().clickable { state.openAlbum(album.id) }
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncCover(
            album.coverUrl,
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            TokiText(
                album.name,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = fontFamilyForText(album.name),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOf(
                album.artistText,
                if (album.trackCount > 0) "${album.trackCount} 首" else "",
            ).filter { it.isNotBlank() }.joinToString(" · ")
            TokiText(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = fontFamilyForText(subtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 本地分区（0148 任务 3 ② 落地）：选文件夹递归扫描音频文件（mp3 /
 * flac / wav / ogg / m4a / aac），读标签/封面/内嵌歌词登记进
 * LocalLibraryStore，分区列出全部本地歌曲（点击播放、长按操作菜单）。
 * Android 的三桶（NeteaseMusic / QQMusic / Device）是 Android 文件
 * 布局专有概念，桌面统一为「导入文件夹」一个入口（见 NOTES 平台
 * 差异）。扫描在 IO 线程跑，完成后经 AppState.localSongs 刷新列表。
 */
@Composable
private fun LocalLibraryContent(state: AppState, topPadding: Dp, bottomPadding: Dp) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var scanNote by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    TokiText(
                        "本地歌曲 ${state.localSongs.size} 首",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TokiText(
                        scanNote ?: "导入后保存在本机，离线可播",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    Modifier.clip(RoundedCornerShape(percent = 50))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(enabled = !scanning) {
                            scanning = true
                            scanNote = null
                            scope.launch {
                                val dir = withContext(Dispatchers.IO) {
                                    runCatching {
                                        var picked: java.io.File? = null
                                        javax.swing.SwingUtilities.invokeAndWait {
                                            val chooser = javax.swing.JFileChooser().apply {
                                                fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
                                                dialogTitle = "选择音乐文件夹"
                                            }
                                            if (chooser.showOpenDialog(null) ==
                                                javax.swing.JFileChooser.APPROVE_OPTION
                                            ) {
                                                picked = chooser.selectedFile
                                            }
                                        }
                                        picked
                                    }.getOrNull()
                                }
                                if (dir == null) {
                                    scanning = false
                                } else {
                                    val (added, total) = withContext(Dispatchers.IO) {
                                        com.tokimusic.desktop.data.local.LocalScanner
                                            .scanFolder(state.localStore, dir)
                                    }
                                    state.refreshLocalSongs()
                                    scanning = false
                                    scanNote = "扫描了 $total 个音频文件，新增 $added 首"
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    TokiText(
                        if (scanning) "扫描中…" else "导入文件夹",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
        if (state.localSongs.isEmpty()) {
            item { LibraryEmptyText("还没有导入本地歌曲。点「导入文件夹」选择存放音乐的文件夹。") }
        } else {
            itemsIndexed(state.localSongs) { i, song ->
                SongRow(song, onLongPress = { state.openSongActions(it) }) {
                    state.playSongs(state.localSongs, i)
                }
            }
        }
    }
}

/**
 * 歌单详情三栏主栏（Android LibraryMasterPane 逐字移植）：从资料库
 * 进入歌单详情时，2 号栏只放音乐等级块 + 六个分区入口（与资料库
 * Pad 左栏同一份 librarySideItems），不放歌单与听歌排行。点入口
 * 回调 onOpenSection（外层据此退出详情、打开对应分区）。
 * 自身 LazyColumn：contentPadding top 8 / bottom 24（外层再给
 * top = 壳 topPadding 的 modifier）。
 */
@Composable
fun LibraryMasterPane(
    state: AppState,
    modifier: Modifier = Modifier,
    onOpenSection: (LibrarySection) -> Unit,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        librarySideItems(state, onOpenSection)
    }
}

/**
 * 等级 + 听歌时长一对（Android StatsPair 逐字移植）：裸露大字号数字
 * + 下方副标题，无卡框；BOTH/LOCAL 模式下等级值前面带 28dp 源图标
 * （leadingIcon 槽）。标签后的小徽章与悬浮标题栏 titleBadge 同款。
 */
@Composable
private fun StatsPair(
    level: String,
    minutes: String,
    onMinutesClick: (() -> Unit)? = null,
    onLevelClick: (() -> Unit)? = null,
    minutesBadge: String? = null,
    levelBadge: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier.fillMaxWidth().padding(24.dp),
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            StatCard(
                "音乐等级", level, Modifier.fillMaxWidth(),
                onClick = onLevelClick,
                labelBadge = levelBadge,
                leadingIcon = leadingIcon,
            )
        }
        StatCard("听歌时长", minutes, Modifier.weight(1f), onClick = onMinutesClick, labelBadge = minutesBadge)
    }
}

/** 无卡框的统计块：headlineLarge 大数字 + bodySmall 副标题（+ 可选徽章）。 */
@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    labelBadge: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val click = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(modifier.then(click)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (leadingIcon != null) leadingIcon()
            TokiText(value, style = MaterialTheme.typography.headlineLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TokiText(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (labelBadge != null) {
                Box(
                    Modifier.clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    TokiText(
                        labelBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
