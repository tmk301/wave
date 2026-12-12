/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class DirectRssFeedSpec(
    val sourceId: String,
    val sourceName: String,
    val topic: String,
    val url: String,
)

data class ParsedFeedDocument(
    val format: String?,
    val feedTitle: String?,
    val articles: List<WaveArticle>,
)

/**
 * Multi-format feed parser (RSS 2.0, Atom 1.0, JSON Feed 1.1) used for both official RSS fallbacks
 * and user-added custom feeds. Strictly parses valid feed payloads without HTML article scraping.
 */
object RssXmlParser {
    val officialFeeds: List<DirectRssFeedSpec> = listOf(
        DirectRssFeedSpec("vnexpress", "VnExpress", "thoi-su", "https://vnexpress.net/rss/thoi-su.rss"),
        DirectRssFeedSpec("vnexpress", "VnExpress", "cong-nghe", "https://vnexpress.net/rss/so-hoa.rss"),
        DirectRssFeedSpec("vnexpress", "VnExpress", "giai-tri", "https://vnexpress.net/rss/giai-tri.rss"),
        DirectRssFeedSpec("vnexpress", "VnExpress", "the-thao", "https://vnexpress.net/rss/the-thao.rss"),
        DirectRssFeedSpec("vnexpress", "VnExpress", "kinh-doanh", "https://vnexpress.net/rss/kinh-doanh.rss"),
        DirectRssFeedSpec("vnexpress", "VnExpress", "khoa-hoc", "https://vnexpress.net/rss/khoa-hoc.rss"),
        DirectRssFeedSpec("tuoitre", "Tuổi Trẻ", "thoi-su", "https://tuoitre.vn/rss/thoi-su.rss"),
        DirectRssFeedSpec("tuoitre", "Tuổi Trẻ", "cong-nghe", "https://tuoitre.vn/rss/nhip-song-so.rss"),
        DirectRssFeedSpec("tuoitre", "Tuổi Trẻ", "giai-tri", "https://tuoitre.vn/rss/giai-tri.rss"),
        DirectRssFeedSpec("tuoitre", "Tuổi Trẻ", "the-thao", "https://tuoitre.vn/rss/the-thao.rss"),
        DirectRssFeedSpec("tuoitre", "Tuổi Trẻ", "kinh-doanh", "https://tuoitre.vn/rss/kinh-doanh.rss"),
        DirectRssFeedSpec("tuoitre", "Tuổi Trẻ", "khoa-hoc", "https://tuoitre.vn/rss/khoa-hoc.rss"),
        DirectRssFeedSpec("thanhnien", "Thanh Niên", "thoi-su", "https://thanhnien.vn/rss/thoi-su.rss"),
        DirectRssFeedSpec("thanhnien", "Thanh Niên", "cong-nghe", "https://thanhnien.vn/rss/cong-nghe.rss"),
        DirectRssFeedSpec("thanhnien", "Thanh Niên", "giai-tri", "https://thanhnien.vn/rss/giai-tri.rss"),
        DirectRssFeedSpec("thanhnien", "Thanh Niên", "the-thao", "https://thanhnien.vn/rss/the-thao.rss"),
        DirectRssFeedSpec("thanhnien", "Thanh Niên", "kinh-doanh", "https://thanhnien.vn/rss/kinh-te.rss"),
        DirectRssFeedSpec("dantri", "Dân Trí", "thoi-su", "https://dantri.com.vn/rss/su-kien.rss"),
        DirectRssFeedSpec("dantri", "Dân Trí", "cong-nghe", "https://dantri.com.vn/rss/cong-nghe.rss"),
        DirectRssFeedSpec("dantri", "Dân Trí", "giai-tri", "https://dantri.com.vn/rss/giai-tri.rss"),
        DirectRssFeedSpec("dantri", "Dân Trí", "the-thao", "https://dantri.com.vn/rss/the-thao.rss"),
        DirectRssFeedSpec("dantri", "Dân Trí", "kinh-doanh", "https://dantri.com.vn/rss/kinh-doanh.rss"),
        DirectRssFeedSpec("dantri", "Dân Trí", "khoa-hoc", "https://dantri.com.vn/rss/khoa-hoc.rss"),
    )

    // RFC 822 dates use "yy": it reads two-digit years (Thanh Niên writes "11 Dec 26") in the current
    // century and four-digit years literally.
    private val dateFormats = listOf(
        "EEE, dd MMM yy HH:mm:ss Z",
        "EEE, d MMM yy HH:mm:ss Z",
        "EEE, dd MMM yy HH:mm:ss zzz",
        "EEE, d MMM yy HH:mm:ss zzz",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    )

    private val explicitZoneSuffix = Regex("(?:[Zz]|[+-]\\d{2}:?\\d{2}|\\b(?:GMT|UTC)\\b)\\s*$")
    private val isoSpaceSeparator = Regex("^(\\d{4}-\\d{2}-\\d{2}) ")

    /**
     * Dates written without a zone, such as Tuổi Trẻ's "12/11/2026 6:57:00 PM". The outlets are Vietnamese,
     * so these are Vietnam local time. Tried last: SimpleDateFormat ignores trailing text, so a zone-less
     * ISO pattern would otherwise swallow dates that do carry an offset.
     */
    private val localDateFormats = listOf(
        "MM/dd/yyyy h:mm:ss a",
        "MM/dd/yyyy HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
    )
    private val vietnamTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    fun parse(raw: String, spec: DirectRssFeedSpec, limit: Int = 15, nowMs: Long = System.currentTimeMillis()): List<WaveArticle> =
        parseDocument(raw, spec, limit, nowMs).articles

    fun parseDocument(
        raw: String,
        spec: DirectRssFeedSpec,
        limit: Int = 15,
        nowMs: Long = System.currentTimeMillis(),
    ): ParsedFeedDocument {
        val trimmed = raw.trimStart()
        if (trimmed.isBlank()) return ParsedFeedDocument(null, null, emptyList())
        if (trimmed.startsWith("{")) {
            return parseJsonFeed(trimmed, spec, limit, nowMs)
        }

        val doc = Jsoup.parse(trimmed, "", Parser.xmlParser())
        val rssItems = doc.select("item")
        if (rssItems.isNotEmpty()) {
            val feedTitle = doc.selectFirst("channel > title")?.text()?.let { Jsoup.parse(it).text().trim() }
                ?.takeIf { it.isNotBlank() }?.take(120)
            val out = ArrayList<WaveArticle>()
            for (item in rssItems) {
                if (out.size >= limit) break
                val rawTitle = item.selectFirst("title")?.text().orEmpty()
                val title = decodeEntities(Jsoup.parse(rawTitle).text()).trim()
                val rawLink = item.selectFirst("link")?.text().orEmpty().trim()
                val canonicalLink = canonicalLink(rawLink) ?: continue
                if (title.isBlank()) continue

                val rawDesc = item.selectFirst("description")?.text().orEmpty()
                    .ifBlank { item.selectFirst("content|encoded")?.text().orEmpty() }
                val descDoc = Jsoup.parse(rawDesc)
                val cleanDesc = decodeEntities(descDoc.text()).replace(Regex("\\s+"), " ").trim().ifBlank { title }

                val enclosureUrl = item.selectFirst("enclosure")?.attr("url").orEmpty()
                val mediaUrl = item.selectFirst("media|content, media|thumbnail")?.attr("url").orEmpty()
                val imgUrl = descDoc.selectFirst("img")?.let { img ->
                    img.attr("data-original").ifBlank { img.attr("src") }
                }.orEmpty()
                val imageUrl = firstHttpImage(enclosureUrl, mediaUrl, imgUrl)

                val pubDateRaw = item.selectFirst("pubDate")?.text().orEmpty().trim()
                    .ifBlank { item.selectFirst("dc|date")?.text().orEmpty().trim() }
                val publishedAtMs = parseDateMs(pubDateRaw) ?: nowMs

                out += WaveArticle(
                    id = sha1Short(canonicalLink),
                    title = title,
                    description = cleanDesc,
                    link = canonicalLink,
                    imageUrl = imageUrl,
                    sourceId = spec.sourceId,
                    sourceName = spec.sourceName,
                    topic = spec.topic,
                    publishedAtMs = publishedAtMs,
                )
            }
            return ParsedFeedDocument(if (out.isNotEmpty()) "rss" else null, feedTitle, out)
        }

        val atomEntries = doc.select("entry")
        if (atomEntries.isNotEmpty()) {
            val feedTitle = doc.selectFirst("feed > title")?.text()?.let { Jsoup.parse(it).text().trim() }
                ?.takeIf { it.isNotBlank() }?.take(120)
            val out = ArrayList<WaveArticle>()
            for (entry in atomEntries) {
                if (out.size >= limit) break
                val rawTitle = entry.selectFirst("title")?.text().orEmpty()
                val title = decodeEntities(Jsoup.parse(rawTitle).text()).trim()
                val altLink = entry.select("link").firstOrNull { linkEl ->
                    val rel = linkEl.attr("rel").lowercase(Locale.ROOT)
                    (rel.isBlank() || rel == "alternate") && linkEl.attr("href").isNotBlank()
                }?.attr("href").orEmpty().ifBlank {
                    entry.selectFirst("link[href]")?.attr("href").orEmpty()
                }.ifBlank {
                    entry.selectFirst("link")?.text().orEmpty()
                }
                val canonicalLink = canonicalLink(altLink) ?: continue
                if (title.isBlank()) continue

                val rawDesc = entry.selectFirst("summary")?.text().orEmpty()
                    .ifBlank { entry.selectFirst("content")?.text().orEmpty() }
                val descDoc = Jsoup.parse(rawDesc)
                val cleanDesc = decodeEntities(descDoc.text()).replace(Regex("\\s+"), " ").trim().ifBlank { title }

                val mediaUrl = entry.selectFirst("media|content, media|thumbnail")?.attr("url").orEmpty()
                val imgUrl = descDoc.selectFirst("img")?.let { img ->
                    img.attr("data-original").ifBlank { img.attr("src") }
                }.orEmpty()
                val imageUrl = firstHttpImage(mediaUrl, imgUrl)

                val dateRaw = entry.selectFirst("published")?.text().orEmpty().trim()
                    .ifBlank { entry.selectFirst("updated")?.text().orEmpty().trim() }
                val publishedAtMs = parseDateMs(dateRaw) ?: nowMs

                out += WaveArticle(
                    id = sha1Short(canonicalLink),
                    title = title,
                    description = cleanDesc,
                    link = canonicalLink,
                    imageUrl = imageUrl,
                    sourceId = spec.sourceId,
                    sourceName = spec.sourceName,
                    topic = spec.topic,
                    publishedAtMs = publishedAtMs,
                )
            }
            return ParsedFeedDocument(if (out.isNotEmpty()) "atom" else null, feedTitle, out)
        }

        return ParsedFeedDocument(null, null, emptyList())
    }

    private fun parseJsonFeed(
        raw: String,
        spec: DirectRssFeedSpec,
        limit: Int,
        nowMs: Long,
    ): ParsedFeedDocument {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return ParsedFeedDocument(null, null, emptyList())
        val itemsArr = obj.optJSONArray("items") ?: return ParsedFeedDocument(null, null, emptyList())
        val feedTitle = obj.optString("title", "").trim().takeIf { it.isNotBlank() }?.take(120)
        val out = ArrayList<WaveArticle>()
        for (i in 0 until itemsArr.length()) {
            if (out.size >= limit) break
            val row = itemsArr.optJSONObject(i) ?: continue
            val title = decodeEntities(Jsoup.parse(row.optString("title", "")).text()).trim()
            val link = canonicalLink(
                row.optString("url", "").ifBlank { row.optString("external_url", "") }
            ) ?: continue
            if (title.isBlank()) continue

            val rawDesc = row.optString("summary", "")
                .ifBlank { row.optString("content_text", "") }
                .ifBlank { row.optString("content_html", "") }
            val descDoc = Jsoup.parse(rawDesc)
            val cleanDesc = decodeEntities(descDoc.text()).replace(Regex("\\s+"), " ").trim().ifBlank { title }
            val imageUrl = firstHttpImage(
                row.optString("image", ""),
                row.optString("banner_image", ""),
                descDoc.selectFirst("img")?.attr("src").orEmpty(),
            )
            val dateRaw = row.optString("date_published", "").ifBlank { row.optString("date_modified", "") }
            val publishedAtMs = parseDateMs(dateRaw) ?: nowMs

            out += WaveArticle(
                id = sha1Short(link),
                title = title,
                description = cleanDesc,
                link = link,
                imageUrl = imageUrl,
                sourceId = spec.sourceId,
                sourceName = spec.sourceName,
                topic = spec.topic,
                publishedAtMs = publishedAtMs,
            )
        }
        return ParsedFeedDocument(if (out.isNotEmpty()) "json" else null, feedTitle, out)
    }

    private fun canonicalLink(raw: String): String? {
        val cleaned = raw.trim().substringBefore('#')
        if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) return null
        return if (cleaned.startsWith("http://")) "https://${cleaned.removePrefix("http://")}" else cleaned
    }

    private fun firstHttpImage(vararg candidates: String): String? =
        candidates.asSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
            ?.let { if (it.startsWith("http://")) "https://${it.removePrefix("http://")}" else it }

    internal fun parseDateMs(raw: String): Long? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val isoOffset = runCatching {
            java.time.OffsetDateTime.parse(text.replaceFirst(isoSpaceSeparator, "$1T"))
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
        if (isoOffset != null) return isoOffset
        for (pattern in dateFormats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                }.parse(text)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        if (!explicitZoneSuffix.containsMatchIn(text)) {
            for (pattern in localDateFormats) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { timeZone = vietnamTimeZone }.parse(text)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        return null
    }

    /**
     * Decodes HTML entities left in already-extracted text. Some feeds (Thanh Niên) put entities such as
     * "&aacute;" inside CDATA, and `wave-api` passed named entities through, sometimes encoded twice
     * ("&amp;aacute;"). Decodes until stable, at most two passes, so literal text is not over-decoded.
     */
    internal fun decodeEntities(raw: String): String {
        var current = raw
        repeat(2) {
            if ('&' !in current) return current
            val next = Parser.unescapeEntities(current, false)
            if (next == current) return current
            current = next
        }
        return current
    }

    /** Cleans title and description of an article that came from `wave-api` rather than this parser. */
    fun withDecodedText(article: WaveArticle): WaveArticle {
        val title = decodeEntities(article.title).trim()
        val description = decodeEntities(article.description).trim()
        return if (title == article.title && description == article.description) {
            article
        } else {
            article.copy(title = title, description = description)
        }
    }

    internal fun sha1Short(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
