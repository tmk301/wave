/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.repository.LyricsRepository
import `in`.melo.data.wave.news.NewsSourcesConfig
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.data.wave.news.WaveNewsStore
import `in`.melo.playback.equalizerDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a backup holds: settings, pins, local playlists, search history, equalizer, and Wave custom news sources.
 * It never holds the Spotify session, which stays in Android Keystore, nor any audio.
 */
class BackupManager(
    context: Context,
    private val pins: PinnedStore,
    private val playlists: LocalPlaylistStore,
) {
    private val app = context.applicationContext
    private val settings = SettingsStore.get(app)
    private val lyricsRepo by lazy { LyricsRepository(app) }

    suspend fun export(searchHistory: List<Music>): String {
        val equalizer = JSONObject()
        app.equalizerDataStore.data.first().asMap().forEach { (key, value) ->
            equalizer.put(key.name, JSONObject().put("type", value::class.java.simpleName).put("value", value.toString()))
        }
        val exportSettings = settings.settings.value.toJson().apply { remove("analyticsEnabled"); remove("crashReportsEnabled") }
        val newsSourcesJson = JSONObject(
            WaveNewsStore.JSON.encodeToString(WaveNewsRepository.get(app).store.exportSourcesConfig())
        )
        val savedLyricsJson = JSONObject()
        lyricsRepo.exportSavedLyrics().forEach { (hash, lrc) ->
            savedLyricsJson.put(hash, lrc)
        }
        return JSONObject()
            .put("format", FORMAT).put("version", VERSION)
            .put("settings", exportSettings)
            .put("pins", JSONArray(encodePins(pins.pins.value)))
            .put("localPlaylists", JSONArray(encodeLocalPlaylists(playlists.playlists.value)))
            .put("searchHistory", JSONArray(encodePins(searchHistory)))
            .put("equalizer", equalizer)
            .put("waveNewsSources", newsSourcesJson)
            .put("savedLyrics", savedLyricsJson)
            .toString(2)
    }

    /** Validates the whole file before changing anything. Returns the search history to restore. */
    suspend fun restore(content: String): List<Music> {
        val root = JSONObject(content)
        require(root.optString("format") == FORMAT) { "Not a Wave backup" }
        // A backup must not silently change this installation's privacy choices.
        val restoredSettings = AppSettings.fromJson(root.getJSONObject("settings"))
            .copy(
                analyticsEnabled = settings.settings.value.analyticsEnabled,
                crashReportsEnabled = settings.settings.value.crashReportsEnabled,
            )
        val restoredPins = decodePins(root.getJSONArray("pins").toString())
        val restoredPlaylists = decodeLocalPlaylists(root.getJSONArray("localPlaylists").toString())
        // Older backups hold typed queries (strings): only result entries are kept.
        val history = root.optJSONArray("searchHistory")?.let { list ->
            decodePins(JSONArray((0 until list.length()).mapNotNull { list.optJSONObject(it) }).toString())
        }.orEmpty()
        val restoredNewsSources = root.optJSONObject("waveNewsSources")?.let { obj ->
            runCatching { WaveNewsStore.JSON.decodeFromString<NewsSourcesConfig>(obj.toString()) }.getOrNull()
        }
        settings.update { restoredSettings }
        pins.replaceAll(restoredPins)
        playlists.replaceAll(restoredPlaylists)
        if (restoredNewsSources != null) {
            WaveNewsRepository.get(app).store.replaceSourcesConfig(restoredNewsSources)
        }
        root.optJSONObject("savedLyrics")?.let { savedObj ->
            val entries = LinkedHashMap<String, String>()
            savedObj.keys().forEach { key ->
                val value = savedObj.optString(key, "")
                if (value.isNotBlank()) entries[key] = value
            }
            if (entries.isNotEmpty()) {
                lyricsRepo.restoreSavedLyrics(entries)
            }
        }
        root.optJSONObject("equalizer")?.let { equalizer ->
            app.equalizerDataStore.edit { store ->
                store.clear()
                equalizer.keys().forEach { name ->
                    val entry = equalizer.getJSONObject(name)
                    val value = entry.getString("value")
                    when (entry.getString("type")) {
                        "Boolean" -> store[booleanPreferencesKey(name)] = value.toBoolean()
                        "Integer" -> store[intPreferencesKey(name)] = value.toInt()
                        "Long" -> store[longPreferencesKey(name)] = value.toLong()
                        "Float" -> store[floatPreferencesKey(name)] = value.toFloat()
                        "String" -> store[stringPreferencesKey(name)] = value
                    }
                }
            }
        }
        return history
    }

    private companion object {
        val FORMAT = MeloStorageIds.backupFormat
        const val VERSION = 1
    }
}
