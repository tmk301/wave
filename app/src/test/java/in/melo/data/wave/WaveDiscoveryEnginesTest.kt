/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave

import `in`.melo.data.HistoryEntry
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.wave.movies.MovieWatchProgress
import `in`.melo.data.wave.movies.WaveMovie
import `in`.melo.data.wave.news.ReadArticleRecord
import `in`.melo.data.wave.news.WaveArticle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class WaveDiscoveryEnginesTest {
    private val movies = listOf(
        WaveMovie(
            id = "m1",
            title = "Big Buck Bunny",
            genres = listOf("Hoạt hình", "Hài hước"),
            synopsis = "Chú thỏ khổng lồ hài hước trong khu rừng.",
            streamUrl = "https://example.test/bbb.mp4",
            featured = true,
        ),
        WaveMovie(
            id = "m2",
            title = "Tears of Steel",
            genres = listOf("Khoa học viễn tưởng"),
            synopsis = "Robot và tương lai tại Amsterdam.",
            streamUrl = "https://example.test/tos.mp4",
        ),
    )

    private val articles = listOf(
        WaveArticle("a1", "Trí tuệ nhân tạo hỗ trợ đọc báo", "Công nghệ AI tóm tắt tin tức.", "https://vnexpress.net/1", null, "vnexpress", "VnExpress", "cong-nghe", 200L),
        WaveArticle("a2", "Đội tuyển thắng lớn", "Bóng đá tối qua.", "https://tuoitre.vn/2", null, "tuoitre", "Tuổi Trẻ", "the-thao", 150L),
    )

    private val libraryTracks = listOf(
        Music(id = "t1", title = "Sóng Xa", subtitle = "Nhóm Hải Đăng", kind = MusicKind.Track),
        Music(id = "t2", title = "Chill Chiều Mưa", subtitle = "Lo-fi", kind = MusicKind.Track),
    )

    @Test fun normalizesVietnameseAccentsAndDStroke() {
        assertEquals("cong nghe ai tren dien thoai", WaveTextNormalization.normalize("Công nghệ AI trên điện thoại!"))
        assertEquals("nhom hai dang", WaveTextNormalization.normalize("Nhóm Hải Đăng"))
    }

    @Test fun unifiedSearchMatchesAccentInsensitivelyAcrossAllThreeModules() {
        val movieHit = WaveUnifiedSearchEngine.search("hoat hinh", movies, articles, libraryTracks, emptyList())
        assertEquals(1, movieHit.movies.size)
        assertEquals("m1", movieHit.movies[0].movie.id)
        assertEquals("Hoạt hình", movieHit.movies[0].matchedGenre)

        val musicHit = WaveUnifiedSearchEngine.search("song xa", movies, articles, libraryTracks, emptyList())
        assertEquals(1, musicHit.music.size)
        assertTrue(musicHit.music[0].fromLibrary)

        val newsHit = WaveUnifiedSearchEngine.search("cong nghe", movies, articles, libraryTracks, emptyList())
        assertEquals(1, newsHit.articles.size)
        assertEquals("a1", newsHit.articles[0].article.id)
    }

    @Test fun recommendationEngineInterleavesModulesAndHonorsLocalAffinity() {
        val progress = mapOf(
            "m2" to MovieWatchProgress("m2", positionMs = 100_000L, durationMs = 700_000L, updatedAtMs = 500L),
        )
        val readHistory = listOf(
            ReadArticleRecord("old", topic = "the-thao", sourceName = "Tuổi Trẻ", readAtMs = 1000L),
        )
        val listens = listOf(HistoryEntry(libraryTracks[0], playedAt = 900L))

        val picks = WaveRecommendationEngine.buildForYou(
            movies = movies,
            movieProgress = progress,
            articles = articles,
            readHistory = readHistory,
            listeningHistory = listens,
            libraryTracks = libraryTracks,
        )

        assertTrue(picks.any { it is WaveForYouItem.MusicPick })
        assertTrue(picks.any { it is WaveForYouItem.MoviePick })
        assertTrue(picks.any { it is WaveForYouItem.ArticlePick })

        val topMoviePick = picks.filterIsInstance<WaveForYouItem.MoviePick>().first()
        assertEquals("m2", topMoviePick.movie.id)
        assertEquals(WavePickReason.MOVIE_GENRE, topMoviePick.reason)

        val topNewsPick = picks.filterIsInstance<WaveForYouItem.ArticlePick>().first()
        assertEquals("a2", topNewsPick.article.id)
        assertEquals(WavePickReason.NEWS_TOPIC, topNewsPick.reason)
    }

    @Test fun searchHistoryStorePersistsDeduplicatesAndClears() {
        val dir = Files.createTempDirectory("wave-search-history").toFile()
        try {
            val store = WaveSearchHistoryStore(dir)
            store.record("phim hai")
            store.record("cong nghe")
            store.record("Phim Hai")
            assertEquals(listOf("Phim Hai", "cong nghe"), store.recentQueries.value)

            val reloaded = WaveSearchHistoryStore(dir)
            reloaded.ensureLoaded()
            assertEquals(listOf("Phim Hai", "cong nghe"), reloaded.recentQueries.value)

            reloaded.clear()
            assertTrue(reloaded.recentQueries.value.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
