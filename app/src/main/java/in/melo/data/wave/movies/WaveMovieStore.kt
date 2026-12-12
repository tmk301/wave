/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.movies

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Atomic file-backed offline store for Wave Movies: catalog cache, watch/resume history,
 * and offline download metadata. Pure JVM-testable via [rootDir].
 */
class WaveMovieStore(private val rootDir: File) {
    private val catalogFile = File(rootDir, "catalog.json")
    private val progressFile = File(rootDir, "watch-progress.json")
    private val downloadsFile = File(rootDir, "downloads.json")
    val mediaDir = File(rootDir, "movie-files")

    private val mutableMovies = MutableStateFlow<List<WaveMovie>>(emptyList())
    val movies: StateFlow<List<WaveMovie>> = mutableMovies.asStateFlow()

    private val mutableLastUpdatedMs = MutableStateFlow(0L)
    val lastUpdatedMs: StateFlow<Long> = mutableLastUpdatedMs.asStateFlow()

    private val mutableProgress = MutableStateFlow<Map<String, MovieWatchProgress>>(emptyMap())
    val progress: StateFlow<Map<String, MovieWatchProgress>> = mutableProgress.asStateFlow()

    private val mutableDownloads = MutableStateFlow<Map<String, MovieDownloadRecord>>(emptyMap())
    val downloads: StateFlow<Map<String, MovieDownloadRecord>> = mutableDownloads.asStateFlow()

    private var loaded = false

    @Synchronized
    fun ensureLoaded(seedMovies: () -> List<WaveMovie> = { emptyList() }) {
        if (loaded) return
        loaded = true

        val cachedCatalog = readJson<MovieCatalogCache>(catalogFile)
        val validCache = cachedCatalog != null &&
            cachedCatalog.movies.isNotEmpty() &&
            cachedCatalog.schemaVersion >= CATALOG_SCHEMA_VERSION &&
            cachedCatalog.movies.none { LEGACY_BROKEN_HOST in it.streamUrl }
        if (validCache) {
            val reconciled = withSeedDurations(
                cachedCatalog!!.movies,
                runCatching { seedMovies() }.getOrDefault(emptyList()),
            )
            mutableMovies.value = reconciled
            mutableLastUpdatedMs.value = cachedCatalog.updatedAtMs
            if (reconciled != cachedCatalog.movies) {
                writeJson(catalogFile, cachedCatalog.copy(movies = reconciled))
            }
        } else {
            val seed = seedMovies()
            mutableMovies.value = seed
            mutableLastUpdatedMs.value = 0L
            if (seed.isNotEmpty()) {
                writeJson(catalogFile, MovieCatalogCache(seed, 0L, CATALOG_SCHEMA_VERSION))
            }
        }

        val storedProgress = readJson<List<MovieWatchProgress>>(progressFile).orEmpty()
        mutableProgress.value = storedProgress.associateBy { it.movieId }

        val storedDownloads = readJson<List<MovieDownloadRecord>>(downloadsFile).orEmpty()
        val reconciled = storedDownloads.map { record ->
            if (record.status == MovieDownloadStatus.COMPLETED) {
                val exists = record.filePath?.let { File(it).isFile } == true
                if (exists) record else record.copy(status = MovieDownloadStatus.IDLE, percent = 0, filePath = null)
            } else {
                record
            }
        }.filter { it.status != MovieDownloadStatus.IDLE }
        mutableDownloads.value = reconciled.associateBy { it.movieId }
    }

    @Synchronized
    fun saveCatalog(movies: List<WaveMovie>, updatedAtMs: Long = System.currentTimeMillis()) {
        if (movies.isEmpty()) return
        mutableMovies.value = movies
        mutableLastUpdatedMs.value = updatedAtMs
        writeJson(catalogFile, MovieCatalogCache(movies, updatedAtMs, CATALOG_SCHEMA_VERSION))
    }

    @Synchronized
    fun saveProgress(movieId: String, positionMs: Long, durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (movieId.isBlank() || durationMs <= 0L) return
        val clampedPos = positionMs.coerceIn(0L, durationMs)
        val entry = MovieWatchProgress(
            movieId = movieId,
            positionMs = clampedPos,
            durationMs = durationMs,
            updatedAtMs = nowMs,
        )
        val next = mutableProgress.value.toMutableMap()
        next[movieId] = entry
        mutableProgress.value = next
        writeJson(progressFile, next.values.sortedByDescending { it.updatedAtMs })
    }

    fun getProgress(movieId: String): MovieWatchProgress? = mutableProgress.value[movieId]

    fun continueWatching(): List<Pair<WaveMovie, MovieWatchProgress>> {
        val byId = mutableMovies.value.associateBy { it.id }
        return mutableProgress.value.values
            .filter { it.isResumable }
            .sortedByDescending { it.updatedAtMs }
            .mapNotNull { p -> byId[p.movieId]?.let { it to p } }
    }

    @Synchronized
    fun clearWatchHistory() {
        mutableProgress.value = emptyMap()
        progressFile.delete()
    }

    @Synchronized
    fun updateDownload(record: MovieDownloadRecord) {
        val next = mutableDownloads.value.toMutableMap()
        if (record.status == MovieDownloadStatus.IDLE) {
            next.remove(record.movieId)
        } else {
            next[record.movieId] = record
        }
        mutableDownloads.value = next
        writeJson(downloadsFile, next.values.toList())
    }

    fun completedFileFor(movieId: String): File? {
        val rec = mutableDownloads.value[movieId] ?: return null
        if (rec.status != MovieDownloadStatus.COMPLETED) return null
        val file = rec.filePath?.let(::File) ?: return null
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    fun movieTargetFile(movieId: String): File {
        mediaDir.mkdirs()
        val safe = movieId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(mediaDir, "$safe.mp4")
    }

    fun moviePartFile(movieId: String): File {
        mediaDir.mkdirs()
        val safe = movieId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(mediaDir, "$safe.mp4.part")
    }

    @Synchronized
    fun deleteDownload(movieId: String) {
        movieTargetFile(movieId).delete()
        moviePartFile(movieId).delete()
        updateDownload(MovieDownloadRecord(movieId = movieId, status = MovieDownloadStatus.IDLE))
    }

    fun totalDownloadedBytes(): Long =
        mutableDownloads.value.values
            .filter { it.status == MovieDownloadStatus.COMPLETED }
            .sumOf { rec -> rec.filePath?.let { File(it).takeIf(File::isFile)?.length() } ?: rec.bytesDownloaded }

    private inline fun <reified T> readJson(file: File): T? {
        if (!file.isFile) return null
        return try {
            JSON.decodeFromString<T>(file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private inline fun <reified T> writeJson(file: File, value: T) {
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
        internal const val CATALOG_SCHEMA_VERSION = 2
        private const val LEGACY_BROKEN_HOST = "gtv-videos-bucket"

        internal fun withSeedDurations(movies: List<WaveMovie>, seedMovies: List<WaveMovie>): List<WaveMovie> {
            if (movies.isEmpty() || seedMovies.isEmpty()) return movies
            val seedDurations = seedMovies.associate { it.id to it.durationSec }
            return movies.map { movie ->
                val seeded = seedDurations[movie.id]
                if (seeded != null && seeded > 0 && seeded != movie.durationSec) movie.copy(durationSec = seeded) else movie
            }
        }

        internal val JSON = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }
    }
}
