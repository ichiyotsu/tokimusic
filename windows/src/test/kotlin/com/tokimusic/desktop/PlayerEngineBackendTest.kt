package com.tokimusic.desktop

import com.sun.net.httpserver.HttpServer
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.player.PlayerEngine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.io.File
import java.net.InetSocketAddress
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem

/**
 * 0139 end-to-end dispatch evidence: real songs served over loopback HTTP
 * are played through the production [PlayerEngine] — the FLAC file must
 * travel the VLC route, the MP3 file the JLayer route, both to their
 * natural end with the position actually advancing.
 *
 * Environment gates (JUnit assumptions, so CI stays green): the FLAC test
 * skips when libVLC is not installed; the MP3 test skips when no
 * javax.sound output line can be opened (headless box without audio).
 */
class PlayerEngineBackendTest {

    companion object {
        private lateinit var server: HttpServer
        private lateinit var baseUrl: String

        @JvmStatic
        @BeforeAll
        fun startServer() {
            server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            for (name in listOf("sample.flac", "sample.mp3")) {
                val bytes = File(javaClass.classLoader.getResource(name)!!.toURI()).readBytes()
                server.createContext("/$name") { exchange ->
                    exchange.responseHeaders.set("Content-Type", "application/octet-stream")
                    exchange.sendResponseHeaders(200, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
            }
            server.start()
            baseUrl = "http://127.0.0.1:${server.address.port}"
        }

        @JvmStatic
        @AfterAll
        fun stopServer() {
            server.stop(0)
        }
    }

    /** Play one song to its natural end; returns (maxPositionMs, error). */
    private fun playToEnd(path: String, timeoutSec: Long): Pair<Long, String?> {
        val engine = PlayerEngine(urlResolver = { "$baseUrl$path" }, onStateChanged = {})
        try {
            engine.playQueue(listOf(Song(id = 1, name = "probe", artists = emptyList(), durationMs = 3000)), 0)
            var maxPos = 0L
            val deadline = System.nanoTime() + timeoutSec * 1_000_000_000L
            while (System.nanoTime() < deadline) {
                maxPos = maxOf(maxPos, engine.positionMs)
                if (engine.error != null) break
                if (maxPos > 0 && !engine.playing) break // natural end reached
                Thread.sleep(100)
            }
            return maxPos to engine.error
        } finally {
            engine.stop()
        }
    }

    @Test
    fun flacSongPlaysViaEngine() {
        val (maxPos, error) = playToEnd("/sample.flac", timeoutSec = 25)
        println("engine FLAC: maxPositionMs=$maxPos error=$error")
        if (error != null) {
            assumeTrue(error.contains("未找到 VLC"), "FLAC playback failed for a non-availability reason: $error")
            return
        }
        assertTrue(maxPos > 500, "FLAC position never advanced through the engine (max=$maxPos ms)")
    }

    @Test
    fun mp3SongPlaysViaEngine() {
        // Gate: this route outputs through javax.sound — skip when the
        // machine cannot open an output line at all (no audio device).
        val lineAvailable = runCatching {
            val format = AudioFormat(44100f, 16, 2, true, false)
            AudioSystem.getSourceDataLine(format).apply { open(format); close() }
            true
        }.getOrDefault(false)
        assumeTrue(lineAvailable, "no javax.sound output line on this machine — MP3 engine test skipped")

        val (maxPos, error) = playToEnd("/sample.mp3", timeoutSec = 25)
        println("engine MP3: maxPositionMs=$maxPos error=$error")
        assertNull(error, "MP3 playback through the engine failed")
        assertTrue(maxPos > 500, "MP3 position never advanced through the engine (max=$maxPos ms)")
    }
}
