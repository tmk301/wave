/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.whisper

import `in`.melo.data.preferences.AppSettings
import kotlinx.serialization.Serializable
import java.util.Locale

enum class MovieSubtitleMode(val storageKey: String) {
    OFF(AppSettings.SUBTITLE_MODE_OFF),
    ORIGINAL(AppSettings.SUBTITLE_MODE_ORIGINAL),
    VIETNAMESE(AppSettings.SUBTITLE_MODE_VIETNAMESE),
    BILINGUAL(AppSettings.SUBTITLE_MODE_BILINGUAL);

    val needsVietnameseTranslation: Boolean
        get() = this == VIETNAMESE || this == BILINGUAL

    companion object {
        fun fromStorageKey(key: String?): MovieSubtitleMode =
            entries.firstOrNull { it.storageKey == key } ?: OFF
    }
}

@Serializable
data class WhisperSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val translatedText: String? = null,
)

@Serializable
data class WhisperApiResponse(
    val mediaId: String = "",
    val chunkIndex: Int = 0,
    val language: String = "",
    val mode: String = "subtitle",
    val segments: List<WhisperSegment> = emptyList(),
    val aiGenerated: Boolean = true,
    val model: String = "",
    val cached: Boolean = false,
    val updatedAt: String = "",
)

@Serializable
internal data class MovieSubtitleCacheFile(
    val movieId: String,
    val language: String = "",
    val chunks: Map<Int, List<WhisperSegment>> = emptyMap(),
    val updatedAtMs: Long = 0L,
)

data class ActiveSubtitleCue(
    val primaryLine: String,
    val secondaryLine: String? = null,
)

object WhisperLrcFormatter {
    const val AI_LRC_MARKER = "[by:Wave Whisper AI]"
    const val MOVIE_CHUNK_DURATION_MS = 45_000L

    fun formatLrc(segments: List<WhisperSegment>): String {
        val cleaned = segments
            .filter { it.text.isNotBlank() }
            .sortedBy { it.startMs }
        if (cleaned.isEmpty()) return ""
        val sb = StringBuilder()
        sb.appendLine(AI_LRC_MARKER)
        for (seg in cleaned) {
            val totalCs = (seg.startMs.coerceAtLeast(0L) / 10L)
            val minutes = totalCs / 6000L
            val seconds = (totalCs % 6000L) / 100L
            val centis = totalCs % 100L
            val stamp = String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centis)
            sb.append(stamp).append(' ').appendLine(seg.text.trim())
        }
        return sb.toString().trimEnd()
    }

    fun isWhisperGeneratedLrc(rawLrc: String): Boolean =
        rawLrc.contains(AI_LRC_MARKER, ignoreCase = true)

    fun findActiveCue(
        segments: List<WhisperSegment>,
        positionMs: Long,
        mode: MovieSubtitleMode,
    ): ActiveSubtitleCue? {
        if (mode == MovieSubtitleMode.OFF || segments.isEmpty()) return null
        val match = segments.firstOrNull { positionMs in it.startMs..it.endMs } ?: return null
        val original = match.text.trim()
        if (original.isEmpty()) return null
        val vi = match.translatedText?.trim()?.takeIf { it.isNotEmpty() }

        return when (mode) {
            MovieSubtitleMode.OFF -> null
            MovieSubtitleMode.ORIGINAL -> ActiveSubtitleCue(primaryLine = original)
            MovieSubtitleMode.VIETNAMESE -> ActiveSubtitleCue(primaryLine = vi ?: original)
            MovieSubtitleMode.BILINGUAL -> {
                if (vi != null && !vi.equals(original, ignoreCase = true)) {
                    ActiveSubtitleCue(primaryLine = vi, secondaryLine = original)
                } else {
                    ActiveSubtitleCue(primaryLine = original)
                }
            }
        }
    }
}
