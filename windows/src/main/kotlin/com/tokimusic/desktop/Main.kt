package com.tokimusic.desktop

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowDecoration
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.tokimusic.desktop.platform.WindowBackdrop
import com.tokimusic.desktop.ui.components.Avatar
import com.tokimusic.desktop.ui.components.MiniPlayer
import com.tokimusic.desktop.ui.components.MiniPlayerPro
import com.tokimusic.desktop.ui.components.MoreSheet
import com.tokimusic.desktop.ui.components.NavCapsuleRow
import com.tokimusic.desktop.ui.components.NavDest
import com.tokimusic.desktop.ui.components.ShellHeader
import com.tokimusic.desktop.ui.components.SongActionsSheet
import com.tokimusic.desktop.ui.components.TokiDialog
import com.tokimusic.desktop.ui.components.TokiGlassIconButton
import com.tokimusic.desktop.ui.components.WindowControlsBare
import com.tokimusic.desktop.ui.components.WindowControlsCapsule
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.components.toggleWindowMaximized
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiSpace
import com.tokimusic.desktop.ui.screens.AlbumDetailScreen
import com.tokimusic.desktop.ui.screens.ArtistScreen
import com.tokimusic.desktop.ui.screens.HomeScreen
import com.tokimusic.desktop.ui.screens.LibraryScreen
import com.tokimusic.desktop.ui.screens.MinePanelOverlay
import com.tokimusic.desktop.ui.screens.PlayerScreen
import com.tokimusic.desktop.ui.screens.PlaylistDetailRoute
import com.tokimusic.desktop.ui.theme.FredokaFamily
import com.tokimusic.desktop.ui.theme.TokiMusicTheme
import com.tokimusic.desktop.ui.theme.tokiPageColor

/**
 * If the packaged app image carries libVLC next to the jars (app/vlc/, see
 * build.gradle.kts), put that folder on jna.library.path so VLCJ finds the
 * bundled libVLC instead of requiring a system VLC install. Must run before
 * any VLCJ class is loaded; a no-op everywhere else (dev runs fall back to
 * VLCJ's own discovery, e.g. a registry-installed VLC on Windows).
 */
/** Marker whose code source locates the app jar (for [prepareBundledLibVlc]). */
private object AppJarMarker

private fun prepareBundledLibVlc() {
    if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return
    runCatching {
        val jarDir = java.io.File(AppJarMarker::class.java.protectionDomain.codeSource.location.toURI()).parentFile
        val candidates = listOfNotNull(
            jarDir,
            java.io.File(jarDir, "vlc"),
            jarDir.parentFile,
            jarDir.parentFile?.let { java.io.File(it, "vlc") },
        )
        val vlcDirs = candidates.filter { java.io.File(it, "libvlc.dll").exists() }
        if (vlcDirs.isNotEmpty()) {
            val existing = System.getProperty("jna.library.path").orEmpty()
            System.setProperty(
                "jna.library.path",
                (vlcDirs.map { it.absolutePath } + existing).filter { it.isNotBlank() }
                    .joinToString(java.io.File.pathSeparator),
            )
        }
    }
}

/**
 * TokiMusic for Windows — Compose Multiplatform (Desktop) with Material 3.
 * The UI layer is a page-by-page port of the Android app's Pad layouts
 * (0141); the shell below mirrors Android's TokiMusicApp composition:
 * full-size content, the floating title header overlaid at the top, the
 * bottom chrome (MiniPlayer + nav capsule) overlaid at the bottom, and
 * pages padding their content by the measured header/chrome heights
 * (+ a 16dp gap at the bottom). Default window 1100x760 (Pad tier),
 * minimum 640x480 (Compact tier).
 *
 * Window chrome (0143): the window is UNDECORATED — CMP's framework
 * resizer (WindowDecoration.Undecorated) provides the eight-direction
 * edge resizing and honours the AWT minimum size set below; the title
 * band drags through WindowDraggableArea (double-click toggles
 * maximised); minimise/maximise/close are the fused in-app glass capsule
 * (ui/components/WindowControls.kt) at the header's right side.
 */
/**
 * Startup diagnostics (0142): the packaged app is a console-less GUI
 * process, so an uncaught failure during startup is completely silent on
 * the user's machine — the window simply never appears. Mirror any such
 * failure into ~/.tokimusic-desktop/startup-error.log (same data dir as
 * the settings/stores) so a "won't start" report can be diagnosed from
 * that one file instead of guessed at.
 */
private fun installStartupErrorLogging() {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        CrashLog.record("uncaught on ${thread.name}", error)
        previous?.uncaughtException(thread, error)
    }
}

fun main() {
    installStartupErrorLogging()
    try {
        runApp()
    } catch (t: Throwable) {
        CrashLog.record("main", t)
        throw t
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun runApp() {
    prepareBundledLibVlc()
    application {
    val closeApp: () -> Unit = { exitApplication() }
    // Default size routed through the minimum clamp so the floor has one
    // source of truth (LayoutMath).
    val (defaultW, defaultH) = LayoutMath.clampWindowSizeDp(1100f, 760f)
    val windowState = rememberWindowState(size = DpSize(defaultW.dp, defaultH.dp))
    val scope = rememberCoroutineScope()
    val state = remember { AppState(scope) }
    Window(
        onCloseRequest = closeApp,
        title = "TokiMusic",
        state = windowState,
        icon = painterResource("icon.png"),
        decoration = WindowDecoration.Undecorated(),
    ) {
        // Minimum window size (0143 item 1): the AWT minimum size is the
        // floor every resize path honours — the framework's undecorated
        // resizer reads getMinimumSize() itself (verified in the CMP
        // 1.9.3 bytecode), and the native peer enforces it for OS-driven
        // resizes. Set in px via the window's own density, refreshed if
        // the density changes (monitor move).
        val density = LocalDensity.current
        LaunchedEffect(density) {
            window.minimumSize = java.awt.Dimension(
                with(density) { LayoutMath.MIN_WINDOW_WIDTH_DP.dp.roundToPx() },
                with(density) { LayoutMath.MIN_WINDOW_HEIGHT_DP.dp.roundToPx() },
            )
        }
        // Platform effect: the window backdrop is the OS's Mica (Windows 11); in-app
        // glass surfaces use the TokiUI veil recipe. No-op off Windows.
        LaunchedEffect(state.darkTheme) {
            WindowBackdrop.apply(window, dark = state.darkTheme)
        }
        LaunchedEffect(Unit) { state.loadInitial() }
        TokiMusicTheme(darkTheme = state.darkTheme) {
            AppShell(state, windowState, closeApp)
        }
    }
    }
}

@Composable
private fun FrameWindowScope.AppShell(
    state: AppState,
    windowState: WindowState,
    onCloseRequest: () -> Unit,
) {
    @Suppress("UNUSED_EXPRESSION") state.playerTick
    val engine = state.engine
    val currentSong = engine.current
    // Android: the current song's cover colours live at app level (player +
    // MiniPlayer veil + settings veil all share them).
    val playerCoverColors = rememberCoverColors(currentSong?.picUrl ?: "")
    LaunchedEffect(currentSong?.id) {
        currentSong?.let { state.loadLyrics(it) }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(tokiPageColor())) {
        val pad = LayoutMath.isPadLayout(maxWidth.value)
        val page = state.page
        val isSecondLevel = page is Page.PlaylistDetail || page is Page.ArtistDetail ||
            page is Page.AlbumDetail || page == Page.LevelDetail ||
            page == Page.Search || page == Page.ListeningStats || page == Page.NeteaseReport ||
            page is Page.QqArtistDetail
        // Android: an open Library section is also second level (nav
        // capsule hidden, back closes the section, avatar leaves the
        // header) — TokiMusicApp isSecondLevel includes librarySection.
        val librarySectionOpen = page == Page.Library && state.librarySection != null
        val headerSecondLevel = isSecondLevel || librarySectionOpen
        // Player / Mine (settings overlay) own the whole window, like
        // Android (player replaces everything; settings is a full-screen
        // overlay with its own header; achievements live inside Mine as
        // a settings sub-page since 0141 node 4).
        val chromeVisible = page == Page.Home || page == Page.Library || isSecondLevel
        var topBarHeight by remember { mutableStateOf(0.dp) }
        var measuredChrome by remember { mutableStateOf(0.dp) }
        val density = LocalDensity.current
        // 0148: the shell header is two rows now (56 brand + 64 title);
        // the pre-measure default matches its composed height.
        val topPadding = if (topBarHeight > 0.dp) topBarHeight else 120.dp
        val bottomPadding = measuredChrome + 16.dp
        // Home's floating title follows its sections (Android round 3 item 20).
        var homeSectionTitle by remember { mutableStateOf("Home") }
        LaunchedEffect(page) { if (page != Page.Home) homeSectionTitle = "Home" }
        // Library's floating title follows 最近添加/听歌排行 (Android
        // LibraryScreen onSectionTitle); a section open overrides it with
        // the section name (Android's section header title).
        var libraryTitle by remember { mutableStateOf("Library") }
        LaunchedEffect(page) { if (page != Page.Library) libraryTitle = "Library" }
        // Detail pages: the title chip fades in only once the in-page title
        // scrolls off (wired by the detail screens; reset on entry).
        var detailHeaderVisible by remember { mutableStateOf(false) }
        LaunchedEffect(page) { detailHeaderVisible = false }
        // Detail pages report their loaded title up (Android onTitle); the
        // header shows it instead of guessing from the loaded lists.
        var detailTitle by remember { mutableStateOf("") }
        LaunchedEffect(page) { detailTitle = "" }
        // Playlist detail reports its favourite action up (Android
        // onFavoriteAction, 0.1.13 item 25): the header's trailing star
        // renders only while a detail is loaded (null = no button).
        var playlistFavAction by remember { mutableStateOf<Pair<Boolean, () -> Unit>?>(null) }
        LaunchedEffect(page) { playlistFavAction = null }
        // Artist detail reports its follow action up (Android
        // onFollowAction, 0.1.13 item 24): the header's trailing follow
        // button renders only while an artist is loaded.
        var artistFollowAction by remember { mutableStateOf<Pair<Boolean, () -> Unit>?>(null) }
        LaunchedEffect(page) { artistFollowAction = null }
        // MiniPlayer Pro panel (Android root layer, 0127 item 12): opened by
        // the MiniPlayer's 1.5s long press, drawn over everything.
        var showMiniPro by remember { mutableStateOf(false) }
        LaunchedEffect(page) { if (page == Page.Player) showMiniPro = false }
        // The player's More panel at the root layer (Android 0132 item
        // 12): opened by the player screen's More button, always about
        // the current song.
        var showMore by remember { mutableStateOf(false) }
        // Android gives the More panel's two actions Toast feedback;
        // the desktop has no Toast facility, so the same wording is
        // presented as a TokiDialog (0141 NOTES difference list).
        var moreNotice by remember { mutableStateOf<String?>(null) }
        // 启动检查更新的提示借道 moreNotice 的根层对话框呈现一次。
        LaunchedEffect(state.launchUpdateNotice) {
            state.launchUpdateNotice?.let {
                moreNotice = it
                state.consumeLaunchUpdateNotice()
            }
        }

        Box(Modifier.fillMaxSize()) {
            // ---- content (full size; pages pad themselves) ----
            when (page) {
                Page.Home -> HomeScreen(
                    state,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    pad = pad,
                    onSectionTitle = { homeSectionTitle = it },
                )
                Page.Library -> LibraryScreen(
                    state,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    pad = pad,
                    onSectionTitle = { libraryTitle = it },
                )
                Page.LevelDetail -> com.tokimusic.desktop.ui.screens.LevelDetailScreen(
                    state,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                )
                Page.Player -> PlayerScreen(state, onShowMore = { showMore = true })
                is Page.PlaylistDetail -> PlaylistDetailRoute(
                    state, page,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    pad = pad,
                    onTitle = { detailTitle = it },
                    onHeaderVisible = { detailHeaderVisible = it },
                    onFavoriteAction = { playlistFavAction = it },
                )
                is Page.ArtistDetail -> ArtistScreen(
                    state, page,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    pad = pad,
                    onTitle = { detailTitle = it },
                    onHeaderVisible = { detailHeaderVisible = it },
                    onFollowAction = { artistFollowAction = it },
                )
                is Page.AlbumDetail -> AlbumDetailScreen(
                    state, page,
                    bottomPadding = bottomPadding,
                    onTitle = { detailTitle = it },
                    onHeaderVisible = { detailHeaderVisible = it },
                )
                Page.Search -> com.tokimusic.desktop.ui.screens.SearchScreen(
                    state,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                )
                Page.ListeningStats -> com.tokimusic.desktop.ui.screens.ListeningStatsScreen(
                    state,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                )
                Page.NeteaseReport -> com.tokimusic.desktop.ui.screens.NeteaseReportScreen(
                    state,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                )
                is Page.QqArtistDetail -> com.tokimusic.desktop.ui.screens.QqArtistScreen(
                    state, page.mid,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    onTitle = { detailTitle = it },
                )
            }

            // ---- window drag strip, header form (0143) ----
            // Over the page content (the lists are hit-testable and would
            // otherwise own the band) but under the header, whose buttons
            // stay clickable above it; everything else in the band drags
            // the window, double-click toggles maximised — the native
            // title-bar behaviour, minus the native title bar.
            if (chromeVisible) {
                WindowDragStrip(
                    windowState,
                    Modifier.align(Alignment.TopCenter),
                    height = topPadding,
                )
            }

            // ---- floating title header ----
            if (chromeVisible) {
                val isTabPage = page == Page.Home || page == Page.Library
                val pageTitle = when (page) {
                    Page.Home -> homeSectionTitle
                    Page.Library -> state.librarySection?.title ?: libraryTitle
                    Page.LevelDetail -> "音乐等级"
                    Page.Search -> "搜索"
                    Page.ListeningStats -> "听歌统计"
                    Page.NeteaseReport -> "听歌报告"
                    is Page.PlaylistDetail -> detailTitle
                    is Page.ArtistDetail -> detailTitle
                    is Page.AlbumDetail -> detailTitle
                    is Page.QqArtistDetail -> detailTitle
                    else -> ""
                }
                val pageNameTitle = isTabPage && (pageTitle == "Home" || pageTitle == "Library")
                // The brand row's own trailing action (avatar / favourite
                // star / follow); the bare window controls (0148) sit
                // immediately to its right in the same row. The avatar
                // toggles the Mine dropdown panel (0148).
                val headerAction: (@Composable () -> Unit)? = when {
                    isTabPage && !librarySectionOpen -> {
                        {
                            Box(Modifier.clickable { state.toggleMine() }) {
                                Avatar(state.settings.customAvatarPath.ifBlank { state.profile?.avatarUrl ?: "" }, 40)
                            }
                        }
                    }
                    page is Page.PlaylistDetail && playlistFavAction != null -> {
                        // Android 0.1.13 item 25: the favourite star lives
                        // in the header's trailing slot, driven by the
                        // detail page's reported (isFav, toggle) pair.
                        val favAction = playlistFavAction!!
                        {
                            TokiGlassIconButton(
                                icon = if (favAction.first) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                label = if (favAction.first) "取消收藏" else "收藏",
                                strong = true,
                                onClick = favAction.second,
                            )
                        }
                    }
                    page == Page.Search && state.enabledOnlineSources().size >= 2 -> {
                        // 搜索源选择器（Android SearchSourceButton 同位：
                        // 顶栏右侧，≥2 个在线源开启时才出现）。桌面没有
                        // 源品牌图标资源，用源名小胶囊呈现（视觉替换，
                        // 见 NOTES）；点选后按原词在新源重搜。
                        {
                            androidx.compose.foundation.layout.Row(
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                            ) {
                                state.enabledOnlineSources().forEach { source ->
                                    val selected = state.searchSource == source
                                    val label = when (source) {
                                        com.tokimusic.desktop.data.MusicSource.NETEASE -> "网易云"
                                        com.tokimusic.desktop.data.MusicSource.QQ -> "QQ"
                                        com.tokimusic.desktop.data.MusicSource.YOUTUBEMUSIC -> "YouTube"
                                        com.tokimusic.desktop.data.MusicSource.LOCAL -> "本地"
                                    }
                                    Box(
                                        Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(percent = 50))
                                            .background(
                                                if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary
                                                else androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer,
                                            )
                                            .clickable {
                                                state.searchSource = source
                                                state.search(state.searchQuery)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        com.tokimusic.desktop.ui.components.TokiText(
                                            label,
                                            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                                            color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                                            else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    page is Page.ArtistDetail && artistFollowAction != null -> {
                        // Android 0.1.13 item 24: the follow button lives
                        // in the same trailing slot (check when followed,
                        // person-add otherwise), driven by the artist
                        // page's reported (isFollowed, toggle) pair.
                        val followAction = artistFollowAction!!
                        {
                            TokiGlassIconButton(
                                icon = if (followAction.first) Icons.Rounded.Check else Icons.Rounded.PersonAdd,
                                label = if (followAction.first) "取消关注" else "关注",
                                strong = true,
                                onClick = followAction.second,
                            )
                        }
                    }
                    else -> null
                }
                ShellHeader(
                    title = pageTitle,
                    onBack = if (headerSecondLevel) {
                        {
                            if (librarySectionOpen) {
                                state.librarySection = null
                            } else {
                                state.page = when (page) {
                                    is Page.PlaylistDetail -> when (page.origin) {
                                        PlaylistOrigin.Home -> Page.Home
                                        PlaylistOrigin.Library, PlaylistOrigin.LibraryRecent -> Page.Library
                                        PlaylistOrigin.Other -> Page.Home
                                    }
                                    // Artist/album details return to the
                                    // page they were opened from (recorded
                                    // by AppState.openArtist/openAlbum).
                                    is Page.ArtistDetail -> state.artistReturnPage
                                    is Page.AlbumDetail -> state.albumReturnPage
                                    is Page.QqArtistDetail -> state.artistReturnPage
                                    Page.LevelDetail -> Page.Library
                                    Page.Search -> state.searchReturnPage
                                    Page.ListeningStats -> Page.Library
                                    Page.NeteaseReport -> Page.Library
                                    else -> Page.Home
                                }
                            }
                        }
                    } else {
                        null
                    },
                    onHeightMeasured = { topBarHeight = it },
                    titleAlpha = if (isSecondLevel && !detailHeaderVisible) 0f else 1f,
                    titleOffsetY = if (isSecondLevel && !detailHeaderVisible) -8f else 0f,
                    titleSolidColor = if (headerSecondLevel) tokiPageColor() else null,
                    titleFontFamily = if (pageNameTitle) FredokaFamily else null,
                    titleFontWeight = if (pageNameTitle) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
                    titleBadge = if (page == Page.LevelDetail) "beta" else null,
                    trailing = headerAction,
                    windowControls = {
                        WindowControlsBare(
                            windowState = windowState,
                            onCloseRequest = onCloseRequest,
                        )
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            // ---- bottom chrome ----
            if (chromeVisible) {
                BottomChrome(
                    state = state,
                    pad = pad,
                    navVisible = !headerSecondLevel,
                    coverColors = playerCoverColors,
                    onHeight = { measuredChrome = it },
                    onProTrigger = { showMiniPro = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // ---- fused window controls where there is no shell header (0143) ----
            // The Player has no header at all; the 0143 capsule takes the
            // header's own spot (top right, 24dp end) and doubles as a
            // drag handle (DraggableWindowControls). (Mine is a dropdown
            // panel since 0148 and needs no capsule of its own.)
            if (page == Page.Player) {
                Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = TokiSpace.xl)) {
                    DraggableWindowControls(windowState, onCloseRequest)
                }
            }

            // ---- Mine dropdown panel (0148): the avatar in the brand
            // row pulls this panel down under itself; the panel IS the
            // Mine page (settings sub-pages navigate inside it). ----
            MinePanelOverlay(state)

            // ---- MiniPlayer Pro (root layer, Android 0127 item 12) ----
            if (showMiniPro && currentSong != null) {
                MiniPlayerPro(
                    state = state,
                    coverColors = playerCoverColors,
                    pad = pad,
                    onClose = { showMiniPro = false },
                )
            }

            // ---- More panel (root layer, Android 0132 item 12) ----
            if (showMore && currentSong != null) {
                MoreSheet(
                    state = state,
                    song = currentSong,
                    coverColors = playerCoverColors,
                    castActive = false,
                    onPlayNext = {
                        state.playNext(currentSong)
                        showMore = false
                        moreNotice = "已加入下一首播放"
                    },
                    onCast = {
                        showMore = false
                        // Android opens the system cast chooser; the
                        // desktop has no cast facility, so the same
                        // Android fallback wording is presented.
                        moreNotice = "投放功能尚未接入"
                    },
                    onDismiss = { showMore = false },
                    docked = pad,
                )
            }

            // ---- Song actions (root layer): long-pressing a song row
            // anywhere opens its action sheet here (Android songActions
            // is rendered at the TokiMusicApp root too). ----
            state.songActions?.let { ctx ->
                SongActionsSheet(
                    context = ctx,
                    liked = ctx.song.id in state.likedSongIds,
                    myPlaylists = state.createdPlaylists(),
                    onDismiss = { state.closeSongActions() },
                    onToggleLike = { state.toggleLikeSong(ctx.song.id) },
                    onAddToPlaylist = { pl -> state.addSongToPlaylist(ctx.song, pl) },
                    onRemoveFromPlaylist = {
                        ctx.playlistId?.let { state.removeSongFromPlaylist(ctx.song, it) }
                    },
                    docked = pad,
                )
            }

            moreNotice?.let { notice ->
                TokiDialog(
                    icon = if (notice == "已加入下一首播放") Icons.Rounded.PlaylistAdd else Icons.Rounded.Info,
                    title = notice,
                    onDismiss = { moreNotice = null },
                    dismissText = "关闭",
                ) {}
            }
        }
    }
}

/**
 * The title-band drag area for the undecorated window (0143): a
 * WindowDraggableArea strip across the top of the window. Placement is
 * the caller's layering decision (under Mine's own header, over the page
 * content on shell-header pages — see the call sites). A double-click
 * toggles maximised, like a native title bar; the area itself carries no
 * other clicks, so header controls composed above it keep theirs.
 */
@Composable
private fun FrameWindowScope.WindowDragStrip(
    windowState: WindowState,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
) {
    WindowDraggableArea(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(windowState) {
                detectTapGestures(onDoubleTap = { toggleWindowMaximized(windowState) })
            },
    ) {}
}

/**
 * The window-controls capsule wrapped as its own drag handle (0143): on
 * pages where no drag strip can run (Player) or as a belt-and-braces on
 * Mine, dragging from the capsule's background moves the window and a
 * double-click toggles maximised; the three buttons inside stay plain
 * clickables (a press that turns into a drag cancels the click, as with
 * native title-bar buttons).
 */
@Composable
private fun FrameWindowScope.DraggableWindowControls(
    windowState: WindowState,
    onCloseRequest: () -> Unit,
) {
    WindowDraggableArea(
        Modifier.pointerInput(windowState) {
            detectTapGestures(onDoubleTap = { toggleWindowMaximized(windowState) })
        },
    ) {
        WindowControlsCapsule(windowState, onCloseRequest)
    }
}

/**
 * Android BottomChrome (TokiMusicApp.kt): Pad form = one row, MiniPlayer
 * left (4 shares), nav capsule right (6 shares, right-aligned), bottom
 * padding 16; second-level pages hide the capsule and the MiniPlayer takes
 * the whole row. Compact form = the Android phone form: MiniPlayer above
 * the centred capsule, 8dp apart, bottom padding 8 (16 when the capsule
 * is hidden and the MiniPlayer sits at the very bottom).
 */
@Composable
private fun BottomChrome(
    state: AppState,
    pad: Boolean,
    navVisible: Boolean,
    coverColors: com.tokimusic.desktop.ui.theme.CoverColors,
    onHeight: (Dp) -> Unit,
    onProTrigger: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val engine = state.engine
    val song = engine.current
    val showMiniPlayer = song != null
    val currentDest = when (state.page) {
        Page.Library -> NavDest.Library
        else -> NavDest.Home
    }
    val miniPlayer: @Composable () -> Unit = {
        if (song != null) {
            MiniPlayer(
                song = song,
                isPlaying = engine.playing,
                positionMs = engine.positionMs,
                durationMs = song.durationMs,
                lyrics = state.lyrics,
                coverColors = coverColors,
                onOpen = { state.openPlayer() },
                onToggle = { engine.toggle() },
                onNext = { state.nextTrack() },
                onPrevious = { state.previousTrack() },
                onProTrigger = onProTrigger,
            )
        }
    }
    if (pad) {
        Column(
            modifier
                .fillMaxWidth()
                .onSizeChanged { onHeight(with(density) { it.height.toDp() }) }
                .padding(bottom = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (showMiniPlayer) {
                    Box(Modifier.weight(if (navVisible) 4f else 1f)) { miniPlayer() }
                }
                if (navVisible) {
                    Box(Modifier.weight(if (showMiniPlayer) 6f else 1f)) {
                        Box(Modifier.align(Alignment.CenterEnd)) {
                            NavCapsuleRow(
                                current = currentDest,
                                onSelect = { dest ->
                                    state.page = when (dest) {
                                        NavDest.Home -> Page.Home
                                        NavDest.Library -> Page.Library
                                    }
                                },
                                onSearch = { state.openSearch() },
                            )
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier
                .fillMaxWidth()
                .onSizeChanged { onHeight(with(density) { it.height.toDp() }) }
                .padding(bottom = if (navVisible) 8.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showMiniPlayer) miniPlayer()
            if (navVisible) {
                NavCapsuleRow(
                    current = currentDest,
                    onSelect = { dest ->
                        state.page = when (dest) {
                            NavDest.Home -> Page.Home
                            NavDest.Library -> Page.Library
                        }
                    },
                    onSearch = { state.openSearch() },
                )
            }
        }
    }
}
