package com.tokimusic.desktop

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.tokimusic.desktop.platform.WindowBackdrop
import com.tokimusic.desktop.ui.components.CoverImage
import com.tokimusic.desktop.ui.components.TokiGlassSurface
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.screens.AchievementsScreen
import com.tokimusic.desktop.ui.screens.ArtistScreen
import com.tokimusic.desktop.ui.screens.HomeScreen
import com.tokimusic.desktop.ui.screens.LibraryScreen
import com.tokimusic.desktop.ui.screens.LoginScreen
import com.tokimusic.desktop.ui.screens.MineScreen
import com.tokimusic.desktop.ui.screens.PlayerScreen
import com.tokimusic.desktop.ui.screens.PlaylistDetailScreen
import com.tokimusic.desktop.ui.theme.TokiMusicTheme
import com.tokimusic.desktop.ui.theme.TokiSpace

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
 * TokiMusic for Windows — Compose Multiplatform (Desktop) with Material 3, following
 * the Android app's TokiUI implementation (TokiUI for Music). Default window 1100x760
 * (opens in the Pad layout tier), minimum 640x480 (Compact tier).
 */
fun main() {
    prepareBundledLibVlc()
    application {
    val windowState = rememberWindowState(size = DpSize(1100.dp, 760.dp))
    val scope = rememberCoroutineScope()
    val state = remember { AppState(scope) }
    Window(
        onCloseRequest = ::exitApplication,
        title = "TokiMusic",
        state = windowState,
        icon = painterResource("icon.png"),
    ) {
        // Platform effect: the window backdrop is the OS's Mica (Windows 11); in-app
        // glass surfaces use the TokiUI veil recipe. No-op off Windows.
        LaunchedEffect(state.darkTheme) {
            WindowBackdrop.apply(window, dark = state.darkTheme)
        }
        LaunchedEffect(Unit) { state.loadInitial() }
        TokiMusicTheme(darkTheme = state.darkTheme) {
            AppShell(state)
        }
    }
    }
}

@Composable
private fun AppShell(state: AppState) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = LayoutMath.isPadLayout(maxWidth.value)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val page = state.page) {
                    Page.Home -> HomeScreen(state)
                    Page.Library -> LibraryScreen(state)
                    Page.Mine -> MineScreen(state)
                    Page.Player -> PlayerScreen(state)
                    Page.Login -> LoginScreen(state)
                    Page.Achievements -> AchievementsScreen(state)
                    is Page.PlaylistDetail -> PlaylistDetailScreen(state, page)
                    is Page.ArtistDetail -> ArtistScreen(state, page)
                }
            }
            // Pad bottom row (0130): MiniPlayer LEFT (4 shares) + floating nav capsule
            // RIGHT (6 shares). Compact: MiniPlayer full-width, capsule centred below.
            if (pad) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = TokiSpace.lg, vertical = TokiSpace.md),
                    horizontalArrangement = Arrangement.spacedBy(TokiSpace.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(4f)) { MiniPlayer(state) }
                    Box(Modifier.weight(6f), contentAlignment = Alignment.CenterEnd) { NavCapsule(state) }
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = TokiSpace.lg, vertical = TokiSpace.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MiniPlayer(state)
                    Spacer(Modifier.height(TokiSpace.sm))
                    NavCapsule(state)
                }
            }
        }
    }
}

@Composable
private fun NavCapsule(state: AppState) {
    TokiGlassSurface(shape = RoundedCornerShape(28.dp), strong = true) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NavItem(Icons.Filled.Home, "Home", state.page == Page.Home) { state.page = Page.Home }
            NavItem(Icons.Filled.LibraryMusic, "Library", state.page == Page.Library) { state.page = Page.Library }
            NavItem(Icons.Filled.Person, "我的", state.page == Page.Mine) { state.page = Page.Mine }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(64.dp).height(56.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon, contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun MiniPlayer(state: AppState) {
    @Suppress("UNUSED_EXPRESSION") state.playerTick
    val engine = state.engine
    val song = engine.current
    TokiGlassSurface(shape = RoundedCornerShape(28.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = song != null) { state.page = Page.Player }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (song != null) {
                CoverImage(song.picUrl, 44.dp, 14.dp)
                Spacer(Modifier.width(TokiSpace.md))
                Column(Modifier.weight(1f)) {
                    Text(song.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(song.artistText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                }
                IconButton(onClick = { engine.previous() }) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "上一首")
                }
                IconButton(onClick = { engine.toggle() }) {
                    Icon(if (engine.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "播放/暂停")
                }
                IconButton(onClick = { engine.next() }) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "下一首")
                }
            } else {
                Text(
                    "暂无播放",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}
