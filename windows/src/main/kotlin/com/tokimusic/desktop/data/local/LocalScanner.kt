package com.tokimusic.desktop.data.local

import java.io.File
import java.security.MessageDigest

/**
 * 本地音乐扫描导入（0148 任务 3 ②；Android LocalMusicScanner +
 * LocalImporter 的桌面形态）：递归扫一个文件夹里的音频文件，读标签
 * （[AudioTags]：ID3v2 / FLAC Vorbis comment）、嵌入封面（落盘到
 * 数据目录 local-covers/）、内嵌或旁挂（同名 .lrc）歌词，登记进
 * [LocalLibraryStore]。
 *
 * 时长口径（桌面没有 MediaStore 的权威时长，只能从文件本身推）：
 * - FLAC：STREAMINFO 的总采样数 / 采样率，精确。
 * - WAV：data 块大小 / 字节率，精确。
 * - MP3：有 Xing/Info 头时按帧数 × 每帧采样数精确算；否则按首帧
 *   码率 × 文件大小估算（CBR 近似，VBR 会有偏差——如实是估算，
 *   播放进度以引擎实测为准）。
 * - 其他格式（ogg/m4a/aac）：0（未知，UI 显示 --:--，不编造）。
 * 与 Android 同门槛：已知时长 < 30s 的文件不收（滤铃声/语音）。
 */
object LocalScanner {
    private val EXTENSIONS = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac")

    /** 最小时长（30s，与 Android LocalMusicScanner.MIN_DURATION_MS 一致）。 */
    const val MIN_DURATION_MS = 30_000L

    /** 读标签时最多读文件前多少字节（ID3/FLAC 元数据都在头部；封面可能较大，给 8MB）。 */
    private const val HEADER_READ_CAP = 8 * 1024 * 1024

    /**
     * 扫描 [dir] 并登记新文件，返回（新增登记数， 扫描到的音频文件总数）。
     * 已登记的路径跳过（重扫只补新文件，不覆盖已有登记）。
     */
    fun scanFolder(store: LocalLibraryStore, dir: File): Pair<Int, Int> {
        if (!dir.isDirectory) return 0 to 0
        val known = store.all().map { it.path }.toHashSet()
        val files = dir.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in EXTENSIONS }
            .toList()
        val fresh = ArrayList<LocalTrack>()
        for (f in files) {
            if (f.absolutePath in known) continue
            runCatching { fresh += readTrack(store, f) }
        }
        if (fresh.isNotEmpty()) store.putAll(fresh)
        return fresh.size to files.size
    }

    private fun readTrack(store: LocalLibraryStore, file: File): LocalTrack {
        val head = readHead(file)
        val (info, coverBytes) = if (head != null) AudioTags.parseAll(head) else (null to null)
        val durationMs = probeDurationMs(file)
        require(durationMs <= 0L || durationMs >= MIN_DURATION_MS) { "too short" }
        val coverPath = if (coverBytes != null) saveCover(store, coverBytes) else ""
        val lyrics = info?.lyrics?.takeIf { it.isNotBlank() }
            ?: readSidecarLyrics(file)
        return LocalTrack(
            path = file.absolutePath,
            title = info?.title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
            artist = info?.artist?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知歌手",
            album = info?.album.orEmpty(),
            durationMs = durationMs,
            format = file.extension.lowercase(),
            coverPath = coverPath,
            lyrics = lyrics.orEmpty(),
        )
    }

    private fun readHead(file: File): ByteArray? = runCatching {
        val size = minOf(file.length(), HEADER_READ_CAP.toLong()).toInt()
        if (size <= 0) return null
        file.inputStream().use { input ->
            val buf = ByteArray(size)
            var read = 0
            while (read < size) {
                val n = input.read(buf, read, size - read)
                if (n < 0) break
                read += n
            }
            if (read == size) buf else buf.copyOf(read)
        }
    }.getOrNull()

    private fun readSidecarLyrics(file: File): String? {
        val lrc = File(file.parentFile, file.nameWithoutExtension + ".lrc")
        if (!lrc.isFile) return null
        return runCatching { lrc.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } }.getOrNull()
    }

    private fun saveCover(store: LocalLibraryStore, bytes: ByteArray): String {
        val ext = when {
            bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "jpg"
            bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() -> "png"
            bytes.size >= 3 && bytes[0] == 0x47.toByte() && bytes[1] == 0x49.toByte() -> "gif"
            bytes.size >= 12 && bytes[8] == 0x57.toByte() -> "webp"
            else -> return ""
        }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }.take(24)
        val dir = store.coverDir()
        runCatching { dir.mkdirs() }
        val out = File(dir, "$hash.$ext")
        if (!out.exists()) runCatching { out.writeBytes(bytes) }
        return if (out.exists()) out.absolutePath else ""
    }

    // ---- 时长探测 ----

    fun probeDurationMs(file: File): Long = runCatching {
        when (file.extension.lowercase()) {
            "flac" -> flacDurationMs(file)
            "wav" -> wavDurationMs(file)
            "mp3" -> mp3DurationMs(file)
            else -> 0L
        }
    }.getOrDefault(0L)

    /** FLAC STREAMINFO：采样率 20 位 + 声道/位深 8 位 + 总采样数 36 位。 */
    private fun flacDurationMs(file: File): Long {
        val head = readHead(file)?.take(42) ?: return 0L
        val b = head.toByteArray()
        if (b.size < 42) return 0L
        if (!(b[0] == 'f'.code.toByte() && b[1] == 'L'.code.toByte() && b[2] == 'a'.code.toByte() && b[3] == 'C'.code.toByte())) return 0L
        // STREAMINFO 数据从 8 起：[8..11] min blocksize, [12..15] max, [16..21] frame sizes, [22..29] rate/channels/bps/total
        val p = 8 + 10
        val sampleRate = ((b[p].toInt() and 0xFF) shl 12) or ((b[p + 1].toInt() and 0xFF) shl 4) or ((b[p + 2].toInt() and 0xF0) ushr 4)
        if (sampleRate <= 0) return 0L
        val totalSamples = ((b[p + 2].toLong() and 0x0F) shl 32) or
            ((b[p + 3].toLong() and 0xFF) shl 24) or ((b[p + 4].toLong() and 0xFF) shl 16) or
            ((b[p + 5].toLong() and 0xFF) shl 8) or (b[p + 6].toLong() and 0xFF)
        if (totalSamples <= 0) return 0L
        return totalSamples * 1000 / sampleRate
    }

    /** WAV：遍历 chunk 找 fmt（字节率）与 data（大小）。 */
    private fun wavDurationMs(file: File): Long {
        val bytes = readHead(file) ?: return 0L
        if (bytes.size < 44) return 0L
        if (!(bytes[0] == 'R'.code.toByte() && bytes[8] == 'W'.code.toByte())) return 0L
        fun u32le(at: Int): Long =
            (bytes[at].toLong() and 0xFF) or ((bytes[at + 1].toLong() and 0xFF) shl 8) or
                ((bytes[at + 2].toLong() and 0xFF) shl 16) or ((bytes[at + 3].toLong() and 0xFF) shl 24)
        var byteRate = 0L
        var dataSize = 0L
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val size = u32le(pos + 4)
            when (id) {
                "fmt " -> if (pos + 8 + 12 <= bytes.size) byteRate = u32le(pos + 8 + 8)
                "data" -> dataSize = size
            }
            if (size <= 0 || size > Int.MAX_VALUE) break
            pos += 8 + size.toInt() + (if (size % 2 == 1L) 1 else 0)
        }
        if (byteRate <= 0 || dataSize <= 0) return 0L
        return dataSize * 1000 / byteRate
    }

    private val MP3_BITRATES_V1_L3 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
    private val MP3_BITRATES_V2_L3 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
    private val MP3_SAMPLE_RATES = arrayOf(
        intArrayOf(11025, 12000, 8000, 0), // MPEG 2.5
        intArrayOf(0, 0, 0, 0),
        intArrayOf(22050, 24000, 16000, 0), // MPEG 2
        intArrayOf(44100, 48000, 32000, 0), // MPEG 1
    )

    /**
     * MP3：跳过 ID3v2 头，读首个帧头。Xing/Info 头在时按总帧数精确
     * 算；否则按码率估算（文件字节数 × 8 / 码率）。
     */
    private fun mp3DurationMs(file: File): Long {
        val bytes = readHead(file) ?: return 0L
        var pos = 0
        if (bytes.size >= 10 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or ((bytes[7].toInt() and 0x7F) shl 14) or
                ((bytes[8].toInt() and 0x7F) shl 7) or (bytes[9].toInt() and 0x7F)
            pos = 10 + tagSize
        }
        // 找帧同步（最多向后探 64KB）。
        val scanEnd = minOf(bytes.size - 4, pos + 65_536)
        var frameAt = -1
        var i = pos
        while (i < scanEnd) {
            if (bytes[i] == 0xFF.toByte() && (bytes[i + 1].toInt() and 0xE0) == 0xE0) {
                frameAt = i
                break
            }
            i++
        }
        if (frameAt < 0) return 0L
        val h = ((bytes[frameAt].toInt() and 0xFF) shl 24) or ((bytes[frameAt + 1].toInt() and 0xFF) shl 16) or
            ((bytes[frameAt + 2].toInt() and 0xFF) shl 8) or (bytes[frameAt + 3].toInt() and 0xFF)
        val version = (h ushr 19) and 0x3 // 3=MPEG1, 2=MPEG2, 0=MPEG2.5
        val layer = (h ushr 17) and 0x3 // 1=Layer III
        if (layer != 1) return 0L
        val bitrateIdx = (h ushr 12) and 0xF
        val rateIdx = (h ushr 10) and 0x3
        val sampleRate = MP3_SAMPLE_RATES[version][rateIdx]
        if (sampleRate <= 0) return 0L
        val bitrateKbps = if (version == 3) MP3_BITRATES_V1_L3[bitrateIdx] else MP3_BITRATES_V2_L3[bitrateIdx]
        if (bitrateKbps <= 0) return 0L
        val samplesPerFrame = if (version == 3) 1152 else 576
        // Xing/Info：帧头后偏移（MPEG1 单声道 17 / 其他 32；MPEG2 单声道 9 / 其他 17），
        // 再 +4 字节帧头本身。
        val channelMode = (h ushr 6) and 0x3
        val xingOffset = frameAt + 4 + when {
            version == 3 -> if (channelMode == 3) 17 else 32
            else -> if (channelMode == 3) 9 else 17
        }
        if (xingOffset + 8 <= bytes.size) {
            val tag = String(bytes, xingOffset, 4, Charsets.ISO_8859_1)
            if (tag == "Xing" || tag == "Info") {
                val flags = u32be(bytes, xingOffset + 4)
                if (flags and 0x1 != 0 && xingOffset + 12 <= bytes.size) {
                    val frames = u32be(bytes, xingOffset + 8)
                    if (frames > 0) return frames.toLong() * samplesPerFrame * 1000 / sampleRate
                }
            }
        }
        // 估算：音频字节数（总长减标签头）× 8 / 码率。
        val audioBytes = file.length() - frameAt
        if (audioBytes <= 0) return 0L
        return audioBytes * 8 / bitrateKbps
    }

    private fun u32be(bytes: ByteArray, at: Int): Int =
        ((bytes[at].toInt() and 0xFF) shl 24) or ((bytes[at + 1].toInt() and 0xFF) shl 16) or
            ((bytes[at + 2].toInt() and 0xFF) shl 8) or (bytes[at + 3].toInt() and 0xFF)
}
