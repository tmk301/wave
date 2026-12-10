/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.movies

import kotlinx.serialization.Serializable

@Serializable
data class WaveMovie(
    val id: String,
    val tmdbId: Int? = null,
    val title: String,
    val originalTitle: String = "",
    val year: Int = 2020,
    val durationSec: Int = 600,
    val genres: List<String> = emptyList(),
    val synopsis: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val streamUrl: String = "",
    val downloadUrl: String = "",
    val license: String = "CC BY",
    val attribution: String = "",
    val sizeHintMb: Int = 50,
    val rating: Double? = null,
    val featured: Boolean = false,
    val tmdbAttributed: Boolean = false,
)

@Serializable
data class MoviesApiPayload(
    val movies: List<WaveMovie> = emptyList(),
    val updatedAt: String = "",
    val tmdbEnriched: Boolean = false,
)

@Serializable
data class MovieWatchProgress(
    val movieId: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
) {
    val fraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isCompleted: Boolean
        get() = durationMs > 0L && fraction >= COMPLETION_THRESHOLD

    val isResumable: Boolean
        get() = positionMs >= MIN_RESUME_MS && !isCompleted

    val remainingMinutes: Int
        get() {
            if (durationMs <= 0L) return 0
            val leftMs = (durationMs - positionMs).coerceAtLeast(0L)
            return ((leftMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        }

    companion object {
        const val MIN_RESUME_MS = 5_000L
        const val COMPLETION_THRESHOLD = 0.95f
    }
}

@Serializable
enum class MovieDownloadStatus {
    IDLE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Serializable
data class MovieDownloadRecord(
    val movieId: String,
    val status: MovieDownloadStatus = MovieDownloadStatus.IDLE,
    val percent: Int = 0,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val filePath: String? = null,
    val error: String? = null,
    val updatedAtMs: Long = 0L,
)

@Serializable
internal data class MovieCatalogCache(
    val movies: List<WaveMovie> = emptyList(),
    val updatedAtMs: Long = 0L,
    val schemaVersion: Int = 1,
)
