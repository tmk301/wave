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
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.wave.movies.MovieDownloadStatus
import `in`.melo.data.wave.movies.MovieWatchProgress
import `in`.melo.data.wave.movies.WaveMovie
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.WaveSectionHeader
import `in`.melo.presentation.components.wave.formatWaveDuration
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.launch

private const val FILTER_ALL = "__all__"
private const val FILTER_DOWNLOADED = "__downloaded__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoviesScreen(
    model: MeloModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
) {
    val context = LocalContext.current
    val repo = remember(context) { WaveMovieRepository.get(context) }
    val movies by repo.movies.collectAsStateWithLifecycle()
    val progressMap by repo.progress.collectAsStateWithLifecycle()
    val downloadsMap by repo.downloads.collectAsStateWithLifecycle()
    val refreshing by repo.refreshing.collectAsStateWithLifecycle()
    val lastUpdatedMs by repo.lastUpdatedMs.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var selectedFilter by rememberSaveable { mutableStateOf(FILTER_ALL) }

    LaunchedEffect(online) {
        repo.ensureLoaded()
        if (online) repo.refresh(force = false)
    }

    val genres = remember(movies) {
        movies.flatMap { it.genres }.distinct().take(6)
    }

    val continueWatching = remember(movies, progressMap) {
        val byId = movies.associateBy { it.id }
        progressMap.values
            .filter { it.isResumable }
            .sortedByDescending { it.updatedAtMs }
            .mapNotNull { prog -> byId[prog.movieId]?.let { it to prog } }
    }

    val filteredMovies = remember(movies, selectedFilter, downloadsMap) {
        when (selectedFilter) {
            FILTER_ALL -> movies
            FILTER_DOWNLOADED -> movies.filter { downloadsMap[it.id]?.status == MovieDownloadStatus.COMPLETED }
            else -> movies.filter { selectedFilter in it.genres }
        }
    }

    val featuredMovie = remember(movies) {
        movies.firstOrNull { it.featured } ?: movies.firstOrNull()
    }

    val bottomSpace = paddingValues.calculateBottomPadding() + MiniPlayerHeight + MeloLayout.Space6

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.wave_movies_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { navController.navigateSafely(Screen.UnifiedSearch.route) },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.wave_search_placeholder),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        WaveOfflineBanner(online = online, lastUpdatedMs = lastUpdatedMs)

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { repo.refresh(force = true) } },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomSpace),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            ) {
                if (featuredMovie != null && selectedFilter == FILTER_ALL) {
                    item(key = "featured") {
                        FeaturedMovieCard(
                            movie = featuredMovie,
                            isOfflineReady = downloadsMap[featuredMovie.id]?.status == MovieDownloadStatus.COMPLETED,
                            onWatch = { navController.navigateSafely(Screen.MoviePlayer.createRoute(featuredMovie.id)) },
                            onOpenDetail = { navController.navigateSafely(Screen.MovieDetail.createRoute(featuredMovie.id)) },
                        )
                    }
                }

                item(key = "filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                    ) {
                        item {
                            WaveFilterChip(
                                label = stringResource(R.string.wave_cat_all),
                                selected = selectedFilter == FILTER_ALL,
                                onClick = { selectedFilter = FILTER_ALL },
                            )
                        }
                        item {
                            WaveFilterChip(
                                label = stringResource(R.string.wave_movies_filter_downloaded),
                                selected = selectedFilter == FILTER_DOWNLOADED,
                                onClick = { selectedFilter = FILTER_DOWNLOADED },
                                icon = Icons.Rounded.DownloadDone,
                            )
                        }
                        items(genres, key = { it }) { genre ->
                            WaveFilterChip(
                                label = genre,
                                selected = selectedFilter == genre,
                                onClick = { selectedFilter = genre },
                            )
                        }
                    }
                }

                if (continueWatching.isNotEmpty() && selectedFilter == FILTER_ALL) {
                    item(key = "continue_header") {
                        WaveSectionHeader(title = stringResource(R.string.wave_section_continue_watching))
                    }
                    item(key = "continue_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            items(continueWatching, key = { it.first.id }) { (movie, prog) ->
                                ContinueWatchingMovieCard(
                                    movie = movie,
                                    progress = prog,
                                    onClick = { navController.navigateSafely(Screen.MoviePlayer.createRoute(movie.id)) },
                                )
                            }
                        }
                    }
                }

                if (filteredMovies.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            shape = MeloLayout.PanelShape,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MeloLayout.PageGutter),
                        ) {
                            Text(
                                text = stringResource(R.string.wave_movies_empty_downloaded),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(MeloLayout.Space5),
                            )
                        }
                    }
                } else {
                    val rows = filteredMovies.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MeloLayout.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            pair.forEach { movie ->
                                MovieGridCard(
                                    movie = movie,
                                    isOfflineReady = downloadsMap[movie.id]?.status == MovieDownloadStatus.COMPLETED,
                                    onClick = { navController.navigateSafely(Screen.MovieDetail.createRoute(movie.id)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                item(key = "license_footer") {
                    Text(
                        text = stringResource(R.string.wave_movies_open_source_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedMovieCard(
    movie: WaveMovie,
    isOfflineReady: Boolean,
    onWatch: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MeloLayout.PageGutter)
            .aspectRatio(16f / 9f)
            .clip(MeloLayout.PanelShape)
            .background(colors.primaryContainer)
            .clickable(onClick = onOpenDetail),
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
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.25f),
                        1f to Color.Black.copy(alpha = 0.85f),
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(MeloLayout.Space3),
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
        ) {
            if (isOfflineReady) {
                Surface(shape = MeloLayout.PillShape, color = colors.tertiary) {
                    Text(
                        text = stringResource(R.string.wave_movies_offline_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onTertiary,
                        modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                    )
                }
            }
            Surface(shape = MeloLayout.PillShape, color = Color.Black.copy(alpha = 0.6f)) {
                Text(
                    text = movie.license,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(MeloLayout.Space4),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
        ) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${movie.year} · ${formatWaveDuration(movie.durationSec)} · ${movie.genres.take(2).joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(MeloLayout.Space1))
            Button(
                onClick = onWatch,
                shape = MeloLayout.PillShape,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(MeloLayout.IconMedium))
                Spacer(Modifier.width(MeloLayout.Space1))
                Text(text = stringResource(R.string.wave_movies_watch_now), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun ContinueWatchingMovieCard(
    movie: WaveMovie,
    progress: MovieWatchProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MeloLayout.CardShape,
        color = colors.surface,
        modifier = modifier
            .width(240.dp)
            .clip(MeloLayout.CardShape)
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(colors.surfaceVariant),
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
                        .background(Color.Black.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(shape = MeloLayout.PillShape, color = Color.Black.copy(alpha = 0.65f)) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(MeloLayout.Space2).size(MeloLayout.IconDefault),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    color = colors.tertiary,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }
            Column(modifier = Modifier.padding(MeloLayout.Space3)) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.wave_remaining_minutes, progress.remainingMinutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun MovieGridCard(
    movie: WaveMovie,
    isOfflineReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MeloLayout.CardShape,
        color = colors.surface,
        modifier = modifier
            .clip(MeloLayout.CardShape)
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(colors.surfaceVariant),
            ) {
                AsyncImage(
                    model = movie.posterUrl.ifBlank { movie.backdropUrl },
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isOfflineReady) {
                    Surface(
                        shape = MeloLayout.PillShape,
                        color = colors.tertiary,
                        modifier = Modifier.align(Alignment.TopEnd).padding(MeloLayout.Space2),
                    ) {
                        Text(
                            text = stringResource(R.string.wave_movies_offline_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onTertiary,
                            modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(MeloLayout.Space3),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${movie.year} · ${formatWaveDuration(movie.durationSec)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = movie.genres.take(2).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
