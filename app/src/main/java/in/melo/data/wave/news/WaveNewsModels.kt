/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

import kotlinx.serialization.Serializable

enum class NewsTopic(val apiKey: String) {
    ALL("all"),
    GENERAL("thoi-su"),
    TECH("cong-nghe"),
    ENTERTAINMENT("giai-tri"),
    SPORTS("the-thao"),
    BUSINESS("kinh-doanh"),
    SCIENCE("khoa-hoc"),
    SAVED("saved");

    companion object {
        fun fromKey(key: String): NewsTopic = entries.firstOrNull { it.apiKey == key } ?: GENERAL
    }
}

@Serializable
data class WaveArticle(
    val id: String,
    val title: String,
    val description: String = "",
    val link: String,
    val imageUrl: String? = null,
    val sourceId: String,
    val sourceName: String,
    val topic: String,
    val publishedAtMs: Long = 0L,
)

@Serializable
data class NewsApiPayload(
    val articles: List<WaveArticle> = emptyList(),
    val updatedAt: String = "",
    val failedFeeds: Int = 0,
)

@Serializable
data class ArticleAiSummary(
    val articleId: String,
    val bullets: List<String>,
    val aiGenerated: Boolean,
    val isLocalFallback: Boolean = false,
    val model: String = "",
    val updatedAtMs: Long = 0L,
)

@Serializable
internal data class SummarizeApiRequest(
    val articleId: String,
    val title: String,
    val description: String,
    val lang: String = "vi",
)

@Serializable
internal data class SummarizeApiResponse(
    val articleId: String = "",
    val bullets: List<String> = emptyList(),
    val aiGenerated: Boolean = true,
    val model: String = "",
    val cached: Boolean = false,
    val updatedAt: String = "",
)

@Serializable
data class ReadArticleRecord(
    val articleId: String,
    val topic: String,
    val sourceName: String,
    val readAtMs: Long,
)

@Serializable
internal data class NewsFeedCache(
    val articles: List<WaveArticle> = emptyList(),
    val lastUpdatedMs: Long = 0L,
)

sealed interface SummaryState {
    data object Disabled : SummaryState
    data object Loading : SummaryState
    data class Ready(val summary: ArticleAiSummary) : SummaryState
}
