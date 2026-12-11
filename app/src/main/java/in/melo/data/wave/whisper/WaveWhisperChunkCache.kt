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
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException
import java.security.MessageDigest

@Serializable
data class CachedSongChunk(
    val chunkIndex: Int,
    val language: String = "",
    val segments: List<WhisperSegment> = emptyList(),
    val savedAtMs: Long = 0L,
)

/**
 * 24-hour local resume cache for partially transcribed multi-chunk songs.
 * Prevents re-uploading already-transcribed chunks if a long track fails midway.
 */
class WaveWhisperChunkCache(private val rootDir: File) {
    private fun trackDir(trackId: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(trackId.toByteArray())
        val hex = digest.take(10).joinToString("") { "%02x".format(it) }
        return File(rootDir, hex)
    }

    private fun chunkFile(trackId: String, chunkIndex: Int): File =
        File(trackDir(trackId), "chunk_$chunkIndex.json")

    @Synchronized
    fun readChunk(trackId: String, chunkIndex: Int, nowMs: Long = System.currentTimeMillis()): CachedSongChunk? {
        val file = chunkFile(trackId, chunkIndex)
        if (!file.isFile) return null
        val decoded = try {
            WaveSubtitleStore.JSON.decodeFromString<CachedSongChunk>(file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        if (decoded.savedAtMs <= 0L || nowMs - decoded.savedAtMs > TTL_MS) {
            file.delete()
            return null
        }
        return decoded
    }

    @Synchronized
    fun saveChunk(
        trackId: String,
        chunkIndex: Int,
        language: String,
        segments: List<WhisperSegment>,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val file = chunkFile(trackId, chunkIndex)
        val tmp = File(file.path + ".tmp")
        try {
            file.parentFile?.mkdirs()
            val entry = CachedSongChunk(
                chunkIndex = chunkIndex,
                language = language,
                segments = segments,
                savedAtMs = nowMs,
            )
            tmp.writeText(WaveSubtitleStore.JSON.encodeToString(entry))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    @Synchronized
    fun clearTrack(trackId: String) {
        trackDir(trackId).deleteRecursively()
    }

    @Synchronized
    fun pruneExpired(nowMs: Long = System.currentTimeMillis()) {
        val dirs = rootDir.listFiles() ?: return
        for (dir in dirs) {
            if (!dir.isDirectory) continue
            val newest = dir.listFiles()?.maxOfOrNull { it.lastModified() } ?: dir.lastModified()
            if (nowMs - newest > TTL_MS) {
                dir.deleteRecursively()
            }
        }
    }

    companion object {
        const val TTL_MS = 24 * 60 * 60_000L
        @Volatile private var instance: WaveWhisperChunkCache? = null

        fun get(context: Context): WaveWhisperChunkCache = instance ?: synchronized(this) {
            instance ?: WaveWhisperChunkCache(File(context.applicationContext.cacheDir, "whisper_progress"))
                .also { instance = it }
        }
    }
}
