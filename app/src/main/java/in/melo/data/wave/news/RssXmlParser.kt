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
import org.jsoup.parser.Parser
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale

data class DirectRssFeedSpec(
    val sourceId: String,
    val sourceName: String,
    val topic: String,
    val url: String,
)

/**
 * Direct RSS XML parser (Jsoup XML mode) used as fallback whenever the `wave-api` proxy
 * is not configured or temporarily unreachable. Strictly reads official public RSS endpoints.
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

    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
    )

    fun parse(xml: String, spec: DirectRssFeedSpec, limit: Int = 15, nowMs: Long = System.currentTimeMillis()): List<WaveArticle> {
        if (xml.isBlank()) return emptyList()
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        val out = ArrayList<WaveArticle>()
        for (item in doc.select("item")) {
            if (out.size >= limit) break
            val rawTitle = item.selectFirst("title")?.text().orEmpty()
            val title = Jsoup.parse(rawTitle).text().trim()
            val rawLink = item.selectFirst("link")?.text().orEmpty().trim()
            if (title.isBlank() || !rawLink.startsWith("http")) continue

            val canonicalLink = rawLink.substringBefore('#').let {
                if (it.startsWith("http://")) "https://${it.removePrefix("http://")}" else it
            }
            val rawDesc = item.selectFirst("description")?.text().orEmpty()
            val descDoc = Jsoup.parse(rawDesc)
            val cleanDesc = descDoc.text().replace(Regex("\\s+"), " ").trim().ifBlank { title }

            val enclosureUrl = item.selectFirst("enclosure")?.attr("url").orEmpty()
            val mediaUrl = item.selectFirst("media|content, media|thumbnail")?.attr("url").orEmpty()
            val imgUrl = descDoc.selectFirst("img")?.let { img ->
                img.attr("data-original").ifBlank { img.attr("src") }
            }.orEmpty()
            val imageUrl = listOf(enclosureUrl, mediaUrl, imgUrl)
                .map { it.trim() }
                .firstOrNull { it.startsWith("http") }
                ?.let { if (it.startsWith("http://")) "https://${it.removePrefix("http://")}" else it }

            val pubDateRaw = item.selectFirst("pubDate")?.text().orEmpty().trim()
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
        return out
    }

    private fun parseDateMs(raw: String): Long? {
        if (raw.isBlank()) return null
        for (pattern in dateFormats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(raw)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    internal fun sha1Short(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
