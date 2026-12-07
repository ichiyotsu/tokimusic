package com.tokimusic.desktop

import com.tokimusic.desktop.player.VlcPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * 0139 hard-evidence probe, mirroring the 0138 JLayer probe: a REAL FLAC
 * file (src/test/resources/sample.flac — ffmpeg sine 440 Hz, 44.1 kHz,
 * stereo, 3 s) is played through the production [VlcPlayer] session class
 * on this machine. No sound card is needed: the factory is created with the
 * dummy audio output, and the assertions use decode/playback facts only —
 * the parsed track info (codec / sample rate / channels), the playback
 * position actually advancing, and the natural-end event firing.
 *
 * The test SKIPS (JUnit assumption) when libVLC is not installed on the
 * machine running it (e.g. CI before the packaged natives exist), so the
 * suite stays green there; on a machine with libVLC it is a real check.
 */
class VlcFlacProbeTest {

    @Test
    fun flacPlaysThroughVlcj() {
        val sample = File(javaClass.classLoader.getResource("sample.flac")!!.toURI())
        assertTrue(sample.exists() && sample.length() > 0, "sample.flac missing")

        val error = AtomicReference<String?>(null)
        val maxPosition = AtomicLong(0)
        val ended = CountDownLatch(1)
        val player = VlcPlayer(
            onPosition = { _, ms -> maxPosition.updateAndGet { maxOf(it, ms) } },
            onEnded = { ended.countDown() },
            onError = { _, msg -> error.set(msg) },
            factoryArgs = listOf("--no-video", "--aout=dummy"),
        )
        try {
            val started = player.start(1, sample.absolutePath)
            if (!started) {
                // Only acceptable failure here: libVLC genuinely absent.
                assumeTrue(
                    error.get()?.contains("未找到 VLC") == true,
                    "VLC start failed for a non-availability reason: ${error.get()}",
                )
                return
            }
            // Poll for the parsed track info while playback runs.
            var summary: String? = null
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
            while (System.nanoTime() < deadline) {
                if (summary == null) summary = player.mediaSummary()
                if (ended.count == 0L && summary != null) break
                Thread.sleep(100)
            }
            println("FLAC probe: summary=$summary maxPositionMs=${maxPosition.get()} ended=${ended.count == 0L}")
            assertNull(error.get(), "VLC reported an error during FLAC playback")
            assertTrue(summary != null, "libVLC never exposed track info for the FLAC stream")
            assertTrue(
                summary!!.lowercase().contains("flac"),
                "parsed codec is not FLAC: $summary",
            )
            assertTrue(summary.contains("sampleRate=44100"), "unexpected sample rate: $summary")
            assertTrue(summary.contains("channels=2"), "unexpected channel count: $summary")
            assertTrue(maxPosition.get() > 500, "playback position never advanced (max=${maxPosition.get()} ms)")
            assertEquals(0L, ended.count, "natural-end event never fired for a 3 s file within 20 s")
        } finally {
            player.stopMedia()
            player.release()
        }
    }
}
