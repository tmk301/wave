/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.whisper

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import `in`.melo.BuildConfig
import `in`.melo.data.Music
import `in`.melo.data.isLocalTrack
import `in`.melo.playback.AudioCache
import `in`.melo.playback.DownloadCenter
import `in`.melo.playback.YouTubeDataSource
import `in`.melo.playback.YouTubeUris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ExtractedAudioChunk(
    val chunkIndex: Int,
    val offsetSec: Double,
    val file: File,
    val mimeType: String = "audio/mp4",
)

private data class MuxerSpec(
    val outputFormat: Int,
    val extension: String,
    val httpMime: String,
)

/**
 * Extracts lightweight audio-only chunks (<= 3.2 MB) for rolling movie subtitles and Whisper AI
 * lyrics generation. Supports AAC (MP4), Opus/Vorbis (WebM), and falls back to 16 kHz mono PCM
 * WAV via Android MediaCodec for any other codec (MP3, FLAC, etc.).
 */
object WaveAudioChunkExtractor {
    private const val MAX_CHUNK_BYTES = 3_200_000L
    private const val MUX_CHUNK_BYTE_LIMIT = 3_000_000L
    private const val SONG_SLICE_DURATION_MS = 90_000L
    private const val MAX_SONG_CHUNKS = 7
    private const val MAX_SONG_RAW_BYTES = 24_000_000L
    private const val WAV_TARGET_RATE = 16_000
    private const val WAV_CHUNK_SECONDS = 85

    private fun muxerSpecForMime(mime: String): MuxerSpec? = when (mime.lowercase()) {
        MediaFormat.MIMETYPE_AUDIO_OPUS,
        MediaFormat.MIMETYPE_AUDIO_VORBIS,
        -> MuxerSpec(MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM, "webm", "audio/webm")
        MediaFormat.MIMETYPE_AUDIO_AAC,
        "audio/mp4",
        -> MuxerSpec(MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, "m4a", "audio/mp4")
        else -> null
    }

    /**
     * Remuxes only the audio track of a local MP4/MKV/WebM or HTTP byte-range movie into a compact
     * chunk covering `[startMs, startMs + durationMs]`.
     */
    suspend fun extractMovieAudioChunk(
        sourceUrlOrPath: String,
        startMs: Long,
        durationMs: Long = WhisperLrcFormatter.MOVIE_CHUNK_DURATION_MS,
        outFile: File,
    ): Boolean = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            if (sourceUrlOrPath.startsWith("http://") || sourceUrlOrPath.startsWith("https://")) {
                extractor.setDataSource(
                    sourceUrlOrPath,
                    mapOf("User-Agent" to "WaveApp/${BuildConfig.VERSION_NAME}"),
                )
            } else {
                extractor.setDataSource(sourceUrlOrPath)
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            var audioMime = ""
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    audioMime = mime
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return@withContext false
            val muxSpec = muxerSpecForMime(audioMime)
                ?: MuxerSpec(MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, "m4a", "audio/mp4")

            extractor.selectTrack(audioTrackIndex)
            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = startUs + durationMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            outFile.parentFile?.mkdirs()
            if (outFile.exists()) outFile.delete()
            muxer = MediaMuxer(outFile.absolutePath, muxSpec.outputFormat)
            val dstTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val buffer = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            var totalBytes = 0L
            var firstSampleUs = -1L

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < 0 || sampleTimeUs > endUs) break
                if (totalBytes + sampleSize > MAX_CHUNK_BYTES) break

                if (firstSampleUs < 0L) firstSampleUs = sampleTimeUs
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = (sampleTimeUs - firstSampleUs).coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer.writeSampleData(dstTrack, buffer, info)
                totalBytes += sampleSize
                extractor.advance()
            }

            totalBytes > 0L
        } catch (_: Throwable) {
            outFile.delete()
            false
        } finally {
            runCatching {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            }
            runCatching { extractor.release() }
        }
    }

    /**
     * Produces <= 3.2 MB audio chunk files for a local song, podcast URL, or YouTube Music /
     * Spotify-matched track (reading via the existing AudioCache + DownloadCenter + YouTubeDataSource
     * stack without introducing any new playback engine). Caller must delete [tempDir] in `finally`.
     */
    @OptIn(UnstableApi::class)
    suspend fun extractSongAudioChunks(
        context: Context,
        music: Music,
        tempDir: File,
    ): List<ExtractedAudioChunk> = withContext(Dispatchers.IO) {
        tempDir.mkdirs()

        // 1. Local device file
        if (music.isLocalTrack && !music.mediaUri.isNullOrBlank()) {
            val rawCopy = File(tempDir, "local_source.bin")
            val copied = runCatching {
                val uri = Uri.parse(music.mediaUri)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(rawCopy).use { output ->
                        val buf = ByteArray(64 * 1024)
                        var written = 0L
                        while (written < MAX_SONG_RAW_BYTES) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            written += read
                        }
                    }
                }
                rawCopy.isFile && rawCopy.length() > 0L
            }.getOrDefault(false)
            if (!copied) return@withContext emptyList()
            val mime = runCatching { context.contentResolver.getType(Uri.parse(music.mediaUri)) }.getOrNull() ?: "audio/mpeg"
            return@withContext sliceOrWrapFile(rawCopy, mime, tempDir)
        }

        // 2. Direct HTTPS audio/podcast stream
        val directUrl = music.mediaUri?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        if (directUrl != null) {
            val totalDurationMs = music.durationMs.toLong().takeIf { it > 0L } ?: (SONG_SLICE_DURATION_MS * 2)
            return@withContext extractRemoteSlices(directUrl, totalDurationMs, tempDir)
        }

        // 3. YouTube Music / Spotify track (resolved via existing YouTubeUris + AudioCache + YouTubeDataSource)
        val ytmUri = YouTubeUris.of(music) ?: return@withContext emptyList()
        val rawFile = File(tempDir, "stream_source.audio")
        val downloaded = readYouTubeBytesToFile(context, ytmUri, music.id, rawFile)
        if (!downloaded || rawFile.length() == 0L) return@withContext emptyList()
        sliceOrWrapFile(rawFile, "audio/webm", tempDir)
    }

    @OptIn(UnstableApi::class)
    private fun readYouTubeBytesToFile(
        context: Context,
        uri: Uri,
        trackId: String,
        outFile: File,
    ): Boolean {
        val upstream = YouTubeDataSource.Factory(context)
        val recentCache = CacheDataSource.Factory()
            .setCache(AudioCache.cache(context))
            .setCacheKeyFactory(AudioCache.keys)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null)
        val readThrough = CacheDataSource.Factory()
            .setCache(DownloadCenter.cache(context))
            .setCacheKeyFactory(AudioCache.keys)
            .setUpstreamDataSourceFactory(recentCache)
            .setCacheWriteDataSinkFactory(null)
            .createDataSource()

        val spec = DataSpec.Builder()
            .setUri(uri)
            .setKey(YouTubeUris.cacheKey(trackId))
            .build()

        return try {
            readThrough.open(spec)
            FileOutputStream(outFile).use { output ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (total < MAX_SONG_RAW_BYTES) {
                    val read = readThrough.read(buf, 0, buf.size)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    total += read
                }
            }
            outFile.length() > 1024L
        } catch (_: Throwable) {
            outFile.delete()
            false
        } finally {
            runCatching { readThrough.close() }
        }
    }

    private fun sliceOrWrapFile(
        sourceFile: File,
        fallbackMime: String,
        tempDir: File,
    ): List<ExtractedAudioChunk> {
        if (sourceFile.length() <= MAX_CHUNK_BYTES) {
            val detected = probeContainerInfo(sourceFile.absolutePath)
            val httpMime = detected?.second ?: fallbackMime
            val ext = detected?.first ?: when {
                httpMime.contains("webm") -> "webm"
                httpMime.contains("mpeg") || httpMime.contains("mp3") -> "mp3"
                httpMime.contains("wav") -> "wav"
                else -> "m4a"
            }
            val namedFile = File(tempDir, "song_chunk_0.$ext")
            val target = if (sourceFile.renameTo(namedFile)) namedFile else sourceFile
            return listOf(ExtractedAudioChunk(chunkIndex = 0, offsetSec = 0.0, file = target, mimeType = httpMime))
        }
        return sliceLocalAudioSequentially(sourceFile, tempDir)
    }

    /**
     * Reads [sourceFile] in a single sequential pass (never calling `seekTo`, which fails on
     * audio-only Matroska/WebM files on Android 9) and writes rolling <= 3 MB chunks using the
     * matching MediaMuxer format (WebM for Opus/Vorbis, MP4 for AAC). Falls back to 16 kHz mono
     * PCM WAV decoding via MediaCodec for unsupported muxer codecs (MP3/FLAC) or muxer errors.
     */
    private fun sliceLocalAudioSequentially(
        sourceFile: File,
        tempDir: File,
    ): List<ExtractedAudioChunk> {
        val muxed = runCatching { remuxSequentially(sourceFile, tempDir) }.getOrDefault(emptyList())
        if (muxed.isNotEmpty()) return muxed
        return runCatching { decodeToWavChunks(sourceFile, tempDir) }.getOrDefault(emptyList())
    }

    private fun remuxSequentially(sourceFile: File, tempDir: File): List<ExtractedAudioChunk> {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        val chunks = ArrayList<ExtractedAudioChunk>()

        fun closeCurrentMuxer(file: File?, idx: Int, offsetSec: Double, mime: String, bytesWritten: Long) {
            runCatching {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            }
            muxer = null
            muxerStarted = false
            if (file != null && bytesWritten > 0L && file.isFile && file.length() > 0L) {
                chunks += ExtractedAudioChunk(idx, offsetSec, file, mime)
            } else {
                file?.delete()
            }
        }

        try {
            extractor.setDataSource(sourceFile.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            var audioMime = ""
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    audioMime = mime
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return emptyList()
            val spec = muxerSpecForMime(audioMime) ?: return emptyList()

            extractor.selectTrack(audioTrackIndex)
            val buffer = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            val sliceDurationUs = SONG_SLICE_DURATION_MS * 1000L

            var chunkIdx = 0
            var currentFile: File? = null
            var dstTrack = -1
            var chunkStartUs = -1L
            var chunkBytes = 0L

            while (chunkIdx < MAX_SONG_CHUNKS) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)

                if (muxer == null) {
                    val file = File(tempDir, "song_chunk_$chunkIdx.${spec.extension}")
                    if (file.exists()) file.delete()
                    val nextMuxer = MediaMuxer(file.absolutePath, spec.outputFormat)
                    dstTrack = nextMuxer.addTrack(audioFormat)
                    nextMuxer.start()
                    muxer = nextMuxer
                    muxerStarted = true
                    currentFile = file
                    chunkStartUs = sampleTimeUs
                    chunkBytes = 0L
                }

                val elapsedUs = sampleTimeUs - chunkStartUs
                if (chunkBytes > 0L && (elapsedUs >= sliceDurationUs || chunkBytes + sampleSize > MUX_CHUNK_BYTE_LIMIT)) {
                    closeCurrentMuxer(currentFile, chunkIdx, chunkStartUs / 1_000_000.0, spec.httpMime, chunkBytes)
                    chunkIdx++
                    if (chunkIdx >= MAX_SONG_CHUNKS) break
                    val file = File(tempDir, "song_chunk_$chunkIdx.${spec.extension}")
                    if (file.exists()) file.delete()
                    val nextMuxer = MediaMuxer(file.absolutePath, spec.outputFormat)
                    dstTrack = nextMuxer.addTrack(audioFormat)
                    nextMuxer.start()
                    muxer = nextMuxer
                    muxerStarted = true
                    currentFile = file
                    chunkStartUs = sampleTimeUs
                    chunkBytes = 0L
                }

                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = (sampleTimeUs - chunkStartUs).coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer?.writeSampleData(dstTrack, buffer, info)
                chunkBytes += sampleSize
                extractor.advance()
            }

            if (muxer != null) {
                closeCurrentMuxer(currentFile, chunkIdx, chunkStartUs.coerceAtLeast(0L) / 1_000_000.0, spec.httpMime, chunkBytes)
            }
            return chunks
        } catch (_: Throwable) {
            runCatching {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            }
            chunks.forEach { it.file.delete() }
            return emptyList()
        } finally {
            runCatching { extractor.release() }
        }
    }

    /**
     * Universal fallback: decodes any Android-playable audio track with MediaCodec into 16 kHz
     * mono 16-bit PCM `.wav` chunks (<= 2.72 MB per 85s chunk) that Whisper accepts directly.
     */
    private fun decodeToWavChunks(sourceFile: File, tempDir: File): List<ExtractedAudioChunk> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val chunks = ArrayList<ExtractedAudioChunk>()
        try {
            extractor.setDataSource(sourceFile.absolutePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            var mime = ""
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val m = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (m.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = fmt
                    mime = m
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return emptyList()
            extractor.selectTrack(audioTrackIndex)

            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44_100
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            val decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()
            codec = decoder

            val maxSamplesPerChunk = WAV_TARGET_RATE * WAV_CHUNK_SECONDS
            val pcmOut = ByteArrayOutputStream(maxSamplesPerChunk * 2)
            var samplesInChunk = 0
            var totalTargetSamples = 0L
            var chunkStartSample = 0L
            var chunkIdx = 0
            var resampleAccum = 0.0

            fun flushWavChunk() {
                if (samplesInChunk <= 0 || chunkIdx >= MAX_SONG_CHUNKS) return
                val wavFile = File(tempDir, "song_chunk_$chunkIdx.wav")
                writeWavFile(wavFile, pcmOut.toByteArray(), WAV_TARGET_RATE, 1)
                chunks += ExtractedAudioChunk(
                    chunkIndex = chunkIdx,
                    offsetSec = chunkStartSample.toDouble() / WAV_TARGET_RATE.toDouble(),
                    file = wavFile,
                    mimeType = "audio/wav",
                )
                chunkIdx++
                pcmOut.reset()
                samplesInChunk = 0
                chunkStartSample = totalTargetSamples
            }

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && chunkIdx < MAX_SONG_CHUNKS) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        val size = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (size < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, extractor.sampleTime.coerceAtLeast(0L), 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = decoder.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val ch = channels.coerceAtLeast(1)
                            val frames = shortBuf.remaining() / ch
                            val step = sampleRate.toDouble() / WAV_TARGET_RATE.toDouble()
                            var f = 0
                            while (f < frames) {
                                var sum = 0
                                for (c in 0 until ch) sum += shortBuf.get(f * ch + c).toInt()
                                val mono = (sum / ch).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                resampleAccum += 1.0
                                if (resampleAccum >= step) {
                                    resampleAccum -= step
                                    pcmOut.write(mono and 0xFF)
                                    pcmOut.write((mono ushr 8) and 0xFF)
                                    samplesInChunk++
                                    totalTargetSamples++
                                    if (samplesInChunk >= maxSamplesPerChunk) {
                                        flushWavChunk()
                                        if (chunkIdx >= MAX_SONG_CHUNKS) break
                                    }
                                }
                                f++
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            flushWavChunk()
            return chunks
        } catch (_: Throwable) {
            chunks.forEach { it.file.delete() }
            return emptyList()
        } finally {
            runCatching {
                codec?.stop()
                codec?.release()
            }
            runCatching { extractor.release() }
        }
    }

    private fun writeWavFile(file: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray())
            putInt(pcmData.size)
        }.array()
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmData)
        }
    }

    private suspend fun extractRemoteSlices(
        sourceUrlOrPath: String,
        totalDurationMs: Long,
        tempDir: File,
    ): List<ExtractedAudioChunk> {
        val chunks = ArrayList<ExtractedAudioChunk>()
        val count = ((totalDurationMs + SONG_SLICE_DURATION_MS - 1) / SONG_SLICE_DURATION_MS)
            .toInt()
            .coerceIn(1, MAX_SONG_CHUNKS)
        for (i in 0 until count) {
            val startMs = i * SONG_SLICE_DURATION_MS
            val outFile = File(tempDir, "song_chunk_$i.m4a")
            val ok = extractMovieAudioChunk(
                sourceUrlOrPath = sourceUrlOrPath,
                startMs = startMs,
                durationMs = SONG_SLICE_DURATION_MS,
                outFile = outFile,
            )
            if (ok && outFile.length() > 0L) {
                chunks += ExtractedAudioChunk(
                    chunkIndex = i,
                    offsetSec = startMs / 1000.0,
                    file = outFile,
                    mimeType = "audio/mp4",
                )
            }
        }
        return chunks
    }

    private fun probeContainerInfo(path: String): Pair<String, String>? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty().lowercase()
                if (mime.startsWith("audio/")) {
                    return when (mime) {
                        MediaFormat.MIMETYPE_AUDIO_OPUS, MediaFormat.MIMETYPE_AUDIO_VORBIS -> "webm" to "audio/webm"
                        MediaFormat.MIMETYPE_AUDIO_AAC, "audio/mp4" -> "m4a" to "audio/mp4"
                        MediaFormat.MIMETYPE_AUDIO_MPEG -> "mp3" to "audio/mpeg"
                        MediaFormat.MIMETYPE_AUDIO_RAW -> "wav" to "audio/wav"
                        else -> null
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }
}
