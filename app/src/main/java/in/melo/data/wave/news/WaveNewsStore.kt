/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Atomic file-backed offline store for Wave News: cached RSS feed, explicitly saved offline
 * articles, cached AI summaries, local reading history, and user-managed news sources.
 */
class WaveNewsStore(private val rootDir: File) {
    private val feedFile = File(rootDir, "feed-cache.json")
    private val savedFile = File(rootDir, "saved-articles.json")
    private val summariesFile = File(rootDir, "summaries.json")
    private val historyFile = File(rootDir, "read-history.json")
    private val sourcesFile = File(rootDir, "sources.json")

    private val mutableFeed = MutableStateFlow<List<WaveArticle>>(emptyList())
    val feed: StateFlow<List<WaveArticle>> = mutableFeed.asStateFlow()

    private val mutableLastUpdatedMs = MutableStateFlow(0L)
    val lastUpdatedMs: StateFlow<Long> = mutableLastUpdatedMs.asStateFlow()

    private val mutableSaved = MutableStateFlow<List<WaveArticle>>(emptyList())
    val savedArticles: StateFlow<List<WaveArticle>> = mutableSaved.asStateFlow()

    private val mutableSummaries = MutableStateFlow<Map<String, ArticleAiSummary>>(emptyMap())
    val summaries: StateFlow<Map<String, ArticleAiSummary>> = mutableSummaries.asStateFlow()

    private val mutableReadHistory = MutableStateFlow<List<ReadArticleRecord>>(emptyList())
    val readHistory: StateFlow<List<ReadArticleRecord>> = mutableReadHistory.asStateFlow()

    private val mutableCustomSources = MutableStateFlow<List<CustomNewsSource>>(emptyList())
    val customSources: StateFlow<List<CustomNewsSource>> = mutableCustomSources.asStateFlow()

    private val mutableDisabledDefaults = MutableStateFlow<Set<String>>(emptySet())
    val disabledDefaultSources: StateFlow<Set<String>> = mutableDisabledDefaults.asStateFlow()

    private var loaded = false

    @Synchronized
    fun ensureLoaded() {
        if (loaded) return
        loaded = true
        readJson<NewsFeedCache>(feedFile)?.let { cache ->
            // Articles cached before entity decoding existed (Thanh Niên "&aacute;") are cleaned on load.
            mutableFeed.value = cache.articles.map(RssXmlParser::withDecodedText)
            mutableLastUpdatedMs.value = cache.lastUpdatedMs
        }
        mutableSaved.value = readJson<List<WaveArticle>>(savedFile).orEmpty().map(RssXmlParser::withDecodedText)
        mutableSummaries.value = readJson<List<ArticleAiSummary>>(summariesFile).orEmpty().associateBy { it.articleId }
        mutableReadHistory.value = readJson<List<ReadArticleRecord>>(historyFile).orEmpty()
        readJson<NewsSourcesConfig>(sourcesFile)?.let { cfg ->
            mutableCustomSources.value = cfg.customSources
            mutableDisabledDefaults.value = cfg.disabledDefaultSources
        }
    }

    @Synchronized
    fun saveFeed(articles: List<WaveArticle>, updatedAtMs: Long = System.currentTimeMillis(), replaceAll: Boolean = false) {
        ensureLoaded()
        if (articles.isEmpty() && !replaceAll) return
        val allowedSources = activeSourceIds()
        val merged = LinkedHashMap<String, WaveArticle>()
        articles.forEach { if (it.sourceId in allowedSources) merged[it.id] = it }
        if (!replaceAll) {
            mutableFeed.value.forEach { old ->
                if (old.id !in merged && old.sourceId in allowedSources) merged[old.id] = old
            }
        }
        val sorted = merged.values.sortedByDescending { it.publishedAtMs }.take(MAX_CACHED_FEED)
        mutableFeed.value = sorted
        mutableLastUpdatedMs.value = updatedAtMs
        writeJson(feedFile, NewsFeedCache(sorted, updatedAtMs))
    }

    @Synchronized
    fun upsertCustomSource(source: CustomNewsSource) {
        ensureLoaded()
        val current = mutableCustomSources.value.toMutableList()
        val existingIdx = current.indexOfFirst {
            it.id == source.id || it.feedUrl.equals(source.feedUrl, ignoreCase = true)
        }
        if (existingIdx >= 0) {
            current[existingIdx] = source
        } else {
            current.add(0, source)
        }
        mutableCustomSources.value = current
        persistSourcesAndPruneFeed()
    }

    @Synchronized
    fun deleteCustomSource(sourceId: String) {
        ensureLoaded()
        mutableCustomSources.value = mutableCustomSources.value.filterNot { it.id == sourceId }
        persistSourcesAndPruneFeed()
    }

    @Synchronized
    fun toggleCustomSource(sourceId: String, enabled: Boolean) {
        ensureLoaded()
        mutableCustomSources.value = mutableCustomSources.value.map {
            if (it.id == sourceId) it.copy(enabled = enabled) else it
        }
        persistSourcesAndPruneFeed()
    }

    @Synchronized
    fun setDefaultSourceEnabled(defaultSourceId: String, enabled: Boolean) {
        ensureLoaded()
        val next = mutableDisabledDefaults.value.toMutableSet()
        if (enabled) next.remove(defaultSourceId) else next.add(defaultSourceId)
        mutableDisabledDefaults.value = next
        persistSourcesAndPruneFeed()
    }

    @Synchronized
    fun exportSourcesConfig(): NewsSourcesConfig {
        ensureLoaded()
        return NewsSourcesConfig(
            customSources = mutableCustomSources.value,
            disabledDefaultSources = mutableDisabledDefaults.value,
        )
    }

    @Synchronized
    fun replaceSourcesConfig(config: NewsSourcesConfig) {
        ensureLoaded()
        mutableCustomSources.value = config.customSources
        mutableDisabledDefaults.value = config.disabledDefaultSources
        persistSourcesAndPruneFeed()
    }

    private fun activeSourceIds(): Set<String> {
        val enabledDefaults = NewsSourceDirectory.defaultOutlets
            .map { it.id }
            .filterNot { it in mutableDisabledDefaults.value }
        val enabledCustom = mutableCustomSources.value
            .filter { it.enabled }
            .map { it.id }
        return (enabledDefaults + enabledCustom).toSet()
    }

    private fun persistSourcesAndPruneFeed() {
        writeJson(
            sourcesFile,
            NewsSourcesConfig(
                customSources = mutableCustomSources.value,
                disabledDefaultSources = mutableDisabledDefaults.value,
            )
        )
        val allowed = activeSourceIds()
        val pruned = mutableFeed.value.filter { it.sourceId in allowed }
        if (pruned.size != mutableFeed.value.size) {
            mutableFeed.value = pruned
            writeJson(feedFile, NewsFeedCache(pruned, mutableLastUpdatedMs.value))
        }
    }

    fun findArticle(articleId: String): WaveArticle? {
        ensureLoaded()
        return mutableSaved.value.firstOrNull { it.id == articleId }
            ?: mutableFeed.value.firstOrNull { it.id == articleId }
    }

    fun isSaved(articleId: String): Boolean {
        ensureLoaded()
        return mutableSaved.value.any { it.id == articleId }
    }

    @Synchronized
    fun toggleSave(article: WaveArticle): Boolean {
        ensureLoaded()
        val current = mutableSaved.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == article.id }
        val nowSaved = if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            false
        } else {
            current.add(0, article)
            true
        }
        mutableSaved.value = current
        writeJson(savedFile, current)
        return nowSaved
    }

    @Synchronized
    fun clearSavedArticles() {
        ensureLoaded()
        mutableSaved.value = emptyList()
        savedFile.delete()
    }

    fun getSummary(articleId: String): ArticleAiSummary? {
        ensureLoaded()
        return mutableSummaries.value[articleId]
    }

    @Synchronized
    fun saveSummary(summary: ArticleAiSummary) {
        ensureLoaded()
        val next = mutableSummaries.value.toMutableMap()
        next[summary.articleId] = summary
        val trimmed = next.values.sortedByDescending { it.updatedAtMs }.take(MAX_CACHED_SUMMARIES)
        mutableSummaries.value = trimmed.associateBy { it.articleId }
        writeJson(summariesFile, trimmed)
    }

    @Synchronized
    fun recordRead(article: WaveArticle, nowMs: Long = System.currentTimeMillis()) {
        ensureLoaded()
        val next = mutableReadHistory.value.filterNot { it.articleId == article.id }.toMutableList()
        next.add(0, ReadArticleRecord(article.id, article.topic, article.sourceName, nowMs))
        val trimmed = next.take(MAX_HISTORY)
        mutableReadHistory.value = trimmed
        writeJson(historyFile, trimmed)
    }

    @Synchronized
    fun clearReadHistory() {
        ensureLoaded()
        mutableReadHistory.value = emptyList()
        historyFile.delete()
    }

    fun savedStorageBytes(): Long =
        (if (savedFile.isFile) savedFile.length() else 0L) +
            (if (summariesFile.isFile) summariesFile.length() else 0L)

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
        private const val MAX_CACHED_FEED = 220
        private const val MAX_CACHED_SUMMARIES = 120
        private const val MAX_HISTORY = 200

        internal val JSON = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }
    }
}
