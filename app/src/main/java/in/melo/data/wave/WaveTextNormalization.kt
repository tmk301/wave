/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.util.Locale

/**
 * Accent-insensitive Vietnamese + Latin text normalization for local unified search (FR-17)
 * and recommendation matching (FR-18).
 */
object WaveTextNormalization {
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonWordRegex = Regex("[^a-z0-9\\s]+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return diacriticsRegex.replace(decomposed, "")
            .replace('đ', 'd')
            .replace('Đ', 'd')
            .lowercase(Locale.ROOT)
            .let { nonWordRegex.replace(it, " ") }
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun tokens(input: String): List<String> =
        normalize(input).split(' ').filter { it.length >= 2 }
}

/**
 * Local recent search queries persisted privately on the device.
 */
class WaveSearchHistoryStore(private val rootDir: File) {
    private val file = File(rootDir, "search-history.json")
    private val mutable = MutableStateFlow<List<String>>(emptyList())
    val recentQueries: StateFlow<List<String>> = mutable.asStateFlow()
    private var loaded = false

    @Synchronized
    fun ensureLoaded() {
        if (loaded) return
        loaded = true
        if (!file.isFile) return
        mutable.value = runCatching {
            JSON.decodeFromString<List<String>>(file.readText())
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun record(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        ensureLoaded()
        val next = (listOf(trimmed) + mutable.value.filterNot { it.equals(trimmed, ignoreCase = true) }).take(MAX_ITEMS)
        mutable.value = next
        write(next)
    }

    @Synchronized
    fun clear() {
        ensureLoaded()
        mutable.value = emptyList()
        file.delete()
    }

    private fun write(items: List<String>) {
        val tmp = File(file.path + ".tmp")
        try {
            file.parentFile?.mkdirs()
            tmp.writeText(JSON.encodeToString(items))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    companion object {
        private const val MAX_ITEMS = 12
        private val JSON = Json { ignoreUnknownKeys = true }
        @Volatile private var instance: WaveSearchHistoryStore? = null

        fun get(context: Context): WaveSearchHistoryStore = instance ?: synchronized(this) {
            instance ?: WaveSearchHistoryStore(File(context.applicationContext.noBackupFilesDir, "wave")).also {
                it.ensureLoaded()
                instance = it
            }
        }
    }
}
