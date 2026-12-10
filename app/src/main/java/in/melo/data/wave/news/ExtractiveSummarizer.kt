/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.news

/**
 * Deterministic on-device extractive fallback when offline or when the AI proxy is unavailable.
 * Extracts 2-3 clean, non-redundant key points strictly from the RSS title and description.
 */
object ExtractiveSummarizer {
    fun summarize(article: WaveArticle, nowMs: Long = System.currentTimeMillis()): ArticleAiSummary {
        val bullets = ArrayList<String>(3)
        val cleanTitle = article.title.replace(Regex("\\s+"), " ").trim()
        val cleanDesc = article.description.replace(Regex("\\s+"), " ").trim()

        val sentences = cleanDesc
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim().trimEnd(';') }
            .filter { it.length >= 16 }

        if (sentences.isNotEmpty()) {
            for (sentence in sentences) {
                if (bullets.size >= 3) break
                val normalized = sentence.take(180).trim()
                if (bullets.none { it.equals(normalized, ignoreCase = true) }) {
                    bullets += normalized
                }
            }
        }

        if (bullets.size < 2 && cleanTitle.isNotBlank()) {
            val alreadyContainsTitle = bullets.any { it.contains(cleanTitle, ignoreCase = true) }
            if (!alreadyContainsTitle) {
                bullets.add(0, cleanTitle)
            }
        }

        if (bullets.size < 2 && cleanDesc.length > 60) {
            val clauses = cleanDesc.split(Regex("[,;–—]")).map(String::trim).filter { it.length >= 18 }
            for (clause in clauses) {
                if (bullets.size >= 2) break
                if (bullets.none { it.contains(clause, ignoreCase = true) }) {
                    bullets += clause.take(160)
                }
            }
        }

        if (bullets.isEmpty() && cleanTitle.isNotBlank()) {
            bullets += cleanTitle
        }

        return ArticleAiSummary(
            articleId = article.id,
            bullets = bullets.take(3),
            aiGenerated = false,
            isLocalFallback = true,
            model = "local-extractive",
            updatedAtMs = nowMs,
        )
    }
}
