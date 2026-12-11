/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

import org.jsoup.Jsoup
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

sealed interface FeedDiscoveryOutcome {
    data class Found(val feed: DiscoveredFeedResult) : FeedDiscoveryOutcome
    data class NotFound(val reason: String) : FeedDiscoveryOutcome
}

/**
 * Discovers a valid RSS 2.0 / Atom 1.0 / JSON Feed 1.1 from a user-typed domain or feed URL.
 * Prefers `wave-api /api/news/discover` (cached at edge) and falls back to on-device Jsoup
 * `<link rel="alternate">` + common feed path probing.
 */
object RssFeedDiscovery {
    private val commonFeedPaths = listOf(
        "/rss",
        "/feed",
        "/feed.xml",
        "/rss.xml",
        "/atom.xml",
        "/index.xml",
    )

    fun normalizePublicUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank() || trimmed.length > 2048) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (!uri.userInfo.isNullOrBlank()) return null
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) return null
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return null
        if (!host.contains('.') || host.contains(':')) return null
        if (Regex("^\\d+(\\.\\d+)*$").matches(host)) return null
        val blocked = listOf(".local", ".localhost", ".internal", ".lan", ".home.arpa")
        if (host == "localhost" || blocked.any { host.endsWith(it) }) return null
        return uri.toString()
    }

    fun extractAlternateFeedLinks(html: String, baseUrl: String): List<String> {
        val doc = Jsoup.parse(html, baseUrl)
        val out = LinkedHashSet<String>()
        for (link in doc.select("link[rel*=alternate][href]")) {
            val type = link.attr("type").lowercase(Locale.ROOT)
            val isFeed = type.contains("rss") || type.contains("atom") || type.contains("feed+json") ||
                type == "application/xml" || type == "text/xml"
            if (!isFeed) continue
            val resolved = link.absUrl("href").trim()
            if (normalizePublicUrl(resolved) != null) {
                out += resolved
            }
        }
        return out.toList()
    }

    suspend fun discover(
        rawInput: String,
        proxyDiscoverFetcher: suspend (encodedUrl: String) -> String?,
        directTextFetcher: suspend (url: String) -> String?,
    ): FeedDiscoveryOutcome {
        val normalized = normalizePublicUrl(rawInput)
            ?: return FeedDiscoveryOutcome.NotFound("invalid_url")

        // 1. Prefer wave-api edge discovery
        val encoded = URLEncoder.encode(normalized, "UTF-8")
        val proxyJson = runCatching { proxyDiscoverFetcher(encoded) }.getOrNull()
        if (!proxyJson.isNullOrBlank()) {
            val decoded = runCatching {
                WaveNewsStore.JSON.decodeFromString<DiscoveredFeedResult>(proxyJson)
            }.getOrNull()
            if (decoded != null && decoded.feedUrl.startsWith("http")) {
                return FeedDiscoveryOutcome.Found(decoded)
            }
        }

        // 2. Fallback: direct fetch + local parse / HTML <link rel="alternate"> / common paths
        val hostTitle = runCatching { URI(normalized).host?.removePrefix("www.") }.getOrNull().orEmpty().ifBlank { "Custom Feed" }
        val origin = runCatching {
            val uri = URI(normalized)
            "${uri.scheme}://${uri.host}"
        }.getOrNull() ?: normalized

        val initialBody = runCatching { directTextFetcher(normalized) }.getOrNull()
        if (!initialBody.isNullOrBlank()) {
            val directSpec = DirectRssFeedSpec("custom", hostTitle, NewsTopic.GENERAL.apiKey, normalized)
            val directParsed = RssXmlParser.parseDocument(initialBody, directSpec, limit = 5)
            if (directParsed.articles.isNotEmpty() && directParsed.format != null) {
                return FeedDiscoveryOutcome.Found(
                    DiscoveredFeedResult(
                        feedUrl = normalized,
                        siteUrl = origin,
                        title = directParsed.feedTitle ?: hostTitle,
                        format = directParsed.format,
                        sampleCount = directParsed.articles.size,
                        sampleTitles = directParsed.articles.take(3).map { it.title },
                    )
                )
            }

            val htmlTitle = Jsoup.parse(initialBody).title().trim().take(120)
            val candidates = LinkedHashSet<String>()
            candidates.addAll(extractAlternateFeedLinks(initialBody, normalized))
            commonFeedPaths.forEach { candidates += "$origin$it" }
            candidates.remove(normalized)

            for (candidateUrl in candidates.take(7)) {
                val body = runCatching { directTextFetcher(candidateUrl) }.getOrNull() ?: continue
                val parsed = RssXmlParser.parseDocument(body, directSpec.copy(url = candidateUrl), limit = 5)
                if (parsed.articles.isNotEmpty() && parsed.format != null) {
                    return FeedDiscoveryOutcome.Found(
                        DiscoveredFeedResult(
                            feedUrl = candidateUrl,
                            siteUrl = origin,
                            title = parsed.feedTitle ?: htmlTitle.ifBlank { hostTitle },
                            format = parsed.format,
                            sampleCount = parsed.articles.size,
                            sampleTitles = parsed.articles.take(3).map { it.title },
                        )
                    )
                }
            }
        }

        return FeedDiscoveryOutcome.NotFound("no_feed_found")
    }
}
