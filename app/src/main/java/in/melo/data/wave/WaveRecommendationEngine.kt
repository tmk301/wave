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
import `in`.melo.data.wave.movies.MovieWatchProgress
import `in`.melo.data.wave.movies.WaveMovie
import `in`.melo.data.wave.news.ReadArticleRecord
import `in`.melo.data.wave.news.WaveArticle

enum class WavePickReason {
    MOVIE_GENRE,
    NEWS_TOPIC,
    MUSIC_RECENT,
    CURATED,
}

sealed interface WaveForYouItem {
    val stableKey: String
    val title: String
    val subtitle: String
    val imageUrl: String?
    val reason: WavePickReason
    val reasonArg: String

    data class MoviePick(
        val movie: WaveMovie,
        override val reason: WavePickReason,
        override val reasonArg: String = "",
    ) : WaveForYouItem {
        override val stableKey: String get() = "movie:${movie.id}"
        override val title: String get() = movie.title
        override val subtitle: String get() = movie.genres.take(2).joinToString(" · ")
        override val imageUrl: String? get() = movie.posterUrl.ifBlank { movie.backdropUrl }.ifBlank { null }
    }

    data class ArticlePick(
        val article: WaveArticle,
        override val reason: WavePickReason,
        override val reasonArg: String = "",
    ) : WaveForYouItem {
        override val stableKey: String get() = "article:${article.id}"
        override val title: String get() = article.title
        override val subtitle: String get() = article.sourceName
        override val imageUrl: String? get() = article.imageUrl
    }

    data class MusicPick(
        val track: Music,
        override val reason: WavePickReason,
        override val reasonArg: String = "",
    ) : WaveForYouItem {
        override val stableKey: String get() = "music:${track.id}"
        override val title: String get() = track.title
        override val subtitle: String get() = track.subtitle
        override val imageUrl: String? get() = track.imageUrl
    }
}

/**
 * Pure on-device recommendation engine (FR-18).
 * Scores Movies, News, and Music strictly from local listening/watching/reading history
 * without sending any personal profile to a server.
 */
object WaveRecommendationEngine {
    fun buildForYou(
        movies: List<WaveMovie>,
        movieProgress: Map<String, MovieWatchProgress>,
        articles: List<WaveArticle>,
        readHistory: List<ReadArticleRecord>,
        listeningHistory: List<HistoryEntry>,
        libraryTracks: List<Music>,
        maxItems: Int = 9,
    ): List<WaveForYouItem> {
        val moviePicks = rankMovies(movies, movieProgress).take(3)
        val newsPicks = rankArticles(articles, readHistory).take(3)
        val musicPicks = rankMusic(listeningHistory, libraryTracks).take(3)

        // Interleave across the 3 modules so the Home shelf always feels truly 3-in-1.
        val out = ArrayList<WaveForYouItem>(maxItems)
        val maxRounds = maxOf(moviePicks.size, newsPicks.size, musicPicks.size)
        for (i in 0 until maxRounds) {
            if (i < musicPicks.size) out += musicPicks[i]
            if (i < moviePicks.size) out += moviePicks[i]
            if (i < newsPicks.size) out += newsPicks[i]
            if (out.size >= maxItems) break
        }
        return out.take(maxItems)
    }

    private fun rankMovies(
        movies: List<WaveMovie>,
        progress: Map<String, MovieWatchProgress>,
    ): List<WaveForYouItem.MoviePick> {
        if (movies.isEmpty()) return emptyList()
        val byId = movies.associateBy { it.id }
        val genreWeights = HashMap<String, Int>()
        for (p in progress.values) {
            val watched = byId[p.movieId] ?: continue
            watched.genres.forEach { g -> genreWeights[g] = (genreWeights[g] ?: 0) + 1 }
        }

        val scored = movies.map { movie ->
            val topGenre = movie.genres.maxByOrNull { genreWeights[it] ?: 0 }
            val affinity = movie.genres.sumOf { genreWeights[it] ?: 0 }
            val featuredBonus = if (movie.featured) 2 else 0
            val alreadyCompletedPenalty = if (progress[movie.id]?.isCompleted == true) -3 else 0
            val score = affinity * 5 + featuredBonus + alreadyCompletedPenalty
            val reason = if (affinity > 0 && topGenre != null) WavePickReason.MOVIE_GENRE else WavePickReason.CURATED
            Triple(movie, score, reason to (topGenre.orEmpty()))
        }.sortedByDescending { it.second }

        return scored.map { (movie, _, reasonPair) ->
            WaveForYouItem.MoviePick(movie, reasonPair.first, reasonPair.second)
        }
    }

    private fun rankArticles(
        articles: List<WaveArticle>,
        readHistory: List<ReadArticleRecord>,
    ): List<WaveForYouItem.ArticlePick> {
        if (articles.isEmpty()) return emptyList()
        val readIds = readHistory.map { it.articleId }.toSet()
        val topicWeights = HashMap<String, Int>()
        readHistory.forEachIndexed { idx, rec ->
            val recencyWeight = (10 - idx).coerceAtLeast(1)
            topicWeights[rec.topic] = (topicWeights[rec.topic] ?: 0) + recencyWeight
        }

        return articles
            .filterNot { it.id in readIds }
            .ifEmpty { articles }
            .map { article ->
                val weight = topicWeights[article.topic] ?: 0
                val reason = if (weight > 0) WavePickReason.NEWS_TOPIC else WavePickReason.CURATED
                Triple(article, weight, reason)
            }
            .sortedWith(compareByDescending<Triple<WaveArticle, Int, WavePickReason>> { it.second }.thenByDescending { it.first.publishedAtMs })
            .map { (article, _, reason) ->
                WaveForYouItem.ArticlePick(article, reason, article.topic)
            }
    }

    private fun rankMusic(
        listeningHistory: List<HistoryEntry>,
        libraryTracks: List<Music>,
    ): List<WaveForYouItem.MusicPick> {
        val seen = HashSet<String>()
        val picks = ArrayList<WaveForYouItem.MusicPick>()
        for (entry in listeningHistory) {
            if (seen.add(entry.track.id)) {
                picks += WaveForYouItem.MusicPick(entry.track, WavePickReason.MUSIC_RECENT)
            }
            if (picks.size >= 3) return picks
        }
        for (track in libraryTracks) {
            if (seen.add(track.id)) {
                picks += WaveForYouItem.MusicPick(track, WavePickReason.CURATED)
            }
            if (picks.size >= 3) break
        }
        return picks
    }
}
