package com.tokimusic.desktop.player

import com.tokimusic.desktop.data.Song
import javazoom.jl.decoder.Bitstream
import javazoom.jl.decoder.Decoder
import javazoom.jl.decoder.SampleBuffer
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URI
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import kotlin.concurrent.thread

/**
 * Playback engine for the Windows app. Two decode backends behind one queue
 * facade, split by [PlaybackRoutes]:
 *
 * - MP3 -> JLayer (pure JVM) -> javax.sound.sampled. In place since 0138
 *   (spike-proven: 41 frames / 47,232 PCM samples for a 1 s tone). Pause
 *   halts the decode loop in place (the stream stays open); seek restarts
 *   the stream and skips frames by their fixed 1152-samples-per-frame
 *   cadence, so it is frame-accurate for CBR and close for VBR. Position is
 *   derived from decoded samples, never from wall-clock guesses.
 * - Everything else (above all FLAC, NetEase's exhigh/lossless levels) ->
 *   VLCJ / libVLC ([VlcPlayer]), added in 0139: FLAC has no maintained
 *   pure-JVM decoder. libVLC is initialised lazily on the first non-MP3
 *   song; if it is unavailable, only those songs report an error — the MP3
 *   route keeps working. Nothing is silently downgraded: the URL the data
 *   layer resolved (same level routing as Android) is the URL that plays.
 *
 * Session generations: every (re)start bumps [generation]; backend
 * callbacks carry the generation they belong to and stale ones are dropped,
 * so a late "finished" from a skipped song can't advance the queue twice.
 */
class PlayerEngine(
    private val urlResolver: (Song) -> String?,
    private val onStateChanged: () -> Unit,
) {
    @Volatile var queue: List<Song> = emptyList(); private set
    @Volatile var index: Int = -1; private set
    @Volatile var playing: Boolean = false; private set
    @Volatile var positionMs: Long = 0; private set
    @Volatile var error: String? = null; private set

    val current: Song? get() = queue.getOrNull(index)

    /**
     * Natural-end advance decision (0141): when set, a backend reaching the
     * end of the current song asks this provider which queue index to play
     * next (null = stop). AppState wires it to the Android play-mode table
     * (nextIndexForMode); unset, the engine keeps its original sequential
     * advance. The decode backends are untouched either way.
     */
    @Volatile var nextIndexProvider: ((queueSize: Int, currentIndex: Int) -> Int?)? = null

    @Volatile private var stopRequested = false
    @Volatile private var paused = false
    @Volatile private var generation = 0
    @Volatile private var activeRoute: PlaybackRoute? = null
    private var worker: Thread? = null

    private val vlc: VlcPlayer by lazy {
        VlcPlayer(
            onPosition = { tag, ms ->
                if (tag == generation) {
                    positionMs = ms
                    onStateChanged()
                }
            },
            onEnded = { tag -> if (tag == generation) onBackendEnded() },
            onError = { tag, message ->
                if (tag == generation) {
                    error = message
                    playing = false
                    onStateChanged()
                }
            },
        )
    }

    /** Bumped by [playQueue] only: the AppState playback tracker keys its
     *  "same queue" judgement on this, so [insertNext] (which replaces the
     *  list instance) does not look like a queue change / song switch. */
    @Volatile var queueGeneration: Int = 0; private set

    fun playQueue(songs: List<Song>, startIndex: Int) {
        queue = songs
        queueGeneration++
        if (songs.isEmpty()) return
        playAt(startIndex.coerceIn(songs.indices))
    }

    /**
     * 「下一首播放」(Android PlayerController.playNext): insert [song]
     * right after the current index without disturbing playback. An empty
     * queue just takes the song (nothing starts playing), like Media3's
     * addMediaItem on an idle controller.
     */
    fun insertNext(song: Song) {
        val at = (index + 1).coerceIn(0, queue.size)
        queue = queue.toMutableList().apply { add(at, song) }
        onStateChanged()
    }

    fun playAt(i: Int) {
        stopInternal()
        index = i
        val song = queue.getOrNull(i) ?: return
        error = null
        positionMs = 0
        playing = true
        paused = false
        activeRoute = null
        val gen = generation
        onStateChanged()
        worker = thread(name = "toki-player", isDaemon = true) { resolveAndPlay(song, gen, skipUntilMs = 0) }
    }

    fun toggle() {
        if (current == null) return
        // Finished / errored / stopped: nothing to toggle (0138 behaviour).
        if (!playing && !paused) return
        paused = !paused
        playing = !paused
        if (activeRoute == PlaybackRoute.VLC) vlc.setPaused(paused)
        onStateChanged()
    }

    fun next() { if (index + 1 < queue.size) playAt(index + 1) }
    fun previous() { if (index - 1 >= 0) playAt(index - 1) }

    fun seekTo(ms: Long) {
        val song = current ?: return
        if (activeRoute == PlaybackRoute.VLC && vlc.isStarted) {
            // libVLC seeks in place — no stream restart needed.
            positionMs = ms
            vlc.seekTo(ms)
            onStateChanged()
            return
        }
        val wasPlaying = playing || paused
        stopInternal()
        positionMs = ms
        if (wasPlaying) {
            playing = true; paused = false
            val gen = generation
            onStateChanged()
            worker = thread(name = "toki-player", isDaemon = true) { resolveAndPlay(song, gen, skipUntilMs = ms) }
        }
    }

    fun stop() { stopInternal(); playing = false; paused = false; onStateChanged() }

    private fun stopInternal() {
        // Invalidate pending backend callbacks first, then tear down.
        generation++
        stopRequested = true
        vlc.stopMedia()
        val w = worker
        // A natural-end advance runs ON the worker thread; joining ourselves
        // would just burn the full timeout (0138 behaviour kept otherwise).
        if (w != null && w !== Thread.currentThread()) w.join(1500)
        worker = null
        stopRequested = false
    }

    /** A backend reached the natural end of the current song. */
    private fun onBackendEnded() {
        playing = false
        onStateChanged()
        // Advance per the wired play-mode decision (nextIndexProvider);
        // without one, the original sequential advance. A provider result
        // equal to the current index (RepeatOne) replays the song via
        // playAt, which restarts it from the beginning.
        val provider = nextIndexProvider
        val next = if (provider != null) {
            provider(queue.size, index)
        } else {
            (index + 1).takeIf { it < queue.size }
        }
        if (next != null) playAt(next)
    }

    private fun resolveAndPlay(song: Song, gen: Int, skipUntilMs: Long) {
        val url = try {
            urlResolver(song)
        } catch (e: Exception) {
            null
        }
        if (url.isNullOrBlank()) {
            if (gen == generation) {
                error = "这首歌暂时没有可播放的地址"
                playing = false
                onStateChanged()
            }
            return
        }
        if (gen != generation) return
        when (PlaybackRoutes.forUrl(url)) {
            PlaybackRoute.JLAYER -> {
                activeRoute = PlaybackRoute.JLAYER
                runJLayerStream(url, skipUntilMs)
            }
            PlaybackRoute.VLC -> {
                activeRoute = PlaybackRoute.VLC
                // Errors (incl. libVLC missing) arrive via the onError callback.
                vlc.start(gen, url)
            }
        }
    }

    private fun runJLayerStream(url: String, skipUntilMs: Long) {
        var line: javax.sound.sampled.SourceDataLine? = null
        try {
            val conn = URI(url).toURL().openConnection() as HttpURLConnection
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            val input = BufferedInputStream(conn.inputStream)
            val bitstream = Bitstream(input)
            val decoder = Decoder()
            var samplesDecoded = 0L
            var format: AudioFormat? = null
            while (!stopRequested) {
                while (paused && !stopRequested) Thread.sleep(40)
                if (stopRequested) break
                val header = bitstream.readFrame() ?: break
                val buffer = decoder.decodeFrame(header, bitstream) as SampleBuffer
                if (format == null) {
                    format = AudioFormat(buffer.sampleFrequency.toFloat(), 16, buffer.channelCount, true, false)
                    line = AudioSystem.getSourceDataLine(format).apply { open(format); start() }
                }
                val frameStartMs = samplesDecoded * 1000 / buffer.sampleFrequency
                samplesDecoded += buffer.bufferLength / buffer.channelCount
                positionMs = samplesDecoded * 1000 / buffer.sampleFrequency
                if (frameStartMs >= skipUntilMs) {
                    val pcm = buffer.buffer
                    val bytes = ByteArray(buffer.bufferLength * 2)
                    for (s in 0 until buffer.bufferLength) {
                        bytes[s * 2] = (pcm[s].toInt() and 0xFF).toByte()
                        bytes[s * 2 + 1] = (pcm[s].toInt() shr 8 and 0xFF).toByte()
                    }
                    line?.write(bytes, 0, bytes.size)
                }
                bitstream.closeFrame()
                onStateChanged()
            }
            line?.drain()
            if (!stopRequested && playing) onBackendEnded()
        } catch (e: Exception) {
            if (!stopRequested) {
                error = "播放失败：${e.message ?: "网络或解码错误"}"
                playing = false
                onStateChanged()
            }
        } finally {
            runCatching { line?.close() }
        }
    }
}
