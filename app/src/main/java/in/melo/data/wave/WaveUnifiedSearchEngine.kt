/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave

import `in`.melo.data.Music
import `in`.melo.data.wave.movies.WaveMovie
import `in`.melo.data.wave.news.WaveArticle

data class MovieSearchMatch(
    val movie: WaveMovie,
    val matchedGenre: String?,
    val score: Int,
)

data class NewsSearchMatch(
    val article: WaveArticle,
    val score: Int,
)

data class MusicSearchMatch(
    val track: Music,
    val fromLibrary: Boolean,
    val score: Int,
)

data class UnifiedSearchResults(
    val movies: List<MovieSearchMatch> = emptyList(),
    val music: List<MusicSearchMatch> = emptyList(),
    val articles: List<NewsSearchMatch> = emptyList(),
) {
    val totalCount: Int get() = movies.size + music.size + articles.size
}

/**
 * Accent-insensitive cross-module unified search engine (FR-17) across Movies, Music, and News.
 * Computes match reasons for Slide 12 "Khớp: ..." badges.
 */
object WaveUnifiedSearchEngine {
    // Lightweight semantic synonym clusters (Vietnamese & English) so queries like "phim hai" or "ai" match broadly.
    private val synonyms: Map<String, List<String>> = mapOf(
        "hai" to listOf("comedy", "funny", "vui", "cuoi"),
        "hoat" to listOf("animation", "cartoon", "blender"),
        "vien" to listOf("sci", "robot", "tuong", "future"),
        "kinh" to listOf("classic", "co dien", "horror"),
        "cong" to listOf("tech", "so hoa", "ai", "dien thoai", "may tinh"),
        "ai" to listOf("tri tue nhan tao", "cong nghe", "gemini", "chatgpt"),
        "nhac" to listOf("music", "song", "playlist", "album"),
    )

    fun search(
        query: String,
        movies: List<WaveMovie>,
        articles: List<WaveArticle>,
        libraryMusic: List<Music>,
        remoteMusic: List<Music>,
    ): UnifiedSearchResults {
        val normQuery = WaveTextNormalization.normalize(query)
        if (normQuery.length < 2) return UnifiedSearchResults()
        val queryTokens = WaveTextNormalization.tokens(query)
        val expandedTokens = queryTokens.flatMap { tok -> listOf(tok) + (synonyms[tok] ?: emptyList()) }.distinct()

        val matchedMovies = movies.mapNotNull { movie ->
            val normTitle = WaveTextNormalization.normalize("${movie.title} ${movie.originalTitle}")
            val normSynopsis = WaveTextNormalization.normalize(movie.synopsis)
            val matchedGenre = movie.genres.firstOrNull { g ->
                val ng = WaveTextNormalization.normalize(g)
                ng.contains(normQuery) || expandedTokens.any { ng.contains(it) }
            }
            var score = 0
            if (normTitle.contains(normQuery)) score += 100
            if (matchedGenre != null) score += 60
            score += queryTokens.count { normTitle.contains(it) } * 25
            score += queryTokens.count { normSynopsis.contains(it) } * 12
            score += expandedTokens.count { normSynopsis.contains(it) || normTitle.contains(it) } * 5
            if (score > 0) MovieSearchMatch(movie, matchedGenre, score) else null
        }.sortedByDescending { it.score }

        val matchedArticles = articles.mapNotNull { article ->
            val normTitle = WaveTextNormalization.normalize(article.title)
            val normDesc = WaveTextNormalization.normalize("${article.description} ${article.sourceName} ${article.topic}")
            var score = 0
            if (normTitle.contains(normQuery)) score += 100
            score += queryTokens.count { normTitle.contains(it) } * 25
            score += queryTokens.count { normDesc.contains(it) } * 12
            score += expandedTokens.count { normTitle.contains(it) || normDesc.contains(it) } * 4
            if (score > 0) NewsSearchMatch(article, score) else null
        }.sortedByDescending { it.score }

        val seenMusic = HashSet<String>()
        val matchedMusic = ArrayList<MusicSearchMatch>()
        for (item in libraryMusic) {
            val hay = WaveTextNormalization.normalize("${item.title} ${item.subtitle} ${item.album}")
            var score = 0
            if (hay.contains(normQuery)) score += 90
            score += queryTokens.count { hay.contains(it) } * 20
            if (score > 0 && seenMusic.add(item.id)) {
                matchedMusic += MusicSearchMatch(item, fromLibrary = true, score = score)
            }
        }
        for (item in remoteMusic) {
            if (seenMusic.add(item.id)) {
                matchedMusic += MusicSearchMatch(item, fromLibrary = false, score = 50)
            }
        }

        return UnifiedSearchResults(
            movies = matchedMovies.take(15),
            music = matchedMusic.sortedByDescending { it.score }.take(15),
            articles = matchedArticles.take(15),
        )
    }
}
