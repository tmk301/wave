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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.wave.WaveSearchHistoryStore
import `in`.melo.data.wave.WaveUnifiedSearchEngine
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.data.wave.news.NewsTopic
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveAiBadge
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.WaveSectionHeader
import `in`.melo.presentation.components.wave.formatWaveDuration
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.delay

private const val SEARCH_TAB_ALL = 0
private const val SEARCH_TAB_MOVIES = 1
private const val SEARCH_TAB_MUSIC = 2
private const val SEARCH_TAB_NEWS = 3

/**
 * Unified Search across Movies, Music, and News (FR-17, Slide 12 center mockup).
 */
@Composable
fun UnifiedSearchScreen(
    model: MeloModel,
    navController: NavHostController,
) {
    val context = LocalContext.current
    val movieRepo = remember(context) { WaveMovieRepository.get(context) }
    val newsRepo = remember(context) { WaveNewsRepository.get(context) }
    val historyStore = remember(context) { WaveSearchHistoryStore.get(context) }

    val online by model.online.collectAsStateWithLifecycle()
    val movies by movieRepo.movies.collectAsStateWithLifecycle()
    val feedArticles by newsRepo.feed.collectAsStateWithLifecycle()
    val savedArticles by newsRepo.savedArticles.collectAsStateWithLifecycle()
    val libraryUi by model.library.collectAsStateWithLifecycle()
    val discovery by model.discovery.collectAsStateWithLifecycle()
    val recentQueries by historyStore.recentQueries.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var filterTab by rememberSaveable { mutableIntStateOf(SEARCH_TAB_ALL) }

    LaunchedEffect(Unit) {
        movieRepo.ensureLoaded()
        newsRepo.ensureLoaded()
        historyStore.ensureLoaded()
    }

    LaunchedEffect(query, online) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            delay(250L)
            if (online) model.search(trimmed)
        }
    }

    val allArticles = remember(feedArticles, savedArticles) {
        (savedArticles + feedArticles).distinctBy { it.id }
    }
    val libraryMusic = remember(libraryUi) {
        (libraryUi.tracks + libraryUi.items).distinctBy { it.id }
    }
    val results = remember(query, movies, allArticles, libraryMusic, discovery.results) {
        WaveUnifiedSearchEngine.search(
            query = query,
            movies = movies,
            articles = allArticles,
            libraryMusic = libraryMusic,
            remoteMusic = if (query.trim().length >= 2) discovery.results else emptyList(),
        )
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
                .padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space2),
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
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.wave_search_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                shape = MeloLayout.PillShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        historyStore.record(query)
                        if (online && query.trim().length >= 2) model.search(query.trim())
                    }
                ),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = null)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MeloLayout.Space2),
            )
        }

        Box(modifier = Modifier.padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space1)) {
            WaveAiBadge(text = stringResource(R.string.wave_search_semantic_hint))
        }

        WaveOfflineBanner(online = online)

        if (query.trim().length >= 2) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                item {
                    WaveFilterChip(
                        label = stringResource(R.string.wave_cat_all),
                        selected = filterTab == SEARCH_TAB_ALL,
                        onClick = { filterTab = SEARCH_TAB_ALL },
                    )
                }
                item {
                    WaveFilterChip(
                        label = stringResource(R.string.wave_search_count_format, stringResource(R.string.wave_cat_movies), results.movies.size),
                        selected = filterTab == SEARCH_TAB_MOVIES,
                        onClick = { filterTab = SEARCH_TAB_MOVIES },
                    )
                }
                item {
                    WaveFilterChip(
                        label = stringResource(R.string.wave_search_count_format, stringResource(R.string.wave_cat_music), results.music.size),
                        selected = filterTab == SEARCH_TAB_MUSIC,
                        onClick = { filterTab = SEARCH_TAB_MUSIC },
                    )
                }
                item {
                    WaveFilterChip(
                        label = stringResource(R.string.wave_search_count_format, stringResource(R.string.wave_cat_news), results.articles.size),
                        selected = filterTab == SEARCH_TAB_NEWS,
                        onClick = { filterTab = SEARCH_TAB_NEWS },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = MiniPlayerHeight + MeloLayout.Space8),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            if (query.trim().length < 2) {
                if (recentQueries.isNotEmpty()) {
                    item(key = "recent_header") {
                        WaveSectionHeader(title = stringResource(R.string.wave_search_recent))
                    }
                    items(recentQueries, key = { it }) { past ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { query = past }
                                .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space3),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = colors.onSurfaceVariant)
                            Text(
                                text = past,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else if (results.totalCount == 0) {
                item(key = "empty") {
                    Surface(
                        shape = MeloLayout.PanelShape,
                        color = colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
                    ) {
                        Text(
                            text = stringResource(R.string.wave_search_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(MeloLayout.Space5),
                        )
                    }
                }
            } else {
                // Movies group
                if (results.movies.isNotEmpty() && (filterTab == SEARCH_TAB_ALL || filterTab == SEARCH_TAB_MOVIES)) {
                    item(key = "movies_group_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_cat_movies),
                            actionText = if (filterTab == SEARCH_TAB_ALL) stringResource(R.string.wave_search_view_count, results.movies.size) else null,
                            onActionClick = { filterTab = SEARCH_TAB_MOVIES },
                        )
                    }
                    val list = if (filterTab == SEARCH_TAB_ALL) results.movies.take(3) else results.movies
                    items(list, key = { "sm_${it.movie.id}" }) { hit ->
                        val reason = hit.matchedGenre
                            ?.let { stringResource(R.string.wave_match_movie_genre, it) }
                            ?: stringResource(R.string.wave_match_movie_title)
                        UnifiedResultRow(
                            title = hit.movie.title,
                            subtitle = "${hit.movie.year} · ${formatWaveDuration(hit.movie.durationSec)}",
                            matchBadge = stringResource(R.string.wave_search_match_prefix, reason),
                            imageUrl = hit.movie.posterUrl.ifBlank { hit.movie.backdropUrl },
                            fallbackIcon = Icons.Rounded.Movie,
                            onClick = {
                                historyStore.record(query)
                                navController.navigateSafely(Screen.MovieDetail.createRoute(hit.movie.id))
                            },
                        )
                    }
                }

                // Music group
                if (results.music.isNotEmpty() && (filterTab == SEARCH_TAB_ALL || filterTab == SEARCH_TAB_MUSIC)) {
                    item(key = "music_group_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_cat_music),
                            actionText = if (filterTab == SEARCH_TAB_ALL) stringResource(R.string.wave_search_view_count, results.music.size) else null,
                            onActionClick = { filterTab = SEARCH_TAB_MUSIC },
                        )
                    }
                    val list = if (filterTab == SEARCH_TAB_ALL) results.music.take(4) else results.music
                    items(list, key = { "st_${it.track.id}" }) { hit ->
                        val reason = stringResource(
                            if (hit.fromLibrary) R.string.wave_match_music_library else R.string.wave_match_music_online
                        )
                        UnifiedResultRow(
                            title = hit.track.title,
                            subtitle = hit.track.subtitle,
                            matchBadge = stringResource(R.string.wave_search_match_prefix, reason),
                            imageUrl = hit.track.imageUrl,
                            fallbackIcon = Icons.Rounded.MusicNote,
                            trailingPlay = true,
                            onClick = {
                                historyStore.record(query)
                                navController.openMusic(model.ui, hit.track)
                            },
                        )
                    }
                }

                // News group
                if (results.articles.isNotEmpty() && (filterTab == SEARCH_TAB_ALL || filterTab == SEARCH_TAB_NEWS)) {
                    item(key = "news_group_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_cat_news),
                            actionText = if (filterTab == SEARCH_TAB_ALL) stringResource(R.string.wave_search_view_count, results.articles.size) else null,
                            onActionClick = { filterTab = SEARCH_TAB_NEWS },
                        )
                    }
                    val list = if (filterTab == SEARCH_TAB_ALL) results.articles.take(4) else results.articles
                    items(list, key = { "sn_${it.article.id}" }) { hit ->
                        val topicName = newsTopicLabel(NewsTopic.fromKey(hit.article.topic))
                        val reason = stringResource(R.string.wave_match_news_topic, topicName, hit.article.sourceName)
                        UnifiedResultRow(
                            title = hit.article.title,
                            subtitle = hit.article.description,
                            matchBadge = stringResource(R.string.wave_search_match_prefix, reason),
                            imageUrl = hit.article.imageUrl,
                            fallbackIcon = Icons.Rounded.Newspaper,
                            onClick = {
                                historyStore.record(query)
                                navController.navigateSafely(Screen.ArticleDetail.createRoute(hit.article.id))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedResultRow(
    title: String,
    subtitle: String,
    matchBadge: String,
    imageUrl: String?,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    trailingPlay: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MeloLayout.CardShape,
        color = colors.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MeloLayout.PageGutter)
            .clip(MeloLayout.CardShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MeloLayout.Space3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
        ) {
            Box(
                modifier = Modifier
                    .size(MeloLayout.ArtList)
                    .clip(MeloLayout.ArtworkShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                WaveAiBadge(text = matchBadge)
            }
            if (trailingPlay) {
                Spacer(Modifier.width(MeloLayout.Space1))
                Surface(shape = CircleShape, color = colors.primary, modifier = Modifier.size(36.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(MeloLayout.IconMedium),
                        )
                    }
                }
            }
        }
    }
}
