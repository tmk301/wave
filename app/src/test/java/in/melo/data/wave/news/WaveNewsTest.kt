/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class WaveNewsTest {
    @Test fun rssXmlParserExtractsVietnameseFeedAndThumbnail() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <item>
                <title><![CDATA[Công nghệ AI mới trên điện thoại]]></title>
                <description><![CDATA[<a href="https://vnexpress.net/a1.html"><img src="https://i1-sohoa.vnecdn.net/a1.jpg" /></a>Ứng dụng mới hỗ trợ tóm tắt tin nhanh chóng. Người dùng có thể đọc offline mọi lúc.]]></description>
                <pubDate>Thu, 10 Dec 2026 09:00:00 +0700</pubDate>
                <link>https://vnexpress.net/a1.html</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val spec = DirectRssFeedSpec("vnexpress", "VnExpress", "cong-nghe", "https://vnexpress.net/rss/so-hoa.rss")
        val items = RssXmlParser.parse(xml, spec)
        assertEquals(1, items.size)
        assertEquals("Công nghệ AI mới trên điện thoại", items[0].title)
        assertEquals("https://i1-sohoa.vnecdn.net/a1.jpg", items[0].imageUrl)
        assertFalse(items[0].description.contains("<img"))
        assertTrue(items[0].description.contains("tóm tắt tin nhanh chóng"))
    }

    @Test fun newsStoreKeepsSavedArticlesAcrossRefreshesAndClearsReadHistory() {
        val dir = Files.createTempDirectory("wave-news-store").toFile()
        try {
            val store = WaveNewsStore(dir)
            val a1 = WaveArticle("a1", "Tin một", "Mô tả một.", "https://vnexpress.net/1", null, "vnexpress", "VnExpress", "thoi-su", 100L)
            val a2 = WaveArticle("a2", "Tin hai", "Mô tả hai.", "https://tuoitre.vn/2", null, "tuoitre", "Tuổi Trẻ", "cong-nghe", 200L)

            store.saveFeed(listOf(a1), updatedAtMs = 500L)
            assertTrue(store.toggleSave(a1))
            store.saveFeed(listOf(a2), updatedAtMs = 900L)
            store.recordRead(a1, nowMs = 1000L)

            val reloaded = WaveNewsStore(dir)
            reloaded.ensureLoaded()
            assertTrue(reloaded.isSaved("a1"))
            assertNotNull(reloaded.findArticle("a1"))
            assertEquals(1, reloaded.readHistory.value.size)

            reloaded.clearReadHistory()
            assertTrue(reloaded.readHistory.value.isEmpty())
            assertTrue(reloaded.isSaved("a1"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun aiSummaryRespectsToggleCachesRemoteAndFallsBackOffline() = runTest {
        val dir = Files.createTempDirectory("wave-news-ai").toFile()
        try {
            val store = WaveNewsStore(dir)
            var aiCalls = 0
            var online = true
            val repo = WaveNewsRepository(
                store = store,
                proxyNewsFetcher = { null },
                directRssFetcher = { null },
                aiSummaryFetcher = { req ->
                    aiCalls++
                    SummarizeApiResponse(
                        articleId = req.articleId,
                        bullets = listOf("Ý chính một từ Gemini.", "Ý chính hai từ Gemini."),
                        aiGenerated = true,
                        model = "gemini-flash-lite-latest",
                    )
                },
                isOnline = { online },
            )
            val article = WaveArticle(
                id = "art-1",
                title = "Phát triển ứng dụng giải trí",
                description = "Wave tích hợp Nhạc, Phim và Tin tức trong một giao diện thống nhất. Ứng dụng hỗ trợ đọc offline và tóm tắt nhanh.",
                link = "https://vnexpress.net/wave",
                sourceId = "vnexpress",
                sourceName = "VnExpress",
                topic = "cong-nghe",
            )

            // 1. Disabled AI toggle must make zero network calls
            val disabled = repo.getOrCreateSummary(article, aiEnabled = false)
            assertEquals(SummaryState.Disabled, disabled)
            assertEquals(0, aiCalls)

            // 2. Enabled + online hits proxy once, then caches
            val live = repo.getOrCreateSummary(article, aiEnabled = true) as SummaryState.Ready
            assertTrue(live.summary.aiGenerated)
            assertEquals(2, live.summary.bullets.size)
            assertEquals(1, aiCalls)

            // 3. Offline reads cached AI summary without hitting proxy again
            online = false
            val cached = repo.getOrCreateSummary(article, aiEnabled = true) as SummaryState.Ready
            assertTrue(cached.summary.aiGenerated)
            assertEquals(1, aiCalls)

            // 4. Uncached article while offline uses deterministic local extractive fallback
            val offlineArticle = article.copy(id = "art-2")
            val fallback = repo.getOrCreateSummary(offlineArticle, aiEnabled = true) as SummaryState.Ready
            assertFalse(fallback.summary.aiGenerated)
            assertTrue(fallback.summary.isLocalFallback)
            assertTrue(fallback.summary.bullets.size >= 2)
        } finally {
            dir.deleteRecursively()
        }
    }
}
