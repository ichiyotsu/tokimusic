package com.tokimusic.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import com.tokimusic.app.data.model.Playlist
import com.tokimusic.app.data.model.PlaylistGroup
import com.tokimusic.app.data.model.RecordItem
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tokimusic.app.R
import com.tokimusic.app.data.local.LocalBucket
import com.tokimusic.app.data.local.displayName
import com.tokimusic.app.data.AppStrings
import com.tokimusic.app.data.local.localBucketOf
import com.tokimusic.app.data.model.Album
import com.tokimusic.app.data.model.Song
import com.tokimusic.app.data.model.Artist
import com.tokimusic.app.data.model.MusicSource
import com.tokimusic.app.ui.GridCellBounds
import com.tokimusic.app.ui.MineUiState
import com.tokimusic.app.ui.SourceStats
import com.tokimusic.app.ui.fixedColumnsCellWidthDp
import com.tokimusic.app.ui.gridCellWidthDp
import com.tokimusic.app.ui.gridColumnsFor
import com.tokimusic.app.ui.AppViewModel
import com.tokimusic.app.ui.LOCAL_DOWNLOAD_PLAYLIST_ID
import com.tokimusic.app.ui.LOCAL_NETEASE_PLAYLIST_ID
import com.tokimusic.app.ui.LOCAL_QQ_PLAYLIST_ID
import com.tokimusic.app.ui.components.Avatar
import com.tokimusic.app.ui.components.LocalBadgeBackground
import com.tokimusic.app.ui.components.NeteaseBadgeBackground
import com.tokimusic.app.ui.components.QqBadgeBackground
import com.tokimusic.app.ui.components.TokiCardRow
import com.tokimusic.app.ui.components.SectionTitle
import com.tokimusic.app.ui.components.SongRow
import com.tokimusic.app.ui.components.SourceBadge
import com.tokimusic.app.ui.components.formatHours
import com.tokimusic.app.ui.components.resolveArtistTap
import com.tokimusic.app.ui.theme.tokiPageColor
import com.tokimusic.app.ui.components.TokiText

// Round 3 item 2: lifted to TokiMusicApp (with playlistId) so second-level
// pages get the floating OverlayTitleHeader; was private + internal state.
// 0.1.13 第 24 项：“艺人”改名“歌手”。
// 0.1.20 第 7 项：新增「本地」分区（读取网易云/QQ 本地文件并解密导入）。
enum class LibrarySection(@StringRes val titleRes: Int) { Liked(R.string.library_liked), Playlists(R.string.library_playlists), Artists(R.string.library_artists), Albums(R.string.library_albums), Songs(R.string.library_songs), Local(R.string.library_local) }

/** 0.1.13 第 23 项：资料库等级 / 听歌时长的显示源——两源都开时默认全部（BOTH），单源时只显示该源，无源时显示本地。 */
enum class LibraryStatsSource { NETEASE, QQ, BOTH, LOCAL }

/**
 * 0.1.13 第 23 项：按源开关解析实际显示的统计源（纯函数，可单测）——
 * 两源都开时按 requested（NETEASE / QQ / BOTH）；只开一源时强制该源；
 * 都不开时本地。
 */
fun resolveLibraryStatsSource(neteaseEnabled: Boolean, qqEnabled: Boolean, requested: LibraryStatsSource): LibraryStatsSource {
    if (!neteaseEnabled && !qqEnabled) return LibraryStatsSource.LOCAL
    if (neteaseEnabled && !qqEnabled) return LibraryStatsSource.NETEASE
    if (!neteaseEnabled && qqEnabled) return LibraryStatsSource.QQ
    return requested
}

/**
 * 资料库页：大标题 + 右上头像（点进设置），5 行深灰卡片
 * （喜爱歌曲 / 播放列表 / 艺人 / 专辑 / 歌曲），最近添加双列封面，
 * 下方接听歌排行与统计（原“我的”页的资料部分并入此处）。
 */
@Composable
fun LibraryScreen(
    vm: AppViewModel,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    // 本轮（0136）第 9 条：「最近添加」封面格专用的打开回调——非空
    // 时最近添加走它（外层据此以 LibraryRecent 来源打开详情、Pad
    // 上呈 1:4:5 封面栏布局）；为空时回退 onOpenPlaylist（原行为）。
    // 只影响最近添加格，听歌排行与各分区内的歌单打开不走它。
    onOpenRecentPlaylist: ((Long) -> Unit)? = null,
    // Round 3 item 2: controlled component — the open section lives in
    // TokiMusicApp so the floating title + back chip can drive it.
    section: LibrarySection?,
    onOpenSection: (LibrarySection) -> Unit,
    onCloseSection: () -> Unit,
    // Round 3 item 13: "听歌时长" stat opens the listening-stats page.
    onOpenListeningStats: () -> Unit = {},
    // 本轮（0124）第 15b 项：TokiMusic 等级块点入等级详情页。
    onOpenLevelDetail: () -> Unit = {},
    // 0.1.17 第 17 项：网易云听歌时长入口打开收听报告页（周/月/年）。
    onOpenNeteaseReport: () -> Unit = {},
    // Round 3 item 12: artist rows open the artist page, album rows open
    // the album detail page; song-row artist names are artist entries too.
    onOpenArtist: (Long) -> Unit = {},
    onOpenAlbum: (Long) -> Unit = {},
    // 0.1.13 第 23 项：等级 / 听歌时长的显示源。0.1.15 第 17 项：头像左侧
    // 的统计源下拉框已删，统计固定显示“全部”（两源都开时同时显示；单源时
    // 按源开关强制，见 resolveLibraryStatsSource）。
    // 0.1.15 资料库同步：QQ 关注歌手按 mid 进 QQ 歌手页（与主页 /
    // 歌单页同款 onOpenQqArtist）。
    onOpenQqArtist: (String) -> Unit = {},
    // 0.1.20 第 4 项：与主页同款的分区标题追踪——「最近添加」/「听歌
    // 排行」的页内标题滑到顶栏下方时，悬浮标题跟随切换（默认「资料库」）。
    onSectionTitle: (String) -> Unit = {},
    // 本轮（0132）第 10 条：Pad 资料库一级页 4:6 分栏（左等级 + 六
    // 入口、右歌单 + 听歌排行 2 列）。分区页与本地页不分栏。
    pad: Boolean = false,
) {
    val profile by vm.profile.collectAsState()
    val mine by vm.mine.collectAsState()
    val myPlaylists by vm.myPlaylists.collectAsState()
    val likedSongs by vm.likedSongs.collectAsState()
    val artists by vm.artists.collectAsState()
    val albums by vm.albums.collectAsState()
    val qqLibrary by vm.qqLibrary.collectAsState()
    val neteaseEnabled by vm.neteaseEnabled.collectAsState()
    val qqEnabled by vm.qqEnabled.collectAsState()
    val youtubeEnabled by vm.youtubeEnabled.collectAsState()
    val qqLoggedIn by vm.qqLoggedIn.collectAsState()
    val localStats by vm.localStats.collectAsState()
    // 0.1.13 第 23 项：按源开关解析实际显示的统计源；两源都开时
    // 歌单 / 歌曲行显示源徽标。
    val effectiveStats = resolveLibraryStatsSource(neteaseEnabled, qqEnabled, LibraryStatsSource.BOTH)
    val showSourceBadge = effectiveStats == LibraryStatsSource.BOTH
    // 0.1.13 第 23 项：本地模式下刷新本地时长。
    // 0.1.17 第 14 项：QQ 那行改成 tokimusic 行后，BOTH / QQ 档位也显示
    // 本地累计时长，刷新条件放宽到非网易云单源档位。
    LaunchedEffect(effectiveStats) { if (effectiveStats != LibraryStatsSource.NETEASE) vm.refreshLocalStats() }
    // Loading follows the section (and the section's selected source —
    // see the LaunchedEffect(section, sectionSource) below, placed after
    // sectionSource is computed); back handling lives in TokiMusicApp (so
    // a playlist opened from a section still closes the playlist first).
    // 0.1.15 资料库同步：QQ 登录后拉一次资料库（歌单 / 喜欢的歌曲 /
    // 关注歌手），与网易云列表合并展示；未登录或 euin 拿不到时各路
    // 为空，页面只显示网易云内容。
    LaunchedEffect(qqLoggedIn) { if (qqLoggedIn) vm.loadQqLibrary() }
    // 合并后的三组列表（QQ 排在网易云后面；播放 / 点按都以合并列表为准，
    // 下标不再与单源列表对齐）。
    val allLikedSongs = likedSongs + (qqLibrary?.favSongs ?: emptyList())
    val allPlaylists = myPlaylists + (qqLibrary?.playlists ?: emptyList())
    val allArtists = artists + (qqLibrary?.followedArtists ?: emptyList())
    // 本轮（0124）第 20 项：分区内容按顶栏切换器选中的源取数（单源，
    // 与搜索页同规则）。YouTubeMusic 无账号资料库 → 空列表走各分区
    // 的标准空态；QQ 收藏专辑未同步 → 同样空态。合并列表只留给资料
    // 库主页卡片的计数/副标题。
    val librarySource by vm.librarySource.collectAsState()
    val sectionSource = vm.effectiveLibrarySource(librarySource)
    val sectionLikedSongs = when (sectionSource) {
        MusicSource.QQ -> qqLibrary?.favSongs ?: emptyList()
        MusicSource.YOUTUBEMUSIC -> emptyList()
        else -> likedSongs
    }
    val sectionPlaylists = when (sectionSource) {
        MusicSource.QQ -> qqLibrary?.playlists ?: emptyList()
        MusicSource.YOUTUBEMUSIC -> emptyList()
        else -> myPlaylists
    }
    val sectionArtists = when (sectionSource) {
        MusicSource.QQ -> qqLibrary?.followedArtists ?: emptyList()
        MusicSource.YOUTUBEMUSIC -> emptyList()
        else -> artists
    }
    val sectionAlbums = when (sectionSource) {
        MusicSource.NETEASE -> albums
        else -> emptyList()
    }
    // 本轮（0127）第 16 条 a：分区加载跟随「分区 × 当前源」——原先进入
    // 分区只按分区加载网易云数据（歌手只 loadArtists），QQ 资料库只靠
    // LaunchedEffect(qqLoggedIn) 在组合时拉一次，失败/未登录时机不对
    // 就整场为空且切源不补拉，用户切到 QQ 只看到空态/旧观感。现在进
    // 分区或在分区内切源都按当前源补拉（VM 侧 loaded 守卫使重复调用
    // 廉价，失败保持未 loaded、下次进入/切源自动重试）。
    LaunchedEffect(section, sectionSource) {
        when (section) {
            LibrarySection.Liked -> {
                vm.loadLikedSongs()
                if (sectionSource == MusicSource.QQ) vm.loadQqLibrary()
            }
            LibrarySection.Playlists -> if (sectionSource == MusicSource.QQ) vm.loadQqLibrary()
            LibrarySection.Artists -> when (sectionSource) {
                MusicSource.QQ -> vm.loadQqLibrary()
                MusicSource.YOUTUBEMUSIC -> {}
                else -> vm.loadArtists()
            }
            LibrarySection.Albums -> vm.loadAlbums()
            else -> {}
        }
    }
    // 0.1.21 口径（覆盖 0.1.20 第 9 项的隐藏规则）：资料库正常显示——
    // 歌单与曲目照常全量展示，不因关源/本地模式隐藏；门控只落在播放
    // 上（关源且无本地文件的歌置灰标注、不可点播、不联网取址，见
    // AppViewModel.songBlockedLabel 与各分区函数的 blockedLabel）。
    // 0.1.20 第 9 项修的是「本地模式仍连接 QQ」——连接层已由 VM 的
    // 会话/加载门控收口，展示层不再靠隐藏兜底。
    val localMode = !neteaseEnabled && !qqEnabled && !youtubeEnabled
    // 0.1.20 第 4 项：分区标题追踪（与主页 HomeScreen 同款机制：标题
    // 上沿越过顶栏下沿即接管悬浮标题；hazeSource 的条件接法在
    // TokiMusicApp 侧，与主页共用同一套，不重蹈无条件接源的覆辙）。
    val density = androidx.compose.ui.platform.LocalDensity.current
    var recentTitleY by remember { mutableStateOf(Float.MAX_VALUE) }
    var recordTitleY by remember { mutableStateOf(Float.MAX_VALUE) }
    val topBarBottomPx = with(density) { topPadding.toPx() }
    // 0127 第 9 条：标题文案先在组合作用域解析（derivedStateOf 内不能调 stringResource）。
    val sectionTitleRanking = stringResource(R.string.library_ranking)
    val sectionTitleRecent = stringResource(R.string.library_recently_added)
    val sectionTitleLibrary = stringResource(R.string.library_title)
    val activeLibraryTitle by remember {
        androidx.compose.runtime.derivedStateOf {
            when {
                recordTitleY <= topBarBottomPx -> sectionTitleRanking
                recentTitleY <= topBarBottomPx -> sectionTitleRecent
                else -> sectionTitleLibrary
            }
        }
    }
    LaunchedEffect(activeLibraryTitle) { onSectionTitle(activeLibraryTitle) }
    // 本轮（0136）第 8 条：以下统计量从一级页分支提升到分支外——
    // Pad 主从布局下左栏（等级 + 六入口）在分区打开时也要渲染，
    // 不再只属于「无分区」分支。口径与原一级页分支内逐字一致。
    val loggedIn = profile != null
    // 0.1.15 资料库同步：任一源登录即可进资料库各栏；只登录 QQ 时
    // 网易云计数为 0、QQ 计数来自已拉取的资料库（拉取前为 0）。
    val anyLoggedIn = loggedIn || qqLoggedIn
    val likedCount = (if (loggedIn) mine.likeCount else 0) + (qqLibrary?.favSongs?.size ?: 0)
    val playlistCount = (if (loggedIn) mine.playlistCount else 0) + (qqLibrary?.playlists?.size ?: 0)
    // 0.1.13 第 23 项：等级 / 听歌时长按源显示——网易云用 mine.level /
    // mine.estimatedListeningMinutes；本地模式用 tokimusic 的本地时长
    // （Lv.1）。0.1.17 第 14 项：QQ 那行（QQ icon + 等级 + 听歌时长，
    // QQ 无时长接口、时长恒为“—”）换成 tokimusic 行——本机累计听歌时长
    // （PlaybackStatsStore.totalMinutes），点它打开听歌时长页；两源
    // 都开时第二行是 tokimusic 行，单 QQ 档位也只显示这一行。
    // 显示条件：网易云源需登录网易云，QQ 源需登录 QQ，本地模式总显示。
    val statsVisible = when (effectiveStats) {
        LibraryStatsSource.NETEASE -> loggedIn
        LibraryStatsSource.QQ -> qqLoggedIn
        LibraryStatsSource.BOTH -> loggedIn || qqLoggedIn
        LibraryStatsSource.LOCAL -> true
    }
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    // 第三轮第 14 项：列表上下边缘 32dp 淡出（与主页、歌单详情同款）。
    Box(Modifier.fillMaxSize()) {
    if (pad) {
        // 本轮（0136）第 8 条：Pad 主从布局——左栏（4）恒为一级页
        // 左栏（等级 + 六入口，不随分区动），右区（6）随分区切换：
        // 无分区 = 最近添加 + 听歌排行（0132 第 10 条原右栏内容）；
        // 有分区 = 该分区内容直接在右区打开（本地页是独立组合、
        // 同样进右区），不再整页跳转。导航语义：点左栏另一入口即
        // 换右区内容；返回（顶栏返回钮/系统返回，外层处理）关分区
        // 后右区回到最近添加 + 听歌排行。手机走下方原三分支不变。
        Row(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.weight(4f).fillMaxHeight(),
                contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                librarySideItems(vm, statsVisible, effectiveStats, mine, localStats, loggedIn, anyLoggedIn, localMode, likedCount, playlistCount, onOpenLevelDetail, onOpenListeningStats, onOpenNeteaseReport, onOpenSection, onOpenSettings)
            }
            Box(Modifier.weight(6f).fillMaxHeight()) {
                when {
                    section == null -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        libraryRecentAndRankingItems(vm, myPlaylists, mine.record, loggedIn, showSourceBadge, screenWidthDp * 0.6f - 48f, 2, onOpenRecentPlaylist ?: onOpenPlaylist, onOpenArtist, { recentTitleY = it }, { recordTitleY = it })
                    }
                    section == LibrarySection.Local -> LocalLibraryPage(vm, topPadding, bottomPadding, onOpenPlaylist)
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        librarySectionItems(section, sectionLikedSongs, sectionPlaylists, sectionArtists, sectionAlbums, mine.recent, profile?.uid ?: 0, sectionSource, showSourceBadge, vm, onOpenArtist, onOpenQqArtist, onOpenAlbum, onOpenPlaylist)
                    }
                }
            }
        }
    } else if (section == LibrarySection.Local) {
        // 0.1.20 第 7 项：本地页是独立组合（要 SAF/权限启动器与订阅），
        // 不走下面的 LazyListScope 分区函数。
        LocalLibraryPage(vm, topPadding, bottomPadding, onOpenPlaylist)
    } else if (section != null) {
    // 本轮（0124）第 1 项：自研回弹已移除，列表回到平台默认 overscroll。
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 页内大标题已删（第二轮第 3 项）：标题走 TokiUI 悬浮模糊标题，
        // 头像入口在标题行右侧（见 TokiMusicApp）。
        // Round 3 item 2: no in-page back row — the floating header
        // (OverlayTitleHeader) carries the back chip + title now.
        librarySectionItems(section, sectionLikedSongs, sectionPlaylists, sectionArtists, sectionAlbums, mine.recent, profile?.uid ?: 0, sectionSource, showSourceBadge, vm, onOpenArtist, onOpenQqArtist, onOpenAlbum, onOpenPlaylist)
    }
    } else {
        // 手机一级页单列（统计量已提升到分支外，见 Box 前的注释）。
        // 本轮（0136）第 8 条：Pad 分支已移到上方 if (pad) 主从布局，
        // 此处只剩手机路径，内容与原单列逐字一致。
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            librarySideItems(vm, statsVisible, effectiveStats, mine, localStats, loggedIn, anyLoggedIn, localMode, likedCount, playlistCount, onOpenLevelDetail, onOpenListeningStats, onOpenNeteaseReport, onOpenSection, onOpenSettings)
            libraryRecentAndRankingItems(vm, myPlaylists, mine.record, loggedIn, showSourceBadge, (screenWidthDp - 48).toFloat(), 1, onOpenRecentPlaylist ?: onOpenPlaylist, onOpenArtist, { recentTitleY = it }, { recordTitleY = it })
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


/**
 * 资料库分区内容（本轮 0136 第 8 条从 LibraryScreen 的整页分区
 * LazyColumn 抽出）：五个分区（本地页是独立组合、不在此列）的
 * LazyListScope 内容一份两用——手机整页分区列表与 Pad 右区（6）
 * 分区列表共用，内容与行为逐字一致。
 */
internal fun LazyListScope.librarySectionItems(
    section: LibrarySection?,
    sectionLikedSongs: List<Song>,
    sectionPlaylists: List<Playlist>,
    sectionArtists: List<Artist>,
    sectionAlbums: List<Album>,
    recentSongs: List<Song>,
    profileUid: Long,
    sectionSource: MusicSource,
    showSourceBadge: Boolean,
    vm: AppViewModel,
    onOpenArtist: (Long) -> Unit,
    onOpenQqArtist: (String) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
) {
    when (section) {
        LibrarySection.Liked -> likedSongsSection(sectionLikedSongs, { id -> resolveArtistTap(sectionLikedSongs, id, onOpenArtist, onOpenQqArtist) }, false, onLongPressSong = { vm.openSongActions(it) }, blockedLabel = { vm.songBlockedLabel(it) }) { song ->
            val playable = sectionLikedSongs.filter { vm.songBlockedLabel(it) == null }
            val idx = playable.indexOf(song)
            if (idx >= 0) vm.play(playable, idx, AppStrings.getOrFallback(R.string.library_liked, "收藏"))
        }
        LibrarySection.Playlists -> playlistsSection(sectionPlaylists, profileUid, false, onOpenPlaylist)
        LibrarySection.Artists -> artistsSection(
            sectionArtists,
            onOpenArtist,
            onOpenQqArtist,
            followDaysLabel = { artist ->
                // 本轮（0127）第 16 条 b：关注天数只对 NeteaseMusic
                // 显示——数据来自 app 本地记录的关注时间（网易云
                // sublist 不提供关注时间戳，0.1.18 第 21 项起本地
                // 记录/首见补记）；无记录（0）时不显示，绝不编造。
                // QQ/YouTubeMusic 恒不显示。
                if (sectionSource == MusicSource.NETEASE) {
                    val followMs = vm.artistFollowTimeMs(artist.id)
                    // 本轮（0136）第 4 条：与歌手页同口径——补记
                    // （seeded）的记录不是真实关注时刻，不显示天数。
                    if (followMs > 0L && !vm.artistFollowSeeded(artist.id)) AppStrings.getOrFallback(R.string.library_followed_days, "已关注 %1\$d 天", com.tokimusic.app.ui.artist.followDays(followMs, System.currentTimeMillis())) else null
                } else {
                    null
                }
            },
        )
        LibrarySection.Albums -> albumsSection(sectionAlbums, onOpenAlbum)
        LibrarySection.Songs -> songsSection(recentSongs, { id -> resolveArtistTap(recentSongs, id, onOpenArtist, onOpenQqArtist) }, showSourceBadge, onLongPressSong = { vm.openSongActions(it) }, blockedLabel = { vm.songBlockedLabel(it) }) { song ->
            val playable = recentSongs.filter { vm.songBlockedLabel(it) == null }
            val idx = playable.indexOf(song)
            if (idx >= 0) vm.play(playable, idx, AppStrings.getOrFallback(R.string.library_songs, "歌曲"))
        }
        else -> {}
    }
}

/**
 * 资料库一级页左栏内容（本轮 0132 第 10 条抽出）：等级块（StatsPair）
 * + 六个分区入口。手机单列、Pad 左栏（4）、歌单详情三栏主栏
 * （第 3 条，LibraryMasterPane）三处共用同一份实现。
 */
internal fun LazyListScope.librarySideItems(
    vm: AppViewModel,
    statsVisible: Boolean,
    effectiveStats: LibraryStatsSource,
    mine: MineUiState,
    localStats: SourceStats,
    loggedIn: Boolean,
    anyLoggedIn: Boolean,
    localMode: Boolean,
    likedCount: Int,
    playlistCount: Int,
    onOpenLevelDetail: () -> Unit,
    onOpenListeningStats: () -> Unit,
    onOpenNeteaseReport: () -> Unit,
    onOpenSection: (LibrarySection) -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (statsVisible) {
        item {
            when (effectiveStats) {
                LibraryStatsSource.NETEASE -> StatsPair(
                    level = if (loggedIn) mine.level?.let { "Lv.$it" } ?: "—" else "—",
                    minutes = if (loggedIn) formatHours(mine.estimatedListeningMinutes) else "—",
                    // 0.1.17 第 17 项：网易云行点听歌时长进收听报告页。
                    onMinutesClick = onOpenNeteaseReport,
                    // 本轮（0136）第 4 条：估算徽章（见 StatsPair 注释）。
                    minutesBadge = stringResource(R.string.library_estimate_badge),
                )
                LibraryStatsSource.QQ -> StatsPair(
                    level = "Lv.${localStats.level}",
                    minutes = localStats.minutes?.let { formatHours(it) } ?: "—",
                    onMinutesClick = onOpenListeningStats,
                    onLevelClick = onOpenLevelDetail,
                    levelBadge = "beta",
                    leadingIconRes = R.drawable.ic_local_music,
                )
                LibraryStatsSource.LOCAL -> StatsPair(
                    level = "Lv.${localStats.level}",
                    minutes = localStats.minutes?.let { formatHours(it) } ?: "—",
                    // 0.1.17 第 14 项补：本地模式的 tokimusic 行同样点进听歌时长页。
                    onMinutesClick = onOpenListeningStats,
                    onLevelClick = onOpenLevelDetail,
                    levelBadge = "beta",
                    leadingIconRes = R.drawable.ic_local_music,
                )
                LibraryStatsSource.BOTH -> Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StatsPair(
                        level = if (loggedIn) mine.level?.let { "Lv.$it" } ?: "—" else "—",
                        minutes = if (loggedIn) formatHours(mine.estimatedListeningMinutes) else "—",
                        // 0.1.17 第 17 项：网易云行点听歌时长进收听报告页。
                        onMinutesClick = onOpenNeteaseReport,
                        leadingIconRes = R.drawable.ic_source_netease,
                        modifier = Modifier.fillMaxWidth(),
                        // 本轮（0136）第 4 条：估算徽章（见 StatsPair 注释）。
                        minutesBadge = stringResource(R.string.library_estimate_badge),
                    )
                    StatsPair(
                        level = "Lv.${localStats.level}",
                        minutes = localStats.minutes?.let { formatHours(it) } ?: "—",
                        onMinutesClick = onOpenListeningStats,
                        onLevelClick = onOpenLevelDetail,
                        levelBadge = "beta",
                        leadingIconRes = R.drawable.ic_local_music,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    // 0.1.21：分区卡照常显示（不再按本地模式整组隐藏）；本地模式
    // 下也可进入（展示用既有本地状态数据，播放受门控）。
    item {
        Spacer(Modifier.height(8.dp))
        // 0.1.17 第 8 项：Monet 已删——五个分区卡不再按色板取色，
        // 用默认 surfaceContainer 底色。
        TokiCardRow(
            Icons.Rounded.Star, stringResource(R.string.library_liked),
            if (anyLoggedIn) stringResource(R.string.library_liked_count, likedCount) else stringResource(R.string.common_login_to_view),
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Liked) else onOpenSettings() }
    }
    item {
        TokiCardRow(
            Icons.Rounded.QueueMusic, stringResource(R.string.library_playlists),
            if (anyLoggedIn) stringResource(R.string.library_playlist_count, playlistCount) else stringResource(R.string.common_login_to_view),
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Playlists) else onOpenSettings() }
    }
    item {
        TokiCardRow(
            // 0.1.13 第 24 项：“艺人”改名“歌手”。
            Icons.Rounded.Mic, stringResource(R.string.library_artists),
            if (anyLoggedIn) stringResource(R.string.library_my_artists) else stringResource(R.string.common_login_to_view),
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Artists) else onOpenSettings() }
    }
    item {
        TokiCardRow(
            Icons.Rounded.Album, stringResource(R.string.library_albums),
            if (anyLoggedIn) stringResource(R.string.library_my_albums) else stringResource(R.string.common_login_to_view),
        ) { if (anyLoggedIn || localMode) onOpenSection(LibrarySection.Albums) else onOpenSettings() }
    }
    item {
        // 本轮（0124）第 22 项：最近播放来自本机 PlayEventLog（全源），
        // 与登录无关——副文案恒显本地条数，点开也不再要求登录。
        TokiCardRow(
            Icons.Rounded.MusicNote, stringResource(R.string.library_songs),
            stringResource(R.string.library_recent_count, mine.recent.size),
        ) { if (anyLoggedIn || localMode || mine.recent.isNotEmpty()) onOpenSection(LibrarySection.Songs) else onOpenSettings() }
    }
    // 0.1.20 第 7 项：本地入口卡（所有模式都显示；本地模式下它是
    // 唯一的分区卡）。副文案是已导入首数。本轮按用户口径改名
    // 「本地」（原「导入本地歌曲」）；导入动作收进二级页页首。
    item {
        if (localMode) Spacer(Modifier.height(8.dp))
        val localCount by vm.localTracks.collectAsState()
        TokiCardRow(
            Icons.Rounded.FolderOpen, stringResource(R.string.library_local),
            if (localCount.isEmpty()) stringResource(R.string.library_local_desc) else stringResource(R.string.library_local_imported, localCount.size),
        ) { onOpenSection(LibrarySection.Local) }
    }
}

/**
 * 资料库一级页右栏内容（本轮 0132 第 10 条抽出）：「最近添加」歌单
 * 封面格 + 「听歌排行」。封面格走第 4 条全局钳制（GridCellBounds
 * 封面区间 128–200dp：列数按最小格宽算、格宽钳到最大）——旧实现
 * chunked(2) + weight 整幅均分，1280dp Pad 上单格 608dp。排行在
 * Pad 右栏 2 列（条目宽走行格钳制、上限 ROW_MAX），手机 1 列整幅。
 */
internal fun LazyListScope.libraryRecentAndRankingItems(
    vm: AppViewModel,
    myPlaylists: List<Playlist>,
    record: List<RecordItem>,
    loggedIn: Boolean,
    showSourceBadge: Boolean,
    contentWidthDp: Float,
    rankingColumns: Int,
    onOpenPlaylist: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    onRecentTitleY: (Float) -> Unit,
    onRecordTitleY: (Float) -> Unit,
) {
    if (!loggedIn) return
    item {
        Box(
            Modifier.onGloballyPositioned { onRecentTitleY(it.positionInRoot().y) },
        ) { SectionTitle(stringResource(R.string.library_recently_added)) }
    }
    val coverColumns = gridColumnsFor(contentWidthDp, GridCellBounds.COVER_MIN_DP)
    val coverCellDp = gridCellWidthDp(contentWidthDp, GridCellBounds.COVER_MIN_DP, GridCellBounds.COVER_MAX_DP)
    items(myPlaylists.chunked(coverColumns)) { pair ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            pair.forEach { playlist ->
                Column(Modifier.width(coverCellDp.dp).clickable { onOpenPlaylist(playlist.id) }) {
                    Box(Modifier.width(coverCellDp.dp).aspectRatio(1f)) {
                        AsyncImage(
                            playlist.coverUrl, playlist.name,
                            Modifier.matchParentSize().clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        // 0.1.13 第 23 项：两源都开时封面左上角叠源徽标。
                        if (showSourceBadge) {
                            SourceBadge(playlist.source, size = 28, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TokiText(playlist.name, style = MaterialTheme.typography.bodyMedium, fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(playlist.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    item {
        Box(
            Modifier.onGloballyPositioned { onRecordTitleY(it.positionInRoot().y) },
        ) { SectionTitle(stringResource(R.string.library_ranking)) }
    }
    // 第二轮第 22 项：排行右侧显示播放次数（RecordItem.playCount），
    // 不再显示歌曲时长。
    val top = record.take(10)
    if (rankingColumns <= 1) {
        itemsIndexed(top) { i, r ->
            LibraryRankingRow(vm, r, i, top, showSourceBadge, onOpenArtist, horizontalPadding = 24.dp)
        }
    } else {
        val cellDp = fixedColumnsCellWidthDp(contentWidthDp, rankingColumns, GridCellBounds.ROW_MAX_DP)
        itemsIndexed(top.chunked(rankingColumns)) { rowIndex, pair ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                pair.forEachIndexed { j, r ->
                    Box(Modifier.width(cellDp.dp)) {
                        LibraryRankingRow(vm, r, rowIndex * rankingColumns + j, top, showSourceBadge, onOpenArtist, horizontalPadding = 0.dp)
                    }
                }
            }
        }
    }
}

/** 听歌排行单行（手机整幅与 Pad 2 列共用；2 列时行内横向边距归 0，
 * 由外层 Row 的 24dp 页边距 + 格宽承担）。 */
@Composable
private fun LibraryRankingRow(
    vm: AppViewModel,
    r: RecordItem,
    index: Int,
    top: List<RecordItem>,
    showSourceBadge: Boolean,
    onOpenArtist: (Long) -> Unit,
    horizontalPadding: Dp,
) {
    val blocked = vm.songBlockedLabel(r.song)
    SongRow(r.song, index, trailingText = AppStrings.getOrFallback(R.string.library_play_count, "%1\$d 次", r.playCount), onOpenArtist = onOpenArtist, onLongPress = { vm.openSongActions(it) }, showSourceBadge = showSourceBadge, dimmed = blocked != null, dimmedLabel = blocked, horizontalPadding = horizontalPadding) {
        val playable = top.map { it.song }.filter { vm.songBlockedLabel(it) == null }
        val idx = playable.indexOf(r.song)
        if (idx >= 0) vm.play(playable, idx, AppStrings.getOrFallback(R.string.library_ranking, "听歌排行"))
    }
}

/**
 * 歌单详情三栏主栏（本轮 0132 第 3 条修订口径）：从资料库进入歌单
 * 详情时，2 号栏只放音乐等级块 + 六个分区入口（与第 10 条资料库
 * Pad 左栏同一份 librarySideItems），不放歌单与听歌排行。点入口
 * 回调 onOpenSection（外层据此退出详情、打开对应分区）。
 */
@Composable
fun LibraryMasterPane(
    vm: AppViewModel,
    onOpenSection: (LibrarySection) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLevelDetail: () -> Unit,
    onOpenListeningStats: () -> Unit,
    onOpenNeteaseReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile by vm.profile.collectAsState()
    val mine by vm.mine.collectAsState()
    val qqLibrary by vm.qqLibrary.collectAsState()
    val qqLoggedIn by vm.qqLoggedIn.collectAsState()
    val localStats by vm.localStats.collectAsState()
    val neteaseEnabled by vm.neteaseEnabled.collectAsState()
    val qqEnabled by vm.qqEnabled.collectAsState()
    val youtubeEnabled by vm.youtubeEnabled.collectAsState()
    val effectiveStats = resolveLibraryStatsSource(neteaseEnabled, qqEnabled, LibraryStatsSource.BOTH)
    LaunchedEffect(effectiveStats) { if (effectiveStats != LibraryStatsSource.NETEASE) vm.refreshLocalStats() }
    LaunchedEffect(qqLoggedIn) { if (qqLoggedIn) vm.loadQqLibrary() }
    val loggedIn = profile != null
    val anyLoggedIn = loggedIn || qqLoggedIn
    val localMode = !neteaseEnabled && !qqEnabled && !youtubeEnabled
    val likedCount = (if (loggedIn) mine.likeCount else 0) + (qqLibrary?.favSongs?.size ?: 0)
    val playlistCount = (if (loggedIn) mine.playlistCount else 0) + (qqLibrary?.playlists?.size ?: 0)
    val statsVisible = when (effectiveStats) {
        LibraryStatsSource.NETEASE -> loggedIn
        LibraryStatsSource.QQ -> qqLoggedIn
        LibraryStatsSource.BOTH -> loggedIn || qqLoggedIn
        LibraryStatsSource.LOCAL -> true
    }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        librarySideItems(vm, statsVisible, effectiveStats, mine, localStats, loggedIn, anyLoggedIn, localMode, likedCount, playlistCount, onOpenLevelDetail, onOpenListeningStats, onOpenNeteaseReport, onOpenSection, onOpenSettings)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.likedSongsSection(
    likedSongs: List<com.tokimusic.app.data.model.Song>,
    onOpenArtist: (Long) -> Unit,
    showSourceBadge: Boolean = false,
    onLongPressSong: (com.tokimusic.app.data.model.Song) -> Unit,
    blockedLabel: (com.tokimusic.app.data.model.Song) -> String? = { null },
    onPlay: (com.tokimusic.app.data.model.Song) -> Unit,
) {
    if (likedSongs.isEmpty()) {
        item {
            TokiText(
                stringResource(R.string.library_no_liked),
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        itemsIndexed(likedSongs) { i, song ->
            val blocked = blockedLabel(song)
            SongRow(song, i, onOpenArtist = onOpenArtist, onLongPress = onLongPressSong, showSourceBadge = showSourceBadge, dimmed = blocked != null, dimmedLabel = blocked) { onPlay(song) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.playlistsSection(
    myPlaylists: List<com.tokimusic.app.data.model.Playlist>,
    myUid: Long,
    showSourceBadge: Boolean = false,
    onOpenPlaylist: (Long) -> Unit,
) {
    // 保留原“我的歌单”的分组（我喜欢的音乐 / 我创建的歌单 / 我收藏的歌单）。
    // 大排查 S8：歌单为空时之前整栏空白、无任何提示，补一行空态文案。
    val groups = com.tokimusic.app.data.model.groupPlaylists(myPlaylists, myUid)
    if (groups.all { it.value.isEmpty() }) {
        item {
            TokiText(
                stringResource(R.string.library_no_playlists),
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    groups.forEach { (group, list) ->
        if (list.isEmpty()) return@forEach
        item {
            TokiText(
                when (group) {
                    PlaylistGroup.Liked -> stringResource(R.string.playlist_group_liked)
                    PlaylistGroup.Created -> stringResource(R.string.playlist_group_created)
                    PlaylistGroup.Subscribed -> stringResource(R.string.playlist_group_subscribed)
                },
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(list) { playlist ->
        // 0.1.17 第 8 项：Monet 已删——歌单行底色改回默认
        // surfaceContainer（20dp 圆角，16dp 横向内边距，与歌单详情页同款）。
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable { onOpenPlaylist(playlist.id) }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(56.dp)) {
                AsyncImage(
                    playlist.coverUrl, playlist.name,
                    Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                TokiText(playlist.name, style = MaterialTheme.typography.titleMedium, fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(playlist.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TokiText(
                    stringResource(R.string.common_song_count_with, playlist.trackCount, playlist.creatorName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // 0.1.14 第 8 项：源徽标（音乐 icon）放行尾右侧，不再叠在
            // 封面左上角；只在双源都开时显示。
            if (showSourceBadge) {
                Spacer(Modifier.width(12.dp))
                SourceBadge(playlist.source, size = 20)
            }
        }
    }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.artistsSection(
    artists: List<Artist>,
    onOpenArtist: (Long) -> Unit,
    onOpenQqArtist: (String) -> Unit = {},
    followDaysLabel: (Artist) -> String? = { null },
) {
    if (artists.isEmpty()) {
        item {
            TokiText(
                stringResource(R.string.library_no_artists),
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        // 本轮（0127）第 16 条 b：行式改版（取代 0.1.13 第 24 项的两列
        // 网格）——左头像（48dp），右侧两行：歌手名 + 标识行（网易云
        // 显示数字 ID、QQ 显示 MID；NeteaseMusic 且有本地关注记录时
        // 追加「已关注 X 天」，由 followDaysLabel 决定，其他源恒空），
        // 行右端 chevron 进详情图标。点按路由不变：QQ 按 mid 进 QQ
        // 歌手页，网易云按 id 进网易云歌手页。
        items(artists) { artist ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable { if (artist.mid.isNotBlank()) onOpenQqArtist(artist.mid) else onOpenArtist(artist.id) }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(artist.picUrl, 48)
                Column(Modifier.weight(1f)) {
                    TokiText(artist.name, style = MaterialTheme.typography.titleMedium, fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(artist.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val idText = if (artist.mid.isNotBlank()) "MID ${artist.mid}" else "ID ${artist.id}"
                    val days = followDaysLabel(artist)
                    TokiText(
                        if (days != null) "$idText · $days" else idText,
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

private fun androidx.compose.foundation.lazy.LazyListScope.albumsSection(albums: List<Album>, onOpenAlbum: (Long) -> Unit) {
    if (albums.isEmpty()) {
        item {
            TokiText(
                stringResource(R.string.library_no_albums),
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        items(albums) { album -> AlbumRow(album) { onOpenAlbum(album.id) } }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.songsSection(
    recent: List<com.tokimusic.app.data.model.Song>,
    onOpenArtist: (Long) -> Unit,
    showSourceBadge: Boolean = false,
    onLongPressSong: (com.tokimusic.app.data.model.Song) -> Unit,
    blockedLabel: (com.tokimusic.app.data.model.Song) -> String? = { null },
    onPlay: (com.tokimusic.app.data.model.Song) -> Unit,
) {
    // “歌曲”行定义（PLAN 默认）：最近播放全量列表。
    // 大排查 S8：最近播放为空时之前整栏空白、无任何提示（喜欢/歌手/
    // 专辑栏都有空态），补一行空态文案。
    if (recent.isEmpty()) {
        item {
            TokiText(
                stringResource(R.string.library_no_recent),
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        itemsIndexed(recent) { i, song ->
            val blocked = blockedLabel(song)
            SongRow(song, i, onOpenArtist = onOpenArtist, onLongPress = onLongPressSong, showSourceBadge = showSourceBadge, dimmed = blocked != null, dimmedLabel = blocked) { onPlay(song) }
        }
    }
}

@Composable
private fun AlbumRow(album: Album, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            album.coverUrl, album.name,
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            TokiText(album.name, style = MaterialTheme.typography.titleMedium, fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(album.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val albumSubtitle = listOf(album.artistText, if (album.trackCount > 0) stringResource(R.string.common_song_count, album.trackCount) else "").filter { it.isNotBlank() }.joinToString(" · ")
            TokiText(
                albumSubtitle,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(albumSubtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 本地页（0.1.20 第 7 项建页；0.1.21 改版为三桶二级页；本轮改名
 * 「本地」）：页首是导入按钮（原资料库顶栏的读取图标收进这里，
 * 点它一次扫三桶）；下面三个选项——NeteaseMusic / QQMusic /
 * Device，点任一项即扫描导入该桶：MediaStore 按路径归桶的普通
 * 音频 + 该桶已授权 SAF 目录里的 .ncm / .uc 解密导入；.qmc /
 * .mflac / .mgg 如实报不支持。目录授权按桶归位（每个选项下有
 * 一行目录选择），授权持久化、之后点选项自动遍历。没音频权限
 * 时点选项直接拉系统权限弹窗（不设独立授权按钮），被拒只留
 * 一行小字。结果区如实显示导入数与逐条失败。「已导入」区按
 * 歌单格式展示（本轮）：NeteaseMusic / QQMusic 两歌单常显
 * （0 首也显示，虚拟歌单 -7 / -8）；Device 歌单（-9）只在桶里
 * 有歌时出现，其曲目同时在下方平铺（带移除按钮）。
 * 注：三选项卡的图标——用户要求用他提供的 NeteaseMusic /
 * QQMusic 图标，但仓库与用户素材里没有找到他给的图标文件，
 * 暂保持现状图标，待他补图后替换（不拿其他图标冒充）。
 */
@Composable
private fun LocalLibraryPage(vm: AppViewModel, topPadding: Dp, bottomPadding: Dp, onOpenPlaylist: (Long) -> Unit) {
    val context = LocalContext.current
    val tracks by vm.localTracks.collectAsState()
    // 本轮（0124）第 9 项：已下载歌单登记（LazyColumn 作用域非 Composable，订阅提这里）。
    val downloadedEntries by vm.downloadedPlaylists.collectAsState()
    val report by vm.localImportReport.collectAsState()
    val importing by vm.localImporting.collectAsState()
    val audioPermission = if (android.os.Build.VERSION.SDK_INT >= 33) {
        android.Manifest.permission.READ_MEDIA_AUDIO
    } else {
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionDeniedHint by remember { mutableStateOf(false) }
    var pendingBucket by remember { mutableStateOf<LocalBucket?>(null) }
    var pendingAll by remember { mutableStateOf(false) }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            permissionDeniedHint = false
            if (pendingAll) vm.runLocalReadAll() else pendingBucket?.let { vm.runLocalRead(it) }
        } else {
            permissionDeniedHint = true
        }
        pendingBucket = null
        pendingAll = false
    }
    fun startBucketRead(bucket: LocalBucket) {
        if (importing) return
        if (hasAudioPermission) {
            vm.runLocalRead(bucket)
        } else {
            pendingBucket = bucket
            permissionLauncher.launch(audioPermission)
        }
    }
    /** 页首导入按钮：一次扫三桶（权限流程与单桶同款）。 */
    fun startAllRead() {
        if (importing) return
        if (hasAudioPermission) {
            vm.runLocalReadAll()
        } else {
            pendingAll = true
            permissionLauncher.launch(audioPermission)
        }
    }
    // SAF 目录授权按桶归位：一个启动器 + 待授权桶；选完自动读该桶。
    var treeVersion by remember { mutableStateOf(0) }
    var pendingTreeBucket by remember { mutableStateOf<LocalBucket?>(null) }
    val treeLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        val bucket = pendingTreeBucket
        pendingTreeBucket = null
        if (uri != null && bucket != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            vm.saveLocalTree(bucket, uri.toString())
            treeVersion++
            startBucketRead(bucket)
        }
    }
    val neteaseTracks = tracks.filter { localBucketOf(it) == LocalBucket.NETEASE }
    val qqTracks = tracks.filter { localBucketOf(it) == LocalBucket.QQ }
    val deviceTracks = tracks.filter { localBucketOf(it) == LocalBucket.DOWNLOAD }
    fun tracksOf(bucket: LocalBucket): List<com.tokimusic.app.data.local.LocalTrack> = when (bucket) {
        LocalBucket.NETEASE -> neteaseTracks
        LocalBucket.QQ -> qqTracks
        LocalBucket.DOWNLOAD -> deviceTracks
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 本轮（0124）第 21 项：页首简介文案与「导入本地歌曲」（一次扫
        // 三桶）行按用户要求删除。导入能力本身保留——下面三个来源桶
        // 的导入行（点卡扫描该桶 + 目录授权）仍是完整入口，MediaStore
        // 扫描 / SAF 导入链路未动。
        if (permissionDeniedHint && !hasAudioPermission) {
            item {
                TokiText(
                    stringResource(R.string.library_local_permission_denied),
                    Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // 三个导入选项（点卡扫描该桶；卡下小行管该桶的目录授权）。
        for (bucket in listOf(LocalBucket.NETEASE, LocalBucket.QQ, LocalBucket.DOWNLOAD)) {
            item {
                Column {
                    LocalBucketImportRow(
                        bucket,
                        tracksOf(bucket).size,
                    ) { startBucketRead(bucket) }
                    val treePicked = remember(treeVersion, bucket) { vm.localTree(bucket) }
                    TokiText(
                        if (treePicked.isNotBlank()) stringResource(R.string.library_download_dir_set) else stringResource(R.string.library_download_dir_unset),
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                pendingTreeBucket = bucket
                                treeLauncher.launch(null)
                            }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (importing) {
            item {
                TokiText(
                    stringResource(R.string.library_reading),
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        report?.let { r ->
            item {
                TokiText(
                    stringResource(R.string.library_imported, r.imported) + if (r.failures.isNotEmpty()) stringResource(R.string.library_import_failed_suffix, r.failures.size) else "",
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(r.failures) { failure ->
                TokiText(
                    "${failure.fileName}：${failure.reason}",
                    Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { SectionTitle(stringResource(R.string.library_imported_count, tracks.size)) }
        // 已导入按歌单格式展示（本轮）：与资料库「歌单」分区同款行式，
        // 封面位用桶内第一首的封面（导入时读到的嵌入/MediaStore 封面），
        // 作者口径与歌单详情一致（云音乐 / 企鹅音乐 / User 名）。
        val coverSongs = vm.localTrackSongs()
        fun bucketCover(bucketTracks: List<com.tokimusic.app.data.local.LocalTrack>): String {
            val first = bucketTracks.firstOrNull() ?: return ""
            return coverSongs.getOrNull(tracks.indexOf(first))?.picUrl ?: ""
        }
        item {
            LocalPlaylistRow(
                name = "NeteaseMusic", trackCount = neteaseTracks.size, creator = stringResource(R.string.library_source_netease_creator),
                coverUrl = bucketCover(neteaseTracks), icon = Icons.Rounded.QueueMusic,
            ) { onOpenPlaylist(LOCAL_NETEASE_PLAYLIST_ID) }
        }
        item {
            LocalPlaylistRow(
                name = "QQMusic", trackCount = qqTracks.size, creator = stringResource(R.string.library_source_qq_creator),
                coverUrl = bucketCover(qqTracks), icon = Icons.Rounded.MusicNote,
            ) { onOpenPlaylist(LOCAL_QQ_PLAYLIST_ID) }
        }
        if (deviceTracks.isNotEmpty()) {
            item {
                val deviceCreator = vm.store.profileDisplayName
                    .ifBlank { vm.profile.value?.nickname.orEmpty() }
                    .ifBlank { "User" }
                LocalPlaylistRow(
                    name = "Device", trackCount = deviceTracks.size, creator = deviceCreator,
                    coverUrl = bucketCover(deviceTracks), icon = Icons.Rounded.FolderOpen,
                ) { onOpenPlaylist(LOCAL_DOWNLOAD_PLAYLIST_ID) }
            }
            item { SectionTitle(stringResource(R.string.library_device_count, deviceTracks.size)) }
            itemsIndexed(deviceTracks) { i, track ->
                val allSongs = vm.localTrackSongs()
                val songIndex = tracks.indexOf(track)
                val song = allSongs.getOrNull(songIndex) ?: return@itemsIndexed
                SongRow(
                    song,
                    trailingText = track.format.uppercase(),
                    trailingAction = {
                        IconButton(onClick = { vm.removeLocalTrack(track) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.library_remove), modifier = Modifier.size(20.dp))
                        }
                    },
                    onLongPress = { vm.openSongActions(it) },
                ) {
                    val playableDevice = deviceTracks.mapNotNull { t -> allSongs.getOrNull(tracks.indexOf(t)) }
                    val idx = playableDevice.indexOf(song)
                    if (idx >= 0) vm.play(playableDevice, idx, "Device")
                }
            }
        }
        // 本轮（0124）第 9 项：已下载歌单镜像——按歌单格式列出（与
        // 上面三桶歌单行同款），点开走下载歌单的虚拟 id 详情。
        if (downloadedEntries.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.library_downloaded_playlists)) }
            items(downloadedEntries, key = { it.virtualId }) { entry ->
                LocalPlaylistRow(
                    name = entry.name,
                    trackCount = entry.trackUris.size,
                    creator = entry.creator,
                    coverUrl = entry.coverUrl,
                    icon = Icons.Rounded.Download,
                ) { onOpenPlaylist(entry.virtualId) }
            }
        }
    }
}

/**
 * 三桶导入选项卡（第 4 条图标澄清收尾）：图标用来源线性图标——
 * NeteaseMusic / QQMusic 是仓库既有的 MingCute 矢量
 * （ic_source_netease / ic_source_qq），Device 用同套 MingCute
 * device-line（ic_source_device），品牌色 tint，与设置页来源行、
 * SourceIcon 的口径一致。布局与 TokiCardRow 对齐（横向 24dp、
 * 20dp 圆角 surfaceContainer、最小高 64dp、图标 24dp），只是
 * TokiCardRow 只收 ImageVector、放不下矢量资源，才单独成行。
 */
@Composable
private fun LocalBucketImportRow(
    bucket: LocalBucket,
    importedCount: Int,
    onClick: () -> Unit,
) {
    val iconRes = when (bucket) {
        LocalBucket.NETEASE -> R.drawable.ic_source_netease
        LocalBucket.QQ -> R.drawable.ic_source_qq
        LocalBucket.DOWNLOAD -> R.drawable.ic_source_device
    }
    val tint = when (bucket) {
        LocalBucket.NETEASE -> NeteaseBadgeBackground
        LocalBucket.QQ -> QqBadgeBackground
        LocalBucket.DOWNLOAD -> LocalBadgeBackground
    }
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            TokiText(bucket.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TokiText(
                stringResource(R.string.library_imported_tap_scan, importedCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * 已导入歌单行（本轮：按歌单格式展示）——与资料库「歌单」分区的
 * 歌单行同款：20dp 圆角 surfaceContainer 行、56dp 封面位、标题 +
 * 「N 首 · 作者」。封面位优先桶内第一首的封面，没有时放源图标占位。
 */
@Composable
private fun LocalPlaylistRow(
    name: String,
    trackCount: Int,
    creator: String,
    coverUrl: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (coverUrl.isNotBlank()) {
                AsyncImage(
                    coverUrl, name,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            TokiText(name, style = MaterialTheme.typography.titleMedium, fontFamily = com.tokimusic.app.ui.theme.fontFamilyForText(name), maxLines = 1, overflow = TextOverflow.Ellipsis)
            TokiText(
                stringResource(R.string.common_song_count_with, trackCount, creator),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 0.1.13 第 23 项：等级 + 听歌时长一对（第二轮第 21 项的布局：裸露大字号
 * 数字 + 下方副标题；点“听歌时长”打开播放时长二级页）。BOTH 模式下
 * 每行等级值前面带 28dp 源图标。
 */
@Composable
private fun StatsPair(
    level: String,
    minutes: String,
    onMinutesClick: (() -> Unit)? = null,
    onLevelClick: (() -> Unit)? = null,
    // 本轮（0136）第 4 条：听歌时长标签后的小徽章（与 levelBadge
    // 同款）——网易云行传「估算」：该数字是听歌排行 × 时长的估算
    // （网易云无权威总时长字段），不能裸数字冒充精确值；本地行
    // 是精确统计，不传。
    minutesBadge: String? = null,
    // 本轮（0126）第 3 项：资料库等级块不再放进度条（0125 时只留了
    // 进度条），进度与积分只在等级详情页出现；块里只剩线条图标、
    // Lv.x 与「音乐等级」标签，标签后加与详情页标题栏同款 beta
    // 小徽章（levelBadge 非空时显示，仅 TokiMusic 等级行传）。
    levelBadge: String? = null,
    leadingIconRes: Int? = null,
    modifier: Modifier = Modifier.fillMaxWidth().padding(24.dp),
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            StatCard(
                stringResource(R.string.library_music_level), level, Modifier.fillMaxWidth(),
                onClick = onLevelClick,
                labelBadge = levelBadge,
                leadingIcon = if (leadingIconRes != null) {
                    { Icon(painterResource(leadingIconRes), contentDescription = null, modifier = Modifier.size(28.dp)) }
                } else null,
            )
        }
        // 第 7 项：资料库顶部“歌单”卡换成音乐等级（/api/user/level
        // 的真实等级）；未登录 / 未取到时显示 —。
        // 第五轮第 23 项：删掉左边的“收藏歌曲”卡；听歌时长放
        // 等级右边，单位 h、可带一位小数（如 1537.5h）；点卡仍进时长页。
        StatCard(stringResource(R.string.library_listening_time), minutes, Modifier.weight(1f), onClick = onMinutesClick, labelBadge = minutesBadge)
    }
}

/**
 * Round 3 item 10: no card frame — a bare big number (headlineLarge Bold)
 * with the subtitle below. The listening-time stat is tappable (item 13).
 * 0.1.13 第 23 项：leadingIcon 槽——BOTH 模式下等级值前面带源图标。
 */
@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    // 本轮（0126）第 3 项：标签文字正后方的小徽章（与悬浮标题栏
    // titleBadge 同款：surfaceContainerHigh 底、6dp 圆角、labelSmall）。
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

