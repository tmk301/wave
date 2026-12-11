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
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Persistent local cache of Whisper AI movie subtitle chunks so re-watching or offline playback
 * never re-transcribes already processed chunks.
 */
class WaveSubtitleStore(private val rootDir: File) {
    private fun fileFor(movieId: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(movieId.toByteArray())
        val hex = digest.take(10).joinToString("") { "%02x".format(it) }
        return File(rootDir, "$hex.json")
    }

    @Synchronized
    fun readAllChunks(movieId: String): Map<Int, List<WhisperSegment>> =
        readFile(movieId)?.chunks.orEmpty()

    @Synchronized
    fun getChunk(movieId: String, chunkIndex: Int): List<WhisperSegment>? =
        readFile(movieId)?.chunks?.get(chunkIndex)

    @Synchronized
    fun hasChunkSatisfying(movieId: String, chunkIndex: Int, requireVietnamese: Boolean): Boolean {
        val entry = readFile(movieId) ?: return false
        val segs = entry.chunks[chunkIndex] ?: return false
        if (!requireVietnamese) return true
        if (segs.isEmpty()) return true
        if (entry.language.startsWith("vi", ignoreCase = true)) return true
        return segs.any { !it.translatedText.isNullOrBlank() }
    }

    @Synchronized
    fun saveChunk(
        movieId: String,
        chunkIndex: Int,
        segments: List<WhisperSegment>,
        language: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ): Map<Int, List<WhisperSegment>> {
        val existing = readFile(movieId)
        val mergedChunks = (existing?.chunks.orEmpty()).toMutableMap()
        val prev = mergedChunks[chunkIndex]
        // Preserve previously translated lines if a new response only contains original text.
        mergedChunks[chunkIndex] = if (prev != null && segments.none { !it.translatedText.isNullOrBlank() } && prev.any { !it.translatedText.isNullOrBlank() }) {
            prev
        } else {
            segments
        }
        val next = MovieSubtitleCacheFile(
            movieId = movieId,
            language = language.ifBlank { existing?.language.orEmpty() },
            chunks = mergedChunks,
            updatedAtMs = nowMs,
        )
        writeFile(fileFor(movieId), next)
        return mergedChunks
    }

    @Synchronized
    fun clearMovie(movieId: String) {
        fileFor(movieId).delete()
    }

    private fun readFile(movieId: String): MovieSubtitleCacheFile? {
        val file = fileFor(movieId)
        if (!file.isFile) return null
        return try {
            JSON.decodeFromString<MovieSubtitleCacheFile>(file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun writeFile(file: File, value: MovieSubtitleCacheFile) {
        val tmp = File(file.path + ".tmp")
        try {
            file.parentFile?.mkdirs()
            tmp.writeText(JSON.encodeToString(value))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    companion object {
        @Volatile private var instance: WaveSubtitleStore? = null

        fun get(context: Context): WaveSubtitleStore = instance ?: synchronized(this) {
            instance ?: WaveSubtitleStore(File(context.applicationContext.noBackupFilesDir, "wave/subtitles"))
                .also { instance = it }
        }

        internal val JSON = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }
    }
}
