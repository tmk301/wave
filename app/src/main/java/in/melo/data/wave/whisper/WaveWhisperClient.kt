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
import androidx.annotation.StringRes
import `in`.melo.BuildConfig
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.isLocalTrack
import `in`.melo.data.wave.WaveApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed interface WhisperResult<out T> {
    data class Success<T>(val data: T) : WhisperResult<T>
    data class Failure(val code: String) : WhisperResult<Nothing>
}

/** The message for a [WhisperResult.Failure] code, shared by movie subtitles and song lyrics. */
@StringRes
fun whisperErrorMessageRes(code: String): Int = when (code) {
    "offline" -> R.string.wave_whisper_error_offline
    "rate_limit" -> R.string.wave_whisper_error_rate_limit
    "no_speech" -> R.string.wave_whisper_error_no_speech
    else -> R.string.wave_whisper_error_generic
}

@Serializable
private data class SharedLyricsGetResponse(
    val found: Boolean = false,
    val trackId: String = "",
    val lrc: String = "",
    val language: String = "",
)

@Serializable
private data class SharedLyricsPostRequest(
    val trackId: String,
    val lrc: String,
    val language: String = "",
)

/**
 * Client for `POST /api/ai/whisper` (Cloudflare Workers AI `@cf/openai/whisper-large-v3-turbo`
 * + optional US-relayed Gemini translation) and `GET/POST /api/ai/lyrics` (shared permanent SQLite
 * `.lrc` store so online tracks never pay Whisper Neurons twice).
 */
object WaveWhisperClient {
    private val SHAREABLE_TRACK_ID_RE = Regex("^(ytm:track:[A-Za-z0-9_-]{6,24}|spotify:track:[A-Za-z0-9]{15,32})$")

    private val whisperHttp = WaveApiClient.okHttp.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun isShareableOnlineTrackId(trackId: String): Boolean =
        SHAREABLE_TRACK_ID_RE.matches(trackId.trim())

    /**
     * Fast zero-Neuron check against the shared Wave SQLite `.lrc` store for online tracks.
     * Local device files are never queried or uploaded to the shared store.
     */
    suspend fun fetchSharedLyrics(context: Context, trackId: String): String? = withContext(Dispatchers.IO) {
        if (!NetworkMonitor.online.value || !isShareableOnlineTrackId(trackId)) return@withContext null
        val baseUrl = WaveApiClient.resolveBaseUrl(context) ?: return@withContext null
        val encoded = URLEncoder.encode(trackId, "UTF-8")
        val raw = WaveApiClient.getText("$baseUrl/api/ai/lyrics?trackId=$encoded", maxAttempts = 1) ?: return@withContext null
        val parsed = runCatching { WaveSubtitleStore.JSON.decodeFromString<SharedLyricsGetResponse>(raw) }.getOrNull()
        parsed?.takeIf { it.found && WhisperLrcFormatter.isWhisperGeneratedLrc(it.lrc) }?.lrc
    }

    /** Best-effort publish of finished Whisper `.lrc` for online tracks so future lookups are free. */
    suspend fun publishSharedLyrics(
        context: Context,
        trackId: String,
        lrc: String,
        language: String = "",
    ) = withContext(Dispatchers.IO) {
        if (!NetworkMonitor.online.value || !isShareableOnlineTrackId(trackId)) return@withContext
        if (!WhisperLrcFormatter.isWhisperGeneratedLrc(lrc)) return@withContext
        val baseUrl = WaveApiClient.resolveBaseUrl(context) ?: return@withContext
        val body = WaveSubtitleStore.JSON.encodeToString(
            SharedLyricsPostRequest(trackId = trackId, lrc = lrc, language = language)
        )
        runCatching { WaveApiClient.postJson("$baseUrl/api/ai/lyrics", body, maxAttempts = 1) }
    }

    suspend fun transcribeAudioChunk(
        context: Context,
        mediaId: String,
        chunkIndex: Int,
        chunkOffsetSec: Double,
        audioFile: File,
        mimeType: String = "audio/mp4",
        mode: String = "subtitle",
        language: String? = null,
        translateTo: String? = null,
    ): WhisperResult<WhisperApiResponse> = withContext(Dispatchers.IO) {
        if (!NetworkMonitor.online.value) return@withContext WhisperResult.Failure("offline")
        val baseUrl = WaveApiClient.resolveBaseUrl(context) ?: return@withContext WhisperResult.Failure("no_server")
        if (!audioFile.isFile || audioFile.length() == 0L) return@withContext WhisperResult.Failure("empty_audio")

        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("mediaId", mediaId)
            .addFormDataPart("chunkIndex", chunkIndex.toString())
            .addFormDataPart("chunkOffsetSec", chunkOffsetSec.toString())
            .addFormDataPart("mode", mode)
            .addFormDataPart(
                "audio",
                audioFile.name,
                audioFile.asRequestBody(mimeType.toMediaType()),
            )
        if (!language.isNullOrBlank()) bodyBuilder.addFormDataPart("language", language)
        if (!translateTo.isNullOrBlank()) bodyBuilder.addFormDataPart("translateTo", translateTo)

        val request = Request.Builder()
            .url("$baseUrl/api/ai/whisper")
            .header("Accept", "application/json")
            .header("User-Agent", "WaveApp/${BuildConfig.VERSION_NAME}")
            .post(bodyBuilder.build())
            .build()

        try {
            whisperHttp.newCall(request).execute().use { response ->
                val text = response.body.string()
                if (!response.isSuccessful) {
                    val code = when (response.code) {
                        429 -> "rate_limit"
                        413 -> "too_large"
                        503 -> "not_configured"
                        else -> "http_${response.code}"
                    }
                    return@withContext WhisperResult.Failure(code)
                }
                val decoded = runCatching {
                    WaveSubtitleStore.JSON.decodeFromString<WhisperApiResponse>(text)
                }.getOrNull() ?: return@withContext WhisperResult.Failure("parse_error")
                WhisperResult.Success(decoded)
            }
        } catch (_: IOException) {
            WhisperResult.Failure("network_error")
        }
    }

    suspend fun transcribeSongToLrc(
        context: Context,
        music: Music,
        onStage: (stage: String) -> Unit = {},
    ): WhisperResult<String> = withContext(Dispatchers.IO) {
        if (!NetworkMonitor.online.value) return@withContext WhisperResult.Failure("offline")

        // Step 0: Zero-cost shared cloud cache lookup for online tracks before extracting audio.
        if (!music.isLocalTrack && isShareableOnlineTrackId(music.id)) {
            val shared = fetchSharedLyrics(context, music.id)
            if (!shared.isNullOrBlank()) {
                return@withContext WhisperResult.Success(shared)
            }
        }

        val chunkCache = WaveWhisperChunkCache.get(context)
        chunkCache.pruneExpired()

        val tempDir = File(context.cacheDir, "whisper/song_${System.nanoTime()}")
        try {
            onStage("extracting")
            val chunks = WaveAudioChunkExtractor.extractSongAudioChunks(context, music, tempDir)
            if (chunks.isEmpty()) return@withContext WhisperResult.Failure("extract_failed")

            onStage("transcribing")
            val segmentsByChunk = LinkedHashMap<Int, List<WhisperSegment>>()
            var detectedLanguage = ""
            val missingChunks = ArrayList<ExtractedAudioChunk>()

            for (chunk in chunks) {
                val cached = chunkCache.readChunk(music.id, chunk.chunkIndex)
                if (cached != null) {
                    segmentsByChunk[chunk.chunkIndex] = cached.segments
                    if (detectedLanguage.isBlank() && cached.language.isNotBlank()) {
                        detectedLanguage = cached.language
                    }
                } else {
                    missingChunks += chunk
                }
            }

            var failedError: String? = null
            var abortEarly = false
            for (batch in missingChunks.chunked(2)) {
                if (abortEarly) break
                val batchResults = coroutineScope {
                    batch.map { chunk ->
                        async(Dispatchers.IO) {
                            chunk to transcribeAudioChunk(
                                context = context,
                                mediaId = "track_${music.id}",
                                chunkIndex = chunk.chunkIndex,
                                chunkOffsetSec = chunk.offsetSec,
                                audioFile = chunk.file,
                                mimeType = chunk.mimeType,
                                mode = "lyrics",
                            )
                        }
                    }.awaitAll()
                }
                for ((chunk, res) in batchResults) {
                    when (res) {
                        is WhisperResult.Success -> {
                            segmentsByChunk[chunk.chunkIndex] = res.data.segments
                            if (detectedLanguage.isBlank() && res.data.language.isNotBlank()) {
                                detectedLanguage = res.data.language
                            }
                            chunkCache.saveChunk(music.id, chunk.chunkIndex, res.data.language, res.data.segments)
                        }
                        is WhisperResult.Failure -> {
                            failedError = res.code
                            if (res.code == "rate_limit" || res.code == "offline" || res.code == "not_configured") {
                                abortEarly = true
                            }
                        }
                    }
                }
            }

            // If any chunk failed, keep succeeded chunks cached for instant retry instead of saving truncated lyrics.
            if (failedError != null || segmentsByChunk.size < chunks.size) {
                return@withContext WhisperResult.Failure(failedError ?: "network_error")
            }

            val allSegments = WhisperLrcFormatter.dropHallucinations(
                chunks.flatMap { segmentsByChunk[it.chunkIndex].orEmpty() }
            )
            if (allSegments.isEmpty()) {
                chunkCache.clearTrack(music.id)
                return@withContext WhisperResult.Failure("no_speech")
            }

            val lrc = WhisperLrcFormatter.formatLrc(allSegments)
            if (lrc.isBlank()) {
                chunkCache.clearTrack(music.id)
                return@withContext WhisperResult.Failure("no_speech")
            }

            chunkCache.clearTrack(music.id)
            if (!music.isLocalTrack && isShareableOnlineTrackId(music.id)) {
                publishSharedLyrics(context, music.id, lrc, detectedLanguage)
            }
            WhisperResult.Success(lrc)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
