package com.tokimusic.desktop

import com.tokimusic.desktop.player.PlaybackRoute
import com.tokimusic.desktop.player.PlaybackRoutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** 0139: URL -> decode backend routing (pure). MP3 stays on the proven
 *  JLayer path; FLAC and everything unknown go to VLCJ/libVLC. */
class PlaybackRouteTest {

    @Test
    fun mp3UrlsStayOnJLayer() {
        assertEquals(PlaybackRoute.JLAYER, PlaybackRoutes.forUrl("https://m8.music.126.net/2026/abc/123.mp3"))
        assertEquals(PlaybackRoute.JLAYER, PlaybackRoutes.forUrl("https://m8.music.126.net/abc/123.mp3?authSecret=xyz"))
        assertEquals(PlaybackRoute.JLAYER, PlaybackRoutes.forUrl("http://m7.music.126.net/ABC.MP3"))
    }

    @Test
    fun flacUrlsGoToVlc() {
        assertEquals(PlaybackRoute.VLC, PlaybackRoutes.forUrl("https://m8.music.126.net/2026/abc/123.flac"))
        assertEquals(PlaybackRoute.VLC, PlaybackRoutes.forUrl("https://m8.music.126.net/abc/123.flac?authSecret=xyz"))
    }

    @Test
    fun unknownExtensionsGoToVlc() {
        // The superset decoder gets anything unrecognised instead of JLayer failing on it.
        assertEquals(PlaybackRoute.VLC, PlaybackRoutes.forUrl("https://m8.music.126.net/abc/123.m4a"))
        assertEquals(PlaybackRoute.VLC, PlaybackRoutes.forUrl("https://m8.music.126.net/abc/123"))
        assertEquals(PlaybackRoute.VLC, PlaybackRoutes.forUrl("https://m8.music.126.net/abc/123.mp3.exe"))
    }
}
