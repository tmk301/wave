/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.wave.movies

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class WaveMovieStoreTest {
    private val sampleMovies = listOf(
        WaveMovie(
            id = "m1",
            title = "Big Buck Bunny",
            durationSec = 600,
            genres = listOf("Hoạt hình"),
            streamUrl = "https://example.test/bbb.mp4",
        ),
        WaveMovie(
            id = "m2",
            title = "Sintel",
            durationSec = 900,
            genres = listOf("Phiêu lưu"),
            streamUrl = "https://example.test/sintel.mp4",
        ),
    )

    @Test fun loadsSeedWhenCacheEmptyAndPersistsResumeProgress() {
        val dir = Files.createTempDirectory("wave-movie-store").toFile()
        try {
            val store = WaveMovieStore(dir)
            store.ensureLoaded { sampleMovies }
            assertEquals(2, store.movies.value.size)

            store.saveProgress("m1", positionMs = 120_000L, durationMs = 600_000L, nowMs = 1000L)
            store.saveProgress("m2", positionMs = 870_000L, durationMs = 900_000L, nowMs = 2000L) // >= 95% completed

            val resuming = store.continueWatching()
            assertEquals(1, resuming.size)
            assertEquals("m1", resuming[0].first.id)
            assertEquals(8, resuming[0].second.remainingMinutes)
            assertTrue(store.getProgress("m2")!!.isCompleted)
            assertFalse(store.getProgress("m2")!!.isResumable)

            // Reload from disk in a fresh store instance
            val reloaded = WaveMovieStore(dir)
            reloaded.ensureLoaded { sampleMovies }
            assertEquals(120_000L, reloaded.getProgress("m1")?.positionMs)

            reloaded.clearWatchHistory()
            assertTrue(reloaded.continueWatching().isEmpty())
            assertNull(reloaded.getProgress("m1"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun repositoryRefreshesFromRemoteJsonAndFallsBackOffline() = runTest {
        val dir = Files.createTempDirectory("wave-movie-repo").toFile()
        try {
            val store = WaveMovieStore(dir)
            val remoteJson = """{"movies":[{"id":"m3","title":"Tears of Steel","durationSec":734,"genres":["Khoa học viễn tưởng"],"streamUrl":"https://example.test/tos.mp4"}],"updatedAt":"2026-12-10T00:00:00Z","tmdbEnriched":true}"""
            val repo = WaveMovieRepository(
                store = store,
                seedLoader = { sampleMovies },
                remoteFetcher = { remoteJson },
            )
            repo.ensureLoaded()
            assertEquals(2, repo.movies.value.size)

            assertTrue(repo.refresh(force = true))
            assertEquals(1, repo.movies.value.size)
            assertEquals("Tears of Steel", repo.movies.value[0].title)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun refreshKeepsTheSeedDurationOverTheServerRuntime() = runTest {
        val dir = Files.createTempDirectory("wave-movie-duration").toFile()
        try {
            // Server (TMDB) says 8 minutes for Big Buck Bunny; the bundled seed has the streamed file's 596 s.
            val remoteJson = """{"movies":[{"id":"m1","title":"Big Buck Bunny","durationSec":480,"streamUrl":"https://example.test/bbb.mp4"},{"id":"m9","title":"Other","durationSec":300,"streamUrl":"https://example.test/o.mp4"}]}"""
            val seed = sampleMovies.map { if (it.id == "m1") it.copy(durationSec = 596) else it }
            val repo = WaveMovieRepository(store = WaveMovieStore(dir), seedLoader = { seed }, remoteFetcher = { remoteJson })
            assertTrue(repo.refresh(force = true))
            assertEquals(596, repo.findById("m1")?.durationSec)
            assertEquals(300, repo.findById("m9")?.durationSec)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun cachedCatalogFromBeforeTheFixRestoresSeedDurationOnLoad() {
        val dir = Files.createTempDirectory("wave-movie-cached-duration").toFile()
        try {
            val staleCached = listOf(
                sampleMovies.first().copy(durationSec = 480),
                WaveMovie(id = "m9", title = "Other", durationSec = 300, streamUrl = "https://example.test/o.mp4"),
            )
            WaveMovieStore(dir).saveCatalog(staleCached, updatedAtMs = 123_456L)

            val seed = sampleMovies.map { if (it.id == "m1") it.copy(durationSec = 596) else it }
            val reloaded = WaveMovieStore(dir)
            reloaded.ensureLoaded { seed }

            assertEquals(596, reloaded.movies.value.first { it.id == "m1" }.durationSec)
            assertEquals(300, reloaded.movies.value.first { it.id == "m9" }.durationSec)
            assertEquals(123_456L, reloaded.lastUpdatedMs.value)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun legacySchemaCatalogCacheIsUpgradedToSeedWhileKeepingProgress() {
        val dir = Files.createTempDirectory("wave-movie-upgrade").toFile()
        try {
            val legacyJson = """{"movies":[{"id":"m1","title":"Big Buck Bunny","durationSec":600,"genres":["Hoạt hình"],"streamUrl":"https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"}],"updatedAtMs":999999999999}"""
            dir.resolve("catalog.json").writeText(legacyJson)
            val initial = WaveMovieStore(dir)
            initial.ensureLoaded { sampleMovies }
            assertEquals("https://example.test/bbb.mp4", initial.movies.value.first().streamUrl)
            assertEquals(0L, initial.lastUpdatedMs.value)

            initial.saveProgress("m1", positionMs = 45_000L, durationMs = 600_000L, nowMs = 5000L)
            val reloaded = WaveMovieStore(dir)
            reloaded.ensureLoaded { sampleMovies }
            assertEquals("https://example.test/bbb.mp4", reloaded.movies.value.first().streamUrl)
            assertEquals(45_000L, reloaded.getProgress("m1")?.positionMs)
        } finally {
            dir.deleteRecursively()
        }
    }
}
