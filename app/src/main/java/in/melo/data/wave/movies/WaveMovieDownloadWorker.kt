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
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import `in`.melo.data.wave.WaveApiClient
import kotlinx.coroutines.CancellationException
import okhttp3.Request
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Resumable WorkManager worker that downloads an open-license movie to private app storage.
 * Supports HTTP Range resume if the connection drops mid-transfer.
 */
class WaveMovieDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val movieId = inputData.getString(KEY_MOVIE_ID).orEmpty()
        val url = inputData.getString(KEY_URL).orEmpty()
        if (movieId.isBlank() || !url.startsWith("https://")) return Result.failure()

        val repo = WaveMovieRepository.get(applicationContext)
        val store = repo.store
        val target = store.movieTargetFile(movieId)
        val part = store.moviePartFile(movieId)

        if (target.isFile && target.length() > 0L) {
            store.updateDownload(
                MovieDownloadRecord(
                    movieId = movieId,
                    status = MovieDownloadStatus.COMPLETED,
                    percent = 100,
                    bytesDownloaded = target.length(),
                    totalBytes = target.length(),
                    filePath = target.absolutePath,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            return Result.success()
        }

        val existingBytes = if (part.isFile) part.length() else 0L
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "WaveApp/${`in`.melo.BuildConfig.VERSION_NAME}")
            .get()
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        return try {
            WaveApiClient.movieStreamHttp.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    store.updateDownload(
                        MovieDownloadRecord(
                            movieId = movieId,
                            status = MovieDownloadStatus.FAILED,
                            error = "HTTP ${response.code}",
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    )
                    return if (response.code in 500..599) Result.retry() else Result.failure()
                }

                val isResuming = response.code == 206 && existingBytes > 0L
                val body = response.body
                val contentLength = body.contentLength()
                val totalBytes = if (contentLength > 0L) {
                    if (isResuming) existingBytes + contentLength else contentLength
                } else {
                    0L
                }

                var downloaded = if (isResuming) existingBytes else 0L
                var lastReportMs = 0L

                FileOutputStream(part, isResuming).use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (isStopped) {
                                return Result.failure()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 250L) {
                                lastReportMs = now
                                val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99) else 0
                                store.updateDownload(
                                    MovieDownloadRecord(
                                        movieId = movieId,
                                        status = MovieDownloadStatus.DOWNLOADING,
                                        percent = pct,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        updatedAtMs = now,
                                    )
                                )
                            }
                        }
                    }
                }

                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                val finalSize = target.length()
                store.updateDownload(
                    MovieDownloadRecord(
                        movieId = movieId,
                        status = MovieDownloadStatus.COMPLETED,
                        percent = 100,
                        bytesDownloaded = finalSize,
                        totalBytes = finalSize,
                        filePath = target.absolutePath,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                )
                Result.success()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (io: IOException) {
            store.updateDownload(
                MovieDownloadRecord(
                    movieId = movieId,
                    status = MovieDownloadStatus.QUEUED,
                    bytesDownloaded = if (part.isFile) part.length() else 0L,
                    error = io.message,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            Result.retry()
        }
    }

    companion object {
        const val KEY_MOVIE_ID = "movie_id"
        const val KEY_URL = "movie_url"

        fun workName(movieId: String) = "wave_movie_dl_$movieId"

        fun enqueue(context: Context, movie: WaveMovie) {
            val url = movie.downloadUrl.ifBlank { movie.streamUrl }
            if (!url.startsWith("https://")) return
            val repo = WaveMovieRepository.get(context)
            repo.store.updateDownload(
                MovieDownloadRecord(
                    movieId = movie.id,
                    status = MovieDownloadStatus.QUEUED,
                    percent = 0,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            val request = OneTimeWorkRequestBuilder<WaveMovieDownloadWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_MOVIE_ID, movie.id)
                        .putString(KEY_URL, url)
                        .build()
                )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(workName(movie.id), ExistingWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context, movieId: String) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(movieId))
            WaveMovieRepository.get(context).store.deleteDownload(movieId)
        }
    }
}
