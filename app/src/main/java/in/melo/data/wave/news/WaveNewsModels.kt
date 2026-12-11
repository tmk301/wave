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
        val assignableTopics: List<NewsTopic> = listOf(GENERAL, TECH, ENTERTAINMENT, SPORTS, BUSINESS, SCIENCE)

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
data class CustomNewsSource(
    val id: String,
    val name: String,
    val feedUrl: String,
    val siteUrl: String = "",
    val topic: String = NewsTopic.GENERAL.apiKey,
    val enabled: Boolean = true,
    val addedAtMs: Long = 0L,
)

@Serializable
data class NewsSourcesConfig(
    val customSources: List<CustomNewsSource> = emptyList(),
    val disabledDefaultSources: Set<String> = emptySet(),
)

@Serializable
data class DiscoveredFeedResult(
    val feedUrl: String,
    val siteUrl: String = "",
    val title: String = "",
    val format: String = "rss",
    val sampleCount: Int = 0,
    val sampleTitles: List<String> = emptyList(),
)

data class DefaultNewsOutlet(
    val id: String,
    val name: String,
    val domain: String,
)

data class NewsSourcePreset(
    val id: String,
    val name: String,
    val feedUrl: String,
    val siteUrl: String,
    val topic: NewsTopic,
    val regionTag: String,
)

object NewsSourceDirectory {
    val defaultOutlets: List<DefaultNewsOutlet> = listOf(
        DefaultNewsOutlet("vnexpress", "VnExpress", "vnexpress.net"),
        DefaultNewsOutlet("tuoitre", "Tuổi Trẻ", "tuoitre.vn"),
        DefaultNewsOutlet("thanhnien", "Thanh Niên", "thanhnien.vn"),
        DefaultNewsOutlet("dantri", "Dân Trí", "dantri.com.vn"),
    )

    val presets: List<NewsSourcePreset> = listOf(
        NewsSourcePreset("preset_tinhte", "Tinh Tế", "https://tinhte.vn/rss", "https://tinhte.vn", NewsTopic.TECH, "VN"),
        NewsSourcePreset("preset_genk", "GenK", "https://genk.vn/rss/home.rss", "https://genk.vn", NewsTopic.TECH, "VN"),
        NewsSourcePreset("preset_cafef", "CafeF", "https://cafef.vn/trang-chu.rss", "https://cafef.vn", NewsTopic.BUSINESS, "VN"),
        NewsSourcePreset("preset_spiderum", "Spiderum", "https://spiderum.com/rss", "https://spiderum.com", NewsTopic.GENERAL, "VN"),
        NewsSourcePreset("preset_bbc_vi", "BBC Tiếng Việt", "https://feeds.bbci.co.uk/vietnamese/rss.xml", "https://www.bbc.com/vietnamese", NewsTopic.GENERAL, "VN"),
        NewsSourcePreset("preset_theverge", "The Verge", "https://www.theverge.com/rss/index.xml", "https://www.theverge.com", NewsTopic.TECH, "INTL"),
        NewsSourcePreset("preset_arstechnica", "Ars Technica", "https://feeds.arstechnica.com/arstechnica/index", "https://arstechnica.com", NewsTopic.SCIENCE, "INTL"),
        NewsSourcePreset("preset_hackernews", "Hacker News", "https://hnrss.org/frontpage", "https://news.ycombinator.com", NewsTopic.TECH, "INTL"),
    )
}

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
