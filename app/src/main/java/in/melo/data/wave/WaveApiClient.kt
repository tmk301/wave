/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave

import android.content.Context
import `in`.melo.BuildConfig
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Shared HTTPS client for the Wave proxy (`wave-api`).
 * Never holds or embeds third-party API keys; applies exponential backoff on transient failures.
 */
object WaveApiClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val movieStreamHttp: OkHttpClient = okHttp.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun resolveBaseUrl(context: Context): String? {
        val custom = SettingsStore.get(context).settings.value.waveApiCustomUrl.trim().trimEnd('/')
        val candidate = custom.ifBlank { BuildConfig.WAVE_API_BASE_URL.trim().trimEnd('/') }
        return candidate.takeIf { isAllowedProxyUrl(it) }
    }

    internal fun isAllowedProxyUrl(url: String): Boolean {
        if (url.isBlank()) return false
        return url.startsWith("https://") ||
            url.startsWith("http://localhost") ||
            url.startsWith("http://127.0.0.1")
    }

    suspend fun getText(url: String, maxAttempts: Int = 2): String? = withContext(Dispatchers.IO) {
        if (!NetworkMonitor.online.value) return@withContext null
        executeWithBackoff(
            request = Request.Builder()
                .url(url)
                .header("Accept", "application/json, application/rss+xml, application/xml, text/xml")
                .header("User-Agent", "WaveApp/${BuildConfig.VERSION_NAME}")
                .get()
                .build(),
            maxAttempts = maxAttempts,
        )
    }

    suspend fun postJson(url: String, bodyJson: String, maxAttempts: Int = 2): String? = withContext(Dispatchers.IO) {
        if (!NetworkMonitor.online.value) return@withContext null
        executeWithBackoff(
            request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "WaveApp/${BuildConfig.VERSION_NAME}")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build(),
            maxAttempts = maxAttempts,
        )
    }

    private suspend fun executeWithBackoff(request: Request, maxAttempts: Int): String? {
        var backoffMs = 400L
        repeat(maxAttempts.coerceAtLeast(1)) { attempt ->
            try {
                okHttp.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        return response.body.string()
                    }
                    val retryable = response.code == 429 || response.code in 502..504
                    if (!retryable || attempt == maxAttempts - 1) return null
                }
            } catch (_: IOException) {
                if (attempt == maxAttempts - 1) return null
            }
            delay(backoffMs)
            backoffMs *= 2
        }
        return null
    }
}
