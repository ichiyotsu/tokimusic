package com.tokimusic.desktop.player

import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer

/**
 * VLCJ / libVLC playback session — the non-MP3 backend added in 0139 (the
 * user approved VLCJ for FLAC). One lazily-created libVLC instance is reused
 * across songs; libVLC itself is only initialised on the first [start], so
 * the MP3 route and app startup never pay for it and never fail because of
 * it. If libVLC cannot be found at runtime, [start] reports an honest error
 * through [onError] instead of throwing — MP3 playback is unaffected.
 *
 * Every callback carries the session [tag] given to [start]; the engine
 * drops callbacks whose tag is no longer current (a song that was already
 * skipped/stopped must not resurrect state).
 *
 * Licensing: libVLC is LGPL-2.1+ and is loaded dynamically, unmodified, via
 * VLCJ (see src/main/resources/licenses/THIRD_PARTY_NOTICES.md).
 */
class VlcPlayer(
    private val onPosition: (tag: Int, positionMs: Long) -> Unit,
    private val onEnded: (tag: Int) -> Unit,
    private val onError: (tag: Int, message: String) -> Unit,
    private val factoryArgs: List<String> = listOf("--no-video"),
) {
    @Volatile private var factory: MediaPlayerFactory? = null
    @Volatile private var player: EmbeddedMediaPlayer? = null
    @Volatile private var initTried = false
    @Volatile private var currentTag: Int = -1

    /** True once a libVLC media player exists (libVLC was found). */
    val isStarted: Boolean get() = player != null

    /**
     * Start playing [url] as session [tag]. Returns false (after reporting
     * through [onError]) when libVLC is unavailable or the media won't open.
     */
    fun start(tag: Int, url: String): Boolean {
        val p = ensurePlayer()
        if (p == null) {
            onError(tag, "播放失败：未找到 VLC 播放组件（libVLC），此格式暂时无法播放")
            return false
        }
        currentTag = tag
        val opened = runCatching { p.media().play(url) }.getOrDefault(false)
        if (!opened) {
            onError(tag, "播放失败：VLC 无法打开该地址")
            return false
        }
        return true
    }

    fun setPaused(paused: Boolean) {
        runCatching { player?.controls()?.setPause(paused) }
    }

    fun seekTo(ms: Long) {
        runCatching { player?.controls()?.setTime(ms) }
    }

    /** Stop the current media (the libVLC instance stays alive for reuse). */
    fun stopMedia() {
        runCatching { player?.controls()?.stop() }
    }

    /** Current playback position reported by libVLC, or -1 when idle. */
    fun timeMs(): Long = runCatching { player?.status()?.time() ?: -1L }.getOrDefault(-1L)

    /** Human-readable codec summary of the current media (diagnostics/tests). */
    fun mediaSummary(): String? = runCatching {
        val audio = player?.media()?.info()?.audioTracks()?.firstOrNull() ?: return null
        "codec=${audio.codecName()} sampleRate=${audio.rate()} channels=${audio.channels()}"
    }.getOrNull()

    fun release() {
        runCatching { player?.release() }
        runCatching { factory?.release() }
        player = null
        factory = null
    }

    private fun ensurePlayer(): EmbeddedMediaPlayer? {
        player?.let { return it }
        if (initTried) return null
        initTried = true
        return try {
            val f = MediaPlayerFactory(*factoryArgs.toTypedArray())
            val p = f.mediaPlayers().newEmbeddedMediaPlayer()
            p.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
                override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                    onPosition(currentTag, newTime)
                }

                override fun finished(mediaPlayer: MediaPlayer) {
                    onEnded(currentTag)
                }

                override fun error(mediaPlayer: MediaPlayer) {
                    onError(currentTag, "播放失败：VLC 解码错误")
                }
            })
            factory = f
            player = p
            p
        } catch (t: Throwable) {
            // NativeDiscovery failure (libVLC not installed / not bundled):
            // stay silent here; start() turns it into a user-visible error.
            null
        }
    }
}
