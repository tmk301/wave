/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.wave.WaveApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Offline-first News + Custom Sources + AI Summary repository.
 * Reads cached RSS/Atom/JSON articles immediately, syncs enabled built-in and custom sources in
 * background from `wave-api` (or direct XML/JSON fallback), schedules a WorkManager retry when
 * offline, and summarizes via `wave-api` Gemini proxy with local cache and deterministic fallback.
 */
class WaveNewsRepository internal constructor(
    val store: WaveNewsStore,
    private val proxyNewsFetcher: suspend (topic: String) -> String?,
    private val directRssFetcher: suspend (url: String) -> String?,
    private val aiSummaryFetcher: suspend (SummarizeApiRequest) -> SummarizeApiResponse?,
    private val scheduleOfflineRetry: () -> Unit = {},
    private val isOnline: () -> Boolean = { true },
    private val proxyDiscoverFetcher: suspend (encodedUrl: String) -> String? = { null },
    private val proxyCustomFeedFetcher: suspend (CustomNewsSource, Int) -> String? = { _, _ -> null },
) {
    val feed: StateFlow<List<WaveArticle>> = store.feed
    val lastUpdatedMs: StateFlow<Long> = store.lastUpdatedMs
    val savedArticles: StateFlow<List<WaveArticle>> = store.savedArticles
    val summaries: StateFlow<Map<String, ArticleAiSummary>> = store.summaries
    val readHistory: StateFlow<List<ReadArticleRecord>> = store.readHistory
    val customSources: StateFlow<List<CustomNewsSource>> = store.customSources
    val disabledDefaultSources: StateFlow<Set<String>> = store.disabledDefaultSources

    private val mutableRefreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = mutableRefreshing.asStateFlow()

    fun ensureLoaded() {
        store.ensureLoaded()
    }

    fun findArticle(articleId: String): WaveArticle? = store.findArticle(articleId)

    fun toggleSave(article: WaveArticle): Boolean = store.toggleSave(article)

    fun recordRead(article: WaveArticle) = store.recordRead(article)

    fun clearReadHistory() = store.clearReadHistory()

    fun clearSavedArticles() = store.clearSavedArticles()

    suspend fun discoverFeed(rawInput: String): FeedDiscoveryOutcome = withContext(Dispatchers.IO) {
        RssFeedDiscovery.discover(
            rawInput = rawInput,
            proxyDiscoverFetcher = proxyDiscoverFetcher,
            directTextFetcher = directRssFetcher,
        )
    }

    fun upsertCustomSource(source: CustomNewsSource) {
        store.upsertCustomSource(source)
    }

    fun deleteCustomSource(sourceId: String) {
        store.deleteCustomSource(sourceId)
    }

    fun toggleCustomSource(sourceId: String, enabled: Boolean) {
        store.toggleCustomSource(sourceId, enabled)
    }

    fun setDefaultSourceEnabled(defaultSourceId: String, enabled: Boolean) {
        store.setDefaultSourceEnabled(defaultSourceId, enabled)
    }

    suspend fun refresh(topic: NewsTopic = NewsTopic.ALL, force: Boolean = false): Boolean {
        ensureLoaded()
        if (!isOnline()) {
            scheduleOfflineRetry()
            return false
        }
        val ageMs = System.currentTimeMillis() - store.lastUpdatedMs.value
        if (!force && store.feed.value.isNotEmpty() && ageMs < REFRESH_TTL_MS && topic == NewsTopic.ALL) {
            return false
        }
        mutableRefreshing.value = true
        return try {
            val topicKey = if (topic == NewsTopic.SAVED) NewsTopic.ALL.apiKey else topic.apiKey
            val disabledDefaults = store.disabledDefaultSources.value
            val enabledDefaultCount = NewsSourceDirectory.defaultOutlets.count { it.id !in disabledDefaults }

            val (defaultArticles, customArticles) = coroutineScope {
                val defaultsDeferred = async(Dispatchers.IO) {
                    if (enabledDefaultCount == 0) {
                        emptyList()
                    } else {
                        val fromProxy = fetchViaProxy(topicKey).filterNot { it.sourceId in disabledDefaults }
                        if (fromProxy.isNotEmpty()) fromProxy else fetchDirectly(topicKey, disabledDefaults)
                    }
                }
                val customDeferred = async(Dispatchers.IO) {
                    fetchEnabledCustomFeeds(topicKey)
                }
                defaultsDeferred.await() to customDeferred.await()
            }

            val seen = HashSet<String>()
            val merged = (customArticles + defaultArticles)
                .filter { seen.add(it.id) }
                .sortedByDescending { it.publishedAtMs }

            if (merged.isNotEmpty()) {
                store.saveFeed(merged)
                true
            } else {
                false
            }
        } finally {
            mutableRefreshing.value = false
        }
    }

    private suspend fun fetchViaProxy(topicKey: String): List<WaveArticle> {
        val raw = proxyNewsFetcher(topicKey) ?: return emptyList()
        return runCatching {
            WaveNewsStore.JSON.decodeFromString<NewsApiPayload>(raw).articles.map(RssXmlParser::withDecodedText)
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchDirectly(topicKey: String, disabledDefaults: Set<String>): List<WaveArticle> = coroutineScope {
        val allowed = RssXmlParser.officialFeeds.filterNot { it.sourceId in disabledDefaults }
        val specs = if (topicKey == NewsTopic.ALL.apiKey) {
            allowed.filter {
                it.topic == "thoi-su" || it.topic == "cong-nghe" || it.topic == "giai-tri" || it.topic == "kinh-doanh"
            }
        } else {
            allowed.filter { it.topic == topicKey }
        }
        val perFeedLimit = if (topicKey == NewsTopic.ALL.apiKey) 6 else 12
        val parsed = specs.map { spec ->
            async(Dispatchers.IO) {
                val xml = directRssFetcher(spec.url) ?: return@async emptyList()
                RssXmlParser.parse(xml, spec, limit = perFeedLimit)
            }
        }.awaitAll().flatten()
        val seen = HashSet<String>()
        parsed.filter { seen.add(it.id) }.sortedByDescending { it.publishedAtMs }
    }

    private suspend fun fetchEnabledCustomFeeds(topicKey: String): List<WaveArticle> = coroutineScope {
        val activeCustom = store.customSources.value.filter { source ->
            source.enabled && (topicKey == NewsTopic.ALL.apiKey || source.topic == topicKey)
        }
        if (activeCustom.isEmpty()) return@coroutineScope emptyList()
        val limit = if (topicKey == NewsTopic.ALL.apiKey) 12 else 20

        activeCustom.map { source ->
            async(Dispatchers.IO) {
                val viaProxy = proxyCustomFeedFetcher(source, limit)?.let { raw ->
                    runCatching {
                        WaveNewsStore.JSON.decodeFromString<NewsApiPayload>(raw).articles.map(RssXmlParser::withDecodedText)
                    }.getOrNull()
                }.orEmpty()
                if (viaProxy.isNotEmpty()) {
                    viaProxy
                } else {
                    val raw = directRssFetcher(source.feedUrl) ?: return@async emptyList()
                    RssXmlParser.parse(
                        raw = raw,
                        spec = DirectRssFeedSpec(
                            sourceId = source.id,
                            sourceName = source.name,
                            topic = source.topic,
                            url = source.feedUrl,
                        ),
                        limit = limit,
                    )
                }
            }
        }.awaitAll().flatten()
    }

    /**
     * Fetches a 2-3 bullet summary respecting the user's AI toggle (`FR-16`, `FR-19`).
     * Never hits network when [aiEnabled] is false; caches AI responses locally for offline reading.
     */
    suspend fun getOrCreateSummary(
        article: WaveArticle,
        aiEnabled: Boolean,
        lang: String = "vi",
    ): SummaryState {
        ensureLoaded()
        if (!aiEnabled) return SummaryState.Disabled

        val normalizedLang = lang.trim().lowercase(Locale.ROOT).ifBlank { "vi" }
        val cacheKey = if (normalizedLang.startsWith("vi")) article.id else "${article.id}:$normalizedLang"
        val cached = store.getSummary(cacheKey)
        if (cached != null && (cached.aiGenerated || !isOnline())) {
            return SummaryState.Ready(cached)
        }

        if (isOnline()) {
            val remote = aiSummaryFetcher(
                SummarizeApiRequest(
                    articleId = article.id,
                    title = article.title,
                    description = article.description,
                    lang = normalizedLang,
                )
            )
            if (remote != null && remote.bullets.isNotEmpty()) {
                val summary = ArticleAiSummary(
                    articleId = cacheKey,
                    bullets = remote.bullets.take(3),
                    aiGenerated = true,
                    isLocalFallback = false,
                    model = remote.model,
                    updatedAtMs = System.currentTimeMillis(),
                )
                store.saveSummary(summary)
                return SummaryState.Ready(summary)
            }
        }

        val fallback = ExtractiveSummarizer.summarize(article).copy(articleId = cacheKey)
        store.saveSummary(fallback)
        return SummaryState.Ready(fallback)
    }

    companion object {
        private const val REFRESH_TTL_MS = 10 * 60_000L
        @Volatile private var instance: WaveNewsRepository? = null

        fun get(context: Context): WaveNewsRepository = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(appContext: Context): WaveNewsRepository {
            val store = WaveNewsStore(File(appContext.noBackupFilesDir, "wave/news"))
            val proxyNewsFetcher: suspend (String) -> String? = { topic ->
                withContext(Dispatchers.IO) {
                    val base = WaveApiClient.resolveBaseUrl(appContext) ?: return@withContext null
                    WaveApiClient.getText("$base/api/news?topic=$topic&limit=60")
                }
            }
            val directRssFetcher: suspend (String) -> String? = { url ->
                WaveApiClient.getText(url, maxAttempts = 1)
            }
            val proxyDiscoverFetcher: suspend (String) -> String? = { encodedUrl ->
                withContext(Dispatchers.IO) {
                    val base = WaveApiClient.resolveBaseUrl(appContext) ?: return@withContext null
                    WaveApiClient.getText("$base/api/news/discover?url=$encodedUrl", maxAttempts = 1)
                }
            }
            val proxyCustomFeedFetcher: suspend (CustomNewsSource, Int) -> String? = { source, limit ->
                withContext(Dispatchers.IO) {
                    val base = WaveApiClient.resolveBaseUrl(appContext) ?: return@withContext null
                    val urlEnc = URLEncoder.encode(source.feedUrl, "UTF-8")
                    val idEnc = URLEncoder.encode(source.id, "UTF-8")
                    val nameEnc = URLEncoder.encode(source.name, "UTF-8")
                    val topicEnc = URLEncoder.encode(source.topic, "UTF-8")
                    WaveApiClient.getText(
                        "$base/api/news/feed?url=$urlEnc&sourceId=$idEnc&name=$nameEnc&topic=$topicEnc&limit=$limit",
                        maxAttempts = 1,
                    )
                }
            }
            val aiSummaryFetcher: suspend (SummarizeApiRequest) -> SummarizeApiResponse? = { req ->
                withContext(Dispatchers.IO) {
                    if (!SettingsStore.get(appContext).settings.value.aiNewsSummaryEnabled) return@withContext null
                    val base = WaveApiClient.resolveBaseUrl(appContext) ?: return@withContext null
                    val body = WaveNewsStore.JSON.encodeToString(req)
                    val raw = WaveApiClient.postJson("$base/api/ai/summarize", body, maxAttempts = 2) ?: return@withContext null
                    runCatching { WaveNewsStore.JSON.decodeFromString<SummarizeApiResponse>(raw) }.getOrNull()
                }
            }
            return WaveNewsRepository(
                store = store,
                proxyNewsFetcher = proxyNewsFetcher,
                directRssFetcher = directRssFetcher,
                aiSummaryFetcher = aiSummaryFetcher,
                scheduleOfflineRetry = { WaveNewsSyncWorker.enqueue(appContext) },
                isOnline = { NetworkMonitor.online.value },
                proxyDiscoverFetcher = proxyDiscoverFetcher,
                proxyCustomFeedFetcher = proxyCustomFeedFetcher,
            ).apply { ensureLoaded() }
        }
    }
}

/**
 * WorkManager retry worker that refreshes the news cache automatically once connectivity returns.
 */
class WaveNewsSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val repo = WaveNewsRepository.get(applicationContext)
        return if (repo.refresh(NewsTopic.ALL, force = true)) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "wave_news_sync"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<WaveNewsSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
