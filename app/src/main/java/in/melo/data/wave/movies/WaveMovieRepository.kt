/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.movies

import android.content.Context
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.wave.WaveApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Offline-first Movies repository ("Lưu trước – hiện ngay – cập nhật sau").
 * Loads cached catalog or bundled open-license seed immediately, then refreshes from `wave-api` in background.
 */
class WaveMovieRepository internal constructor(
    val store: WaveMovieStore,
    private val seedLoader: () -> List<WaveMovie>,
    private val remoteFetcher: suspend () -> String?,
) {
    val movies: StateFlow<List<WaveMovie>> = store.movies
    val lastUpdatedMs: StateFlow<Long> = store.lastUpdatedMs
    val progress: StateFlow<Map<String, MovieWatchProgress>> = store.progress
    val downloads: StateFlow<Map<String, MovieDownloadRecord>> = store.downloads

    private val mutableRefreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = mutableRefreshing.asStateFlow()

    fun ensureLoaded() {
        store.ensureLoaded(seedLoader)
    }

    fun findById(movieId: String): WaveMovie? {
        ensureLoaded()
        return store.movies.value.firstOrNull { it.id == movieId }
    }

    suspend fun refresh(force: Boolean = false): Boolean {
        ensureLoaded()
        val ageMs = System.currentTimeMillis() - store.lastUpdatedMs.value
        if (!force && store.lastUpdatedMs.value > 0L && ageMs < REFRESH_TTL_MS) {
            return false
        }
        mutableRefreshing.value = true
        return try {
            val raw = remoteFetcher() ?: return false
            val payload = runCatching {
                WaveMovieStore.JSON.decodeFromString<MoviesApiPayload>(raw)
            }.getOrNull() ?: return false
            if (payload.movies.isEmpty()) return false
            store.saveCatalog(withSeedDurations(payload.movies))
            true
        } finally {
            mutableRefreshing.value = false
        }
    }

    /**
     * The bundled seed's durations are measured from the files we stream, while the server may pass TMDB's
     * runtime, rounded to minutes and sometimes of another cut (Big Buck Bunny: 8:00 instead of 9:56).
     */
    private fun withSeedDurations(movies: List<WaveMovie>): List<WaveMovie> {
        val seedDurations = runCatching { seedLoader() }.getOrDefault(emptyList())
            .associate { it.id to it.durationSec }
        return movies.map { movie ->
            val seeded = seedDurations[movie.id]
            if (seeded != null && seeded > 0 && seeded != movie.durationSec) movie.copy(durationSec = seeded) else movie
        }
    }

    fun saveProgress(movieId: String, positionMs: Long, durationMs: Long) {
        ensureLoaded()
        store.saveProgress(movieId, positionMs, durationMs)
    }

    fun clearWatchHistory() {
        ensureLoaded()
        store.clearWatchHistory()
    }

    fun download(context: Context, movie: WaveMovie) {
        ensureLoaded()
        WaveMovieDownloadWorker.enqueue(context, movie)
    }

    fun cancelOrDeleteDownload(context: Context, movieId: String) {
        ensureLoaded()
        WaveMovieDownloadWorker.cancel(context, movieId)
    }

    fun completedFileFor(movieId: String): File? {
        ensureLoaded()
        return store.completedFileFor(movieId)
    }

    companion object {
        private const val REFRESH_TTL_MS = 6 * 60 * 60_000L
        @Volatile private var instance: WaveMovieRepository? = null

        fun get(context: Context): WaveMovieRepository = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(appContext: Context): WaveMovieRepository {
            val store = WaveMovieStore(File(appContext.noBackupFilesDir, "wave/movies"))
            val seedLoader: () -> List<WaveMovie> = {
                runCatching {
                    appContext.assets.open("wave_movies_seed.json").bufferedReader().use { reader ->
                        WaveMovieStore.JSON.decodeFromString<MoviesApiPayload>(reader.readText()).movies
                    }
                }.getOrDefault(emptyList())
            }
            val remoteFetcher: suspend () -> String? = {
                withContext(Dispatchers.IO) {
                    if (!NetworkMonitor.online.value) return@withContext null
                    val base = WaveApiClient.resolveBaseUrl(appContext) ?: return@withContext null
                    val lang = `in`.melo.utils.AppLocales.effectiveLocale(appContext).language.ifBlank { "vi" }
                    WaveApiClient.getText("$base/api/movies?lang=$lang")
                }
            }
            return WaveMovieRepository(store, seedLoader, remoteFetcher).apply { ensureLoaded() }
        }
    }
}
