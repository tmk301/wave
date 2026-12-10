/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens.wave

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.wave.movies.MovieDownloadStatus
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.WaveSectionHeader
import `in`.melo.presentation.components.wave.formatWaveBytes
import `in`.melo.presentation.components.wave.formatWaveDuration
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.ui.theme.MeloLayout

@Composable
fun MovieDetailScreen(
    model: MeloModel,
    navController: NavHostController,
    movieId: String,
) {
    val context = LocalContext.current
    val repo = remember(context) { WaveMovieRepository.get(context) }
    val movies by repo.movies.collectAsStateWithLifecycle()
    val progressMap by repo.progress.collectAsStateWithLifecycle()
    val downloadsMap by repo.downloads.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()

    val movie = remember(movies, movieId) { movies.firstOrNull { it.id == movieId } }
    if (movie == null) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            OutlinedButton(onClick = { navController.popBackStack() }) {
                Text(stringResource(R.string.wave_back))
            }
        }
        return
    }

    val progress = progressMap[movie.id]
    val download = downloadsMap[movie.id]
    val similar = remember(movies, movie) {
        movies.filter { other -> other.id != movie.id && other.genres.any { it in movie.genres } }.take(6)
    }

    val colors = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = MiniPlayerHeight + MeloLayout.Space8),
        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space4),
    ) {
        item(key = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(colors.primaryContainer),
            ) {
                AsyncImage(
                    model = movie.backdropUrl.ifBlank { movie.posterUrl },
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.45f),
                                0.5f to Color.Transparent,
                                1f to colors.background,
                            )
                        )
                )
                Surface(
                    shape = MeloLayout.PillShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(MeloLayout.PageGutter)
                        .align(Alignment.TopStart),
                ) {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.size(MeloLayout.ControlSize),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.wave_back),
                            tint = Color.White,
                        )
                    }
                }
            }
        }

        item(key = "offline") {
            WaveOfflineBanner(online = online)
        }

        item(key = "meta") {
            Column(
                modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                )
                val ratingPart = movie.rating?.let { " · ★ $it" }.orEmpty()
                Text(
                    text = "${movie.year} · ${formatWaveDuration(movie.durationSec)} · ${movie.license}$ratingPart",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    movie.genres.forEach { genre ->
                        Surface(shape = MeloLayout.PillShape, color = colors.secondaryContainer) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space1),
                            )
                        }
                    }
                }
            }
        }

        item(key = "actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MeloLayout.PageGutter),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                val playLabel = if (progress != null && progress.isResumable) {
                    stringResource(R.string.wave_movies_resume_at, formatWaveDuration((progress.positionMs / 1000L).toInt()))
                } else {
                    stringResource(R.string.wave_movies_watch_now)
                }
                Button(
                    onClick = { navController.navigateSafely(Screen.MoviePlayer.createRoute(movie.id)) },
                    shape = MeloLayout.PillShape,
                    modifier = Modifier.fillMaxWidth().height(MeloLayout.ButtonLarge),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(MeloLayout.Space2))
                    Text(text = playLabel, style = MaterialTheme.typography.labelLarge)
                }

                when (download?.status) {
                    MovieDownloadStatus.COMPLETED -> {
                        val sizeText = formatWaveBytes(download.bytesDownloaded)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                        ) {
                            OutlinedButton(
                                onClick = { navController.navigateSafely(Screen.MoviePlayer.createRoute(movie.id)) },
                                shape = MeloLayout.PillShape,
                                modifier = Modifier.weight(1f).height(MeloLayout.ButtonMedium),
                            ) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = null)
                                Spacer(Modifier.width(MeloLayout.Space2))
                                Text(stringResource(R.string.wave_movies_downloaded, sizeText))
                            }
                            OutlinedButton(
                                onClick = { repo.cancelOrDeleteDownload(context, movie.id) },
                                shape = MeloLayout.PillShape,
                                modifier = Modifier.height(MeloLayout.ButtonMedium),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.wave_movies_delete_download))
                            }
                        }
                    }
                    MovieDownloadStatus.DOWNLOADING, MovieDownloadStatus.QUEUED -> {
                        Surface(
                            shape = MeloLayout.CardShape,
                            color = colors.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(MeloLayout.Space3),
                                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.wave_movies_downloading, download.percent),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { repo.cancelOrDeleteDownload(context, movie.id) },
                                        modifier = Modifier.size(MeloLayout.ControlSize),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.wave_movies_cancel_download))
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { download.percent / 100f },
                                    color = colors.tertiary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = { repo.download(context, movie) },
                            enabled = online,
                            shape = MeloLayout.PillShape,
                            modifier = Modifier.fillMaxWidth().height(MeloLayout.ButtonMedium),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(MeloLayout.Space2))
                            Text(stringResource(R.string.wave_movies_download, movie.sizeHintMb))
                        }
                    }
                }
            }
        }

        item(key = "synopsis") {
            Surface(
                shape = MeloLayout.PanelShape,
                color = colors.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MeloLayout.PageGutter),
            ) {
                Column(
                    modifier = Modifier.padding(MeloLayout.Space4),
                    verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                ) {
                    Text(
                        text = stringResource(R.string.wave_movies_synopsis),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = movie.synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(MeloLayout.Space1))
                    Text(
                        text = "${stringResource(R.string.wave_movies_license_label)}: ${movie.license} · ${movie.attribution}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        if (similar.isNotEmpty()) {
            item(key = "similar_header") {
                WaveSectionHeader(title = stringResource(R.string.wave_movies_similar))
            }
            item(key = "similar_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                    horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                ) {
                    items(similar, key = { it.id }) { item ->
                        MovieGridCard(
                            movie = item,
                            isOfflineReady = downloadsMap[item.id]?.status == MovieDownloadStatus.COMPLETED,
                            onClick = { navController.navigateSafely(Screen.MovieDetail.createRoute(item.id)) },
                            modifier = Modifier.width(168.dp),
                        )
                    }
                }
            }
        }
    }
}
