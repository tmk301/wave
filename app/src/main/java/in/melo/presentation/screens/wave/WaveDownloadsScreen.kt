/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens.wave

import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.wave.movies.MovieDownloadStatus
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.playback.AudioCache
import `in`.melo.playback.DownloadCenter
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveSectionHeader
import `in`.melo.presentation.components.wave.formatWaveBytes
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Unified Downloaded Storage screen combining Offline Movies, Saved News, and Music Audio Cache.
 */
@OptIn(UnstableApi::class)
@Composable
fun WaveDownloadsScreen(
    model: MeloModel,
    navController: NavHostController,
) {
    val context = LocalContext.current
    val movieRepo = remember(context) { WaveMovieRepository.get(context) }
    val newsRepo = remember(context) { WaveNewsRepository.get(context) }

    val movies by movieRepo.movies.collectAsStateWithLifecycle()
    val movieDownloads by movieRepo.downloads.collectAsStateWithLifecycle()
    val savedArticles by newsRepo.savedArticles.collectAsStateWithLifecycle()
    val musicDownloadBytes by DownloadCenter.storedBytes.collectAsStateWithLifecycle()

    var audioCacheBytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        movieRepo.ensureLoaded()
        newsRepo.ensureLoaded()
        audioCacheBytes = withContext(Dispatchers.IO) {
            runCatching { AudioCache.usedBytes(context) }.getOrDefault(0L)
        }
    }

    val downloadedMovies = remember(movies, movieDownloads) {
        val byId = movies.associateBy { it.id }
        movieDownloads.values
            .filter { it.status == MovieDownloadStatus.COMPLETED }
            .mapNotNull { rec -> byId[rec.movieId]?.let { it to rec } }
    }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.wave_back),
                    tint = colors.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.wave_downloads_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = MiniPlayerHeight + MeloLayout.Space8),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            // 1. Downloaded Movies
            item(key = "movies_header") {
                WaveSectionHeader(title = stringResource(R.string.wave_downloads_movies_section))
            }
            if (downloadedMovies.isEmpty()) {
                item(key = "movies_empty") {
                    EmptyDownloadCard(text = stringResource(R.string.wave_downloads_empty))
                }
            } else {
                items(downloadedMovies, key = { "dm_${it.first.id}" }) { (movie, rec) ->
                    Surface(
                        shape = MeloLayout.CardShape,
                        color = colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MeloLayout.PageGutter)
                            .clip(MeloLayout.CardShape)
                            .clickable { navController.navigateSafely(Screen.MoviePlayer.createRoute(movie.id)) },
                    ) {
                        Row(
                            modifier = Modifier.padding(MeloLayout.Space3),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = colors.tertiary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = movie.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatWaveBytes(rec.bytesDownloaded),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { navController.navigateSafely(Screen.MoviePlayer.createRoute(movie.id)) },
                                modifier = Modifier.size(MeloLayout.ControlSize),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.wave_movies_watch_now))
                            }
                            IconButton(
                                onClick = { movieRepo.cancelOrDeleteDownload(context, movie.id) },
                                modifier = Modifier.size(MeloLayout.ControlSize),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.wave_delete),
                                    tint = colors.error,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Saved Offline News
            item(key = "news_header") {
                WaveSectionHeader(
                    title = stringResource(R.string.wave_downloads_news_section),
                    actionText = if (savedArticles.isNotEmpty()) stringResource(R.string.wave_downloads_clear_news) else null,
                    onActionClick = { newsRepo.clearSavedArticles() },
                )
            }
            if (savedArticles.isEmpty()) {
                item(key = "news_empty") {
                    EmptyDownloadCard(text = stringResource(R.string.wave_downloads_empty))
                }
            } else {
                items(savedArticles, key = { "dn_${it.id}" }) { article ->
                    Surface(
                        shape = MeloLayout.CardShape,
                        color = colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MeloLayout.PageGutter)
                            .clip(MeloLayout.CardShape)
                            .clickable { navController.navigateSafely(Screen.ArticleDetail.createRoute(article.id)) },
                    ) {
                        Row(
                            modifier = Modifier.padding(MeloLayout.Space3),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = colors.secondary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = article.sourceName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { newsRepo.toggleSave(article) },
                                modifier = Modifier.size(MeloLayout.ControlSize),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.wave_delete),
                                    tint = colors.error,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Offline Music & Audio Cache
            item(key = "music_header") {
                WaveSectionHeader(title = stringResource(R.string.wave_downloads_music_section))
            }
            item(key = "music_storage") {
                Surface(
                    shape = MeloLayout.PanelShape,
                    color = colors.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MeloLayout.PageGutter),
                ) {
                    Row(
                        modifier = Modifier.padding(MeloLayout.Space4),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatWaveBytes(musicDownloadBytes + audioCacheBytes),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.wave_downloads_music_section),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(MeloLayout.Space1))
                        OutlinedButton(
                            onClick = { navController.navigateSafely(Screen.SettingsCategory.createRoute("audio_cache")) },
                            shape = MeloLayout.PillShape,
                        ) {
                            Text(stringResource(R.string.wave_downloads_music_open))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDownloadCard(text: String) {
    Surface(
        shape = MeloLayout.CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MeloLayout.PageGutter),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(MeloLayout.Space4),
        )
    }
}
