/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave

import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.repository.exportSavedLyricsFromDir
import `in`.melo.data.repository.restoreSavedLyricsToDir
import `in`.melo.data.wave.news.CustomNewsSource
import `in`.melo.data.wave.news.DirectRssFeedSpec
import `in`.melo.data.wave.news.FeedDiscoveryOutcome
import `in`.melo.data.wave.news.NewsSourcesConfig
import `in`.melo.data.wave.news.NewsTopic
import `in`.melo.data.wave.news.RssFeedDiscovery
import `in`.melo.data.wave.news.RssXmlParser
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.data.wave.news.WaveNewsStore
import `in`.melo.data.wave.whisper.MovieSubtitleMode
import `in`.melo.data.wave.whisper.WaveSubtitleStore
import `in`.melo.data.wave.whisper.WaveWhisperChunkCache
import `in`.melo.data.wave.whisper.WaveWhisperClient
import `in`.melo.data.wave.whisper.WhisperLrcFormatter
import `in`.melo.data.wave.whisper.WhisperSegment
import `in`.melo.data.wave.whisper.whisperErrorMessageRes
import `in`.melo.utils.LyricsUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WaveCustomNewsAndWhisperTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesAtomAndJsonFeedsAlongsideRss() {
        val atomXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>The Verge</title>
              <entry>
                <title>Next-gen Android audio</title>
                <link rel="alternate" href="https://theverge.com/2026/12/audio" />
                <updated>2026-12-10T10:30:00Z</updated>
                <summary>Cleaner low-latency audio pipeline.</summary>
              </entry>
            </feed>
        """.trimIndent()
        val atomDoc = RssXmlParser.parseDocument(
            atomXml,
            DirectRssFeedSpec("verge", "The Verge", "cong-nghe", "https://theverge.com/rss"),
        )
        assertEquals("atom", atomDoc.format)
        assertEquals("The Verge", atomDoc.feedTitle)
        assertEquals(1, atomDoc.articles.size)
        assertEquals("https://theverge.com/2026/12/audio", atomDoc.articles.first().link)

        val jsonFeed = """
            {
              "version": "https://jsonfeed.org/version/1.1",
              "title": "Wave Dev Blog",
              "items": [
                {
                  "id": "post-1",
                  "url": "https://wavedev.example/post-1",
                  "title": "Shipping Whisper Subtitles",
                  "summary": "45-second rolling audio chunks.",
                  "image": "https://wavedev.example/cover.png",
                  "date_published": "2026-12-10T08:00:00Z"
                }
              ]
            }
        """.trimIndent()
        val jsonDoc = RssXmlParser.parseDocument(
            jsonFeed,
            DirectRssFeedSpec("wavedev", "Wave Dev Blog", "cong-nghe", "https://wavedev.example/feed.json"),
        )
        assertEquals("json", jsonDoc.format)
        assertEquals(1, jsonDoc.articles.size)
        assertEquals("https://wavedev.example/cover.png", jsonDoc.articles.first().imageUrl)
    }

    @Test
    fun discoveryBlocksPrivateHostsAndFindsAlternateLink() = runBlocking {
        assertNull(RssFeedDiscovery.normalizePublicUrl("http://127.0.0.1/rss"))
        assertNull(RssFeedDiscovery.normalizePublicUrl("http://localhost/feed"))
        assertNull(RssFeedDiscovery.normalizePublicUrl("https://intranet.local/rss"))
        assertEquals("https://tinhte.vn", RssFeedDiscovery.normalizePublicUrl("tinhte.vn"))

        val html = """<html><head><title>Tinh Te</title><link rel="alternate" type="application/rss+xml" href="/rss" /></head></html>"""
        val rss = """<rss version="2.0"><channel><title>Tinh Tế</title><item><title>Review Wave</title><link>https://tinhte.vn/t/1</link><description>Mô tả hay</description></item></channel></rss>"""

        val outcome = RssFeedDiscovery.discover(
            rawInput = "tinhte.vn",
            proxyDiscoverFetcher = { null },
            directTextFetcher = { url ->
                when (url) {
                    "https://tinhte.vn" -> html
                    "https://tinhte.vn/rss" -> rss
                    else -> null
                }
            },
        )
        assertTrue(outcome is FeedDiscoveryOutcome.Found)
        val found = (outcome as FeedDiscoveryOutcome.Found).feed
        assertEquals("https://tinhte.vn/rss", found.feedUrl)
        assertEquals("Tinh Tế", found.title)
        assertEquals("rss", found.format)
        assertEquals(1, found.sampleCount)
    }

    @Test
    fun repositoryMergesCustomFeedsAndFiltersDisabledDefaults() = runBlocking {
        val store = WaveNewsStore(tempFolder.newFolder("news_store"))
        val customRss = """<rss version="2.0"><channel><title>Tinh Tế</title><item><title>Tin công nghệ Tinh Tế</title><link>https://tinhte.vn/thread/42</link><description>Chi tiết</description></item></channel></rss>"""
        val proxyJson = """
            {
              "articles": [
                {"id": "vne1", "title": "Tin VnExpress", "description": "Mô tả", "link": "https://vnexpress.net/1", "sourceId": "vnexpress", "sourceName": "VnExpress", "topic": "thoi-su", "publishedAtMs": 1700000001000},
                {"id": "dt1", "title": "Tin Dân Trí", "description": "Mô tả", "link": "https://dantri.com.vn/1", "sourceId": "dantri", "sourceName": "Dân Trí", "topic": "thoi-su", "publishedAtMs": 1700000002000}
              ]
            }
        """.trimIndent()

        val repo = WaveNewsRepository(
            store = store,
            proxyNewsFetcher = { proxyJson },
            directRssFetcher = { url -> if (url == "https://tinhte.vn/rss") customRss else null },
            aiSummaryFetcher = { null },
        )

        repo.upsertCustomSource(
            CustomNewsSource(
                id = "preset_tinhte",
                name = "Tinh Tế",
                feedUrl = "https://tinhte.vn/rss",
                topic = NewsTopic.TECH.apiKey,
                enabled = true,
            )
        )
        repo.setDefaultSourceEnabled("dantri", enabled = false)
        assertTrue(repo.refresh(NewsTopic.ALL, force = true))

        val feed = repo.feed.value
        assertTrue(feed.any { it.sourceId == "preset_tinhte" })
        assertTrue(feed.any { it.sourceId == "vnexpress" })
        assertFalse(feed.any { it.sourceId == "dantri" })

        // Verify export/restore config round-trip
        val exported = store.exportSourcesConfig()
        assertEquals(1, exported.customSources.size)
        assertTrue("dantri" in exported.disabledDefaultSources)

        val store2 = WaveNewsStore(tempFolder.newFolder("news_store_restored"))
        store2.replaceSourcesConfig(NewsSourcesConfig(exported.customSources, exported.disabledDefaultSources))
        assertEquals("Tinh Tế", store2.customSources.value.first().name)
        assertTrue("dantri" in store2.disabledDefaultSources.value)
    }

    @Test
    fun whisperLrcFormattingAndCueResolutionWorkAcrossAllModes() {
        val segments = listOf(
            WhisperSegment(startMs = 1_250L, endMs = 4_000L, text = "Hello world", translatedText = "Xin chào thế giới"),
            WhisperSegment(startMs = 65_500L, endMs = 69_000L, text = "Second verse", translatedText = "Đoạn hai"),
        )
        val lrc = WhisperLrcFormatter.formatLrc(segments)
        assertTrue(lrc.startsWith(WhisperLrcFormatter.AI_LRC_MARKER))
        assertTrue(lrc.contains("[00:01.25] Hello world"))
        assertTrue(lrc.contains("[01:05.50] Second verse"))

        val parsed = LyricsUtils.parseLyrics(lrc)
        assertTrue(parsed.isAiGenerated)
        assertEquals(2, parsed.synced?.size)
        assertEquals(1250, parsed.synced?.first()?.time)

        assertNull(WhisperLrcFormatter.findActiveCue(segments, 2_000L, MovieSubtitleMode.OFF))
        val orig = WhisperLrcFormatter.findActiveCue(segments, 2_000L, MovieSubtitleMode.ORIGINAL)
        assertEquals("Hello world", orig?.primaryLine)
        assertNull(orig?.secondaryLine)

        val vi = WhisperLrcFormatter.findActiveCue(segments, 2_000L, MovieSubtitleMode.VIETNAMESE)
        assertEquals("Xin chào thế giới", vi?.primaryLine)
        assertNull(vi?.secondaryLine)

        val bi = WhisperLrcFormatter.findActiveCue(segments, 2_000L, MovieSubtitleMode.BILINGUAL)
        assertEquals("Xin chào thế giới", bi?.primaryLine)
        assertEquals("Hello world", bi?.secondaryLine)
    }

    @Test
    fun subtitleStorePersistsAndPreservesTranslations() {
        val store = WaveSubtitleStore(tempFolder.newFolder("subs_store"))
        val translated = listOf(
            WhisperSegment(0L, 3_000L, "Run!", "Chạy đi!")
        )
        store.saveChunk("movie-sintel", 0, translated, language = "en")
        assertTrue(store.hasChunkSatisfying("movie-sintel", 0, requireVietnamese = true))

        // Saving original-only data for same chunk must not clobber existing Vietnamese translation.
        store.saveChunk("movie-sintel", 0, listOf(WhisperSegment(0L, 3_000L, "Run!")), language = "en")
        val reloaded = store.getChunk("movie-sintel", 0)
        assertNotNull(reloaded)
        assertEquals("Chạy đi!", reloaded?.first()?.translatedText)
    }

    @Test
    fun appSettingsSerializesWhisperPreferencesSafely() {
        val settings = AppSettings(
            aiWhisperAutoLyrics = true,
            aiMovieSubtitleMode = AppSettings.SUBTITLE_MODE_BILINGUAL,
        )
        val restored = AppSettings.fromJson(settings.toJson())
        assertTrue(restored.aiWhisperAutoLyrics)
        assertEquals(AppSettings.SUBTITLE_MODE_BILINGUAL, restored.aiMovieSubtitleMode)

        // Invalid subtitle mode falls back cleanly to "off"
        val badJson = settings.toJson().put("aiMovieSubtitleMode", "invalid_mode")
        assertEquals(AppSettings.SUBTITLE_MODE_OFF, AppSettings.fromJson(badJson).aiMovieSubtitleMode)
    }

    @Test
    fun chunkCacheResumesAcrossRetriesAndExpiresAfterTtl() {
        val cache = WaveWhisperChunkCache(tempFolder.newFolder("chunk_cache"))
        val now = 1_700_000_000_000L
        val segs = listOf(WhisperSegment(0L, 4_000L, "Line one"))
        cache.saveChunk("ytm:track:abc12345", 0, "en", segs, nowMs = now)

        val hit = cache.readChunk("ytm:track:abc12345", 0, nowMs = now + 60_000L)
        assertNotNull(hit)
        assertEquals("en", hit?.language)
        assertEquals(1, hit?.segments?.size)

        // Expired after 24h TTL
        val expired = cache.readChunk("ytm:track:abc12345", 0, nowMs = now + WaveWhisperChunkCache.TTL_MS + 1L)
        assertNull(expired)

        // clearTrack wipes cached chunks
        cache.saveChunk("ytm:track:abc12345", 1, "en", segs, nowMs = now)
        cache.clearTrack("ytm:track:abc12345")
        assertNull(cache.readChunk("ytm:track:abc12345", 1, nowMs = now))
    }

    @Test
    fun shareableOnlineTrackIdAllowsOnlyOnlineYouTubeAndSpotifyIds() {
        assertTrue(WaveWhisperClient.isShareableOnlineTrackId("ytm:track:dQw4w9WgXcQ"))
        assertTrue(WaveWhisperClient.isShareableOnlineTrackId("spotify:track:4cOdK2wGLETKBW3PvgPWqT"))
        assertFalse(WaveWhisperClient.isShareableOnlineTrackId("local:123456"))
        assertFalse(WaveWhisperClient.isShareableOnlineTrackId("content://media/external/audio/media/42"))
        assertFalse(WaveWhisperClient.isShareableOnlineTrackId("../etc/passwd"))
    }

    @Test
    fun savedLyricsBackupExportsWhisperFirstAndBlocksPathTraversalOnRestore() {
        val srcDir = tempFolder.newFolder("lyrics_src")
        val validHash = "a".repeat(64)
        val lrc = "[by:Wave Whisper AI]\n[00:01.00] Saved line"
        java.io.File(srcDir, "$validHash.lrc").writeText(lrc)
        java.io.File(srcDir, "not-a-hash.lrc").writeText("ignored")

        val exported = exportSavedLyricsFromDir(srcDir)
        assertEquals(1, exported.size)
        assertEquals(lrc, exported[validHash])

        val dstDir = tempFolder.newFolder("lyrics_dst")
        restoreSavedLyricsToDir(
            dstDir,
            mapOf(
                validHash to lrc,
                "../../evil" to "malicious",
                "short" to "malicious",
            ),
        )
        assertTrue(java.io.File(dstDir, "$validHash.lrc").isFile)
        assertEquals(lrc, java.io.File(dstDir, "$validHash.lrc").readText())
        assertEquals(1, dstDir.listFiles()?.size ?: 0)
    }

    @Test
    fun whisperErrorCodesMapToTheirMessages() {
        assertEquals(`in`.melo.R.string.wave_whisper_error_offline, whisperErrorMessageRes("offline"))
        assertEquals(`in`.melo.R.string.wave_whisper_error_rate_limit, whisperErrorMessageRes("rate_limit"))
        assertEquals(`in`.melo.R.string.wave_whisper_error_no_speech, whisperErrorMessageRes("no_speech"))
        assertEquals(`in`.melo.R.string.wave_whisper_error_generic, whisperErrorMessageRes("network_error"))
        assertEquals(`in`.melo.R.string.wave_whisper_error_generic, whisperErrorMessageRes("http_500"))
    }

    @Test
    fun whisperHallucinationsAreDroppedFromSongLyrics() {
        fun seg(at: Long, text: String) = WhisperSegment(at, at + 1_000L, text)

        // Instrumental track: only fillers, so no lyrics at all.
        val instrumental = listOf(seg(0, "The"), seg(2_000, "The"), seg(4_000, "Thank you."), seg(6_000, "Thank you."))
        assertTrue(WhisperLrcFormatter.dropHallucinations(instrumental).isEmpty())

        // Real lyrics keep their lines, a "Thank you" sung among them included; the video outro goes.
        val song = listOf(
            seg(0, "Như một người rưng rưng"),
            seg(2_000, "Thank you."),
            seg(4_000, "Hẹn gặp lại các bạn trong những video tiếp theo."),
            seg(6_000, "Cảm ơn các bạn đã theo dõi"),
        )
        val kept = WhisperLrcFormatter.dropHallucinations(song).map { it.text }
        assertEquals(listOf("Như một người rưng rưng", "Thank you."), kept)
    }
}
