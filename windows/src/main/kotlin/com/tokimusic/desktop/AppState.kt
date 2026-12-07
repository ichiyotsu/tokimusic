package com.tokimusic.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tokimusic.desktop.data.DemoData
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.data.UserProfile
import com.tokimusic.desktop.data.api.DesktopApiSettings
import com.tokimusic.desktop.data.api.NeteaseClient
import com.tokimusic.desktop.player.PlayerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** In-window navigation (the desktop shell has no Android-style back stack; detail
 *  pages remember where they were opened from so the Pad layouts can differ, exactly
 *  like Android's PlaylistOrigin). */
sealed interface Page {
    data object Home : Page
    data object Library : Page
    data object Mine : Page
    data object Player : Page
    data object Login : Page
    data object Achievements : Page
    data class PlaylistDetail(val id: Long, val fromHome: Boolean) : Page
    data class ArtistDetail(val id: Long) : Page
}

class AppState(private val scope: CoroutineScope) {
    val settings = DesktopApiSettings()
    val client = NeteaseClient(settings)

    var page: Page by mutableStateOf(Page.Home)
    var darkTheme: Boolean by mutableStateOf(true)

    /** True when pages are showing DemoData because there is no usable session/data. */
    var demoMode: Boolean by mutableStateOf(false)
        private set

    var profile: UserProfile? by mutableStateOf(null)
    var recommend: List<Playlist> by mutableStateOf(emptyList())
    var newSongs: List<Song> by mutableStateOf(emptyList())
    var dailySongs: List<Song> by mutableStateOf(emptyList())
    var myPlaylists: List<Playlist> by mutableStateOf(emptyList())
    var recentSongs: List<Song> by mutableStateOf(emptyList())
    var statusText: String by mutableStateOf("")

    var playerTick: Int by mutableIntStateOf(0)
        private set

    val engine: PlayerEngine = PlayerEngine(
        urlResolver = { song -> runCatching { runBlocking { client.songUrl(song.id).url } }.getOrNull() },
        onStateChanged = { playerTick++ },
    )

    /** Playlist lookup across everything loaded so far (+ demo), for detail pages. */
    fun playlistById(id: Long): Playlist? =
        (recommend + myPlaylists + DemoData.playlists).firstOrNull { it.id == id }

    fun loadInitial() {
        scope.launch(Dispatchers.IO) {
            val session = runCatching { client.loginStatus() }.getOrNull()
            if (session != null) {
                profile = session
                demoMode = false
                refreshLoggedIn(session.uid)
            } else {
                demoMode = true
                profile = null
                recommend = DemoData.playlists
                newSongs = DemoData.songs
                dailySongs = DemoData.songs
                myPlaylists = DemoData.playlists
                recentSongs = DemoData.songs
            }
            // Anonymous recommend works without a login too; prefer real data when it loads.
            if (demoMode) {
                runCatching { client.personalized(30) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let {
                    recommend = it
                }
            }
        }
    }

    private suspend fun refreshLoggedIn(uid: Long) {
        runCatching { client.personalized(30) }.getOrNull()?.let { recommend = it }
        runCatching { client.newSongs() }.getOrNull()?.let { newSongs = it }
        runCatching { client.dailySongs() }.getOrNull()?.let { dailySongs = it }
        runCatching { client.userPlaylists(uid) }.getOrNull()?.let { myPlaylists = it }
        runCatching { client.recentSongs() }.getOrNull()?.let { recentSongs = it }
    }

    fun onLoggedIn() {
        scope.launch(Dispatchers.IO) {
            val session = runCatching { client.loginStatus() }.getOrNull()
            if (session != null) {
                profile = session
                demoMode = false
                refreshLoggedIn(session.uid)
            }
            page = Page.Mine
        }
    }

    fun logout() {
        runCatching { client.clearSession() }
        profile = null
        demoMode = true
        recommend = DemoData.playlists
        myPlaylists = DemoData.playlists
        page = Page.Mine
    }

    fun playSongs(songs: List<Song>, index: Int) {
        engine.playQueue(songs, index)
        playerTick++
    }
}
