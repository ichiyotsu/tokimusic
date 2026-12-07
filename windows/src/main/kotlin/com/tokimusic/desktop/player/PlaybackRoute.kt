package com.tokimusic.desktop.player

/**
 * Which decode backend plays a resolved song URL (0139 split):
 *
 * - [JLAYER] — the pure-JVM MP3 path (JLayer -> javax.sound), in place since
 *   0138 with sample-counted position and frame-skip seek. NetEase's standard
 *   level is MP3, so this stays the default route, untouched.
 * - [VLC] — VLCJ / libVLC, added in 0139 for everything that is not MP3 —
 *   above all FLAC (NetEase's exhigh/lossless levels), which has no
 *   maintained pure-JVM decoder. Routing is decided by the URL's file
 *   extension because that is what will actually be downloaded; URLs with no
 *   recognisable extension also go to VLC, the superset decoder, rather than
 *   failing inside JLayer. If libVLC is unavailable at runtime, only the VLC
 *   route reports an error — MP3 playback keeps working.
 */
enum class PlaybackRoute { JLAYER, VLC }

object PlaybackRoutes {
    fun forUrl(url: String): PlaybackRoute {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return if (path.endsWith(".mp3")) PlaybackRoute.JLAYER else PlaybackRoute.VLC
    }
}
