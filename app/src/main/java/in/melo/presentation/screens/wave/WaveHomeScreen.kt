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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import `in`.melo.data.wave.WaveForYouItem
import `in`.melo.data.wave.WavePickReason
import `in`.melo.data.wave.WaveRecommendationEngine
import `in`.melo.data.wave.movies.MovieDownloadStatus
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.data.wave.news.NewsTopic
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.presentation.components.MeloMark
import `in`.melo.presentation.components.MeloWordmark
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.WaveSectionHeader
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.presentation.navigation.navigateToTopLevelSafely
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private const val HOME_CAT_ALL = 0
private const val HOME_CAT_MUSIC = 1
private const val HOME_CAT_MOVIES = 2
private const val HOME_CAT_NEWS = 3

/**
 * Wave 3-in-1 Home screen matching Slide 12:
 * Top bar with Wave ripples mark + wordmark + search + profile avatar, dynamic time greeting,
 * category chips (All / Music / Movies / News), local AI "For you" shelf (FR-18),
 * "Continue watching" resume carousel (FR-12), and fast <=3-tap entry into all three modules.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaveHomeScreen(
    model: MeloModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
) {
    val context = LocalContext.current
    val movieRepo = remember(context) { WaveMovieRepository.get(context) }
    val newsRepo = remember(context) { WaveNewsRepository.get(context) }
    val scope = rememberCoroutineScope()

    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val movies by movieRepo.movies.collectAsStateWithLifecycle()
    val movieProgress by movieRepo.progress.collectAsStateWithLifecycle()
    val movieDownloads by movieRepo.downloads.collectAsStateWithLifecycle()
    val moviesRefreshing by movieRepo.refreshing.collectAsStateWithLifecycle()

    val newsFeed by newsRepo.feed.collectAsStateWithLifecycle()
    val savedNews by newsRepo.savedArticles.collectAsStateWithLifecycle()
    val readHistory by newsRepo.readHistory.collectAsStateWithLifecycle()
    val newsRefreshing by newsRepo.refreshing.collectAsStateWithLifecycle()
    val newsUpdatedMs by newsRepo.lastUpdatedMs.collectAsStateWithLifecycle()

    val listeningHistory by model.listeningHistory.entries.collectAsStateWithLifecycle()
    val libraryUi by model.library.collectAsStateWithLifecycle()

    var selectedCategory by rememberSaveable { mutableIntStateOf(HOME_CAT_ALL) }

    LaunchedEffect(online) {
        withContext(Dispatchers.IO) {
            model.listeningHistory.load()
        }
        movieRepo.ensureLoaded()
        newsRepo.ensureLoaded()
        if (online) {
            launch { movieRepo.refresh(force = false) }
            launch { newsRepo.refresh(NewsTopic.ALL, force = false) }
        }
    }

    val greetingRes = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.wave_greeting_morning
            in 12..17 -> R.string.wave_greeting_afternoon
            else -> R.string.wave_greeting_evening
        }
    }

    val continueWatching = remember(movies, movieProgress) {
        val byId = movies.associateBy { it.id }
        movieProgress.values
            .filter { it.isResumable }
            .sortedByDescending { it.updatedAtMs }
            .mapNotNull { p -> byId[p.movieId]?.let { it to p } }
    }

    val forYouItems = remember(
        movies, movieProgress, newsFeed, readHistory, listeningHistory, libraryUi, selectedCategory
    ) {
        val all = WaveRecommendationEngine.buildForYou(
            movies = movies,
            movieProgress = movieProgress,
            articles = newsFeed,
            readHistory = readHistory,
            listeningHistory = listeningHistory,
            libraryTracks = libraryUi.tracks + libraryUi.items,
            maxItems = 9,
        )
        when (selectedCategory) {
            HOME_CAT_MUSIC -> all.filterIsInstance<WaveForYouItem.MusicPick>()
            HOME_CAT_MOVIES -> all.filterIsInstance<WaveForYouItem.MoviePick>()
            HOME_CAT_NEWS -> all.filterIsInstance<WaveForYouItem.ArticlePick>()
            else -> all
        }
    }

    val savedIds = remember(savedNews) { savedNews.map { it.id }.toSet() }
    val recentTracks = remember(listeningHistory) {
        listeningHistory.map { it.track }.distinctBy { it.id }.take(8)
    }

    val isRefreshing = moviesRefreshing || newsRefreshing
    val bottomSpace = paddingValues.calculateBottomPadding() + MiniPlayerHeight + MeloLayout.Space6
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // Slide 12 Top Bar: Wave mark + wordmark left; Search + Avatar right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                MeloMark(
                    refreshing = isRefreshing,
                    pullFraction = { 0f },
                    animate = true,
                    height = 30.dp,
                    contentDescription = stringResource(R.string.app_name),
                )
                MeloWordmark()
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { navController.navigateSafely(Screen.UnifiedSearch.route) },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.wave_search_placeholder),
                    tint = colors.onSurface,
                )
            }
            Surface(
                shape = CircleShape,
                color = colors.primary,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { navController.navigateToTopLevelSafely(Screen.Profile.route) },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = stringResource(R.string.nav_bar_wave_profile),
                        tint = colors.onPrimary,
                        modifier = Modifier.size(MeloLayout.IconMedium),
                    )
                }
            }
        }

        WaveOfflineBanner(online = online, lastUpdatedMs = newsUpdatedMs)

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch {
                    launch { movieRepo.refresh(force = true) }
                    launch { newsRepo.refresh(NewsTopic.ALL, force = true) }
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomSpace),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            ) {
                item(key = "greeting") {
                    Column(
                        modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
                        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
                    ) {
                        Text(
                            text = stringResource(greetingRes),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.wave_home_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                item(key = "category_chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                    ) {
                        item {
                            WaveFilterChip(
                                label = stringResource(R.string.wave_cat_all),
                                selected = selectedCategory == HOME_CAT_ALL,
                                onClick = { selectedCategory = HOME_CAT_ALL },
                            )
                        }
                        item {
                            WaveFilterChip(
                                label = stringResource(R.string.wave_cat_music),
                                selected = selectedCategory == HOME_CAT_MUSIC,
                                onClick = { selectedCategory = HOME_CAT_MUSIC },
                                icon = Icons.Rounded.MusicNote,
                            )
                        }
                        item {
                            WaveFilterChip(
                                label = stringResource(R.string.wave_cat_movies),
                                selected = selectedCategory == HOME_CAT_MOVIES,
                                onClick = { selectedCategory = HOME_CAT_MOVIES },
                                icon = Icons.Rounded.Movie,
                            )
                        }
                        item {
                            WaveFilterChip(
                                label = stringResource(R.string.wave_cat_news),
                                selected = selectedCategory == HOME_CAT_NEWS,
                                onClick = { selectedCategory = HOME_CAT_NEWS },
                                icon = Icons.Rounded.Newspaper,
                            )
                        }
                    }
                }

                // "Dành cho bạn" (FR-18) — controlled by Profile AI toggle
                if (settings.aiRecommendationsEnabled && forYouItems.isNotEmpty()) {
                    item(key = "for_you_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_section_for_you),
                            badgeText = stringResource(R.string.wave_badge_ai_pick),
                            actionText = stringResource(R.string.wave_see_all),
                            onActionClick = {
                                when (selectedCategory) {
                                    HOME_CAT_MUSIC -> navController.navigateToTopLevelSafely(Screen.Music.route)
                                    HOME_CAT_MOVIES -> navController.navigateToTopLevelSafely(Screen.Movies.route)
                                    HOME_CAT_NEWS -> navController.navigateToTopLevelSafely(Screen.News.route)
                                    else -> navController.navigateSafely(Screen.UnifiedSearch.route)
                                }
                            },
                        )
                    }
                    item(key = "for_you_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            items(forYouItems, key = { it.stableKey }) { pick ->
                                WaveForYouCard(
                                    item = pick,
                                    onClick = {
                                        when (pick) {
                                            is WaveForYouItem.MoviePick ->
                                                navController.navigateSafely(Screen.MovieDetail.createRoute(pick.movie.id))
                                            is WaveForYouItem.ArticlePick ->
                                                navController.navigateSafely(Screen.ArticleDetail.createRoute(pick.article.id))
                                            is WaveForYouItem.MusicPick ->
                                                navController.openMusic(model.ui, pick.track)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                // "Tiếp tục xem" (Movies resume carousel)
                if (continueWatching.isNotEmpty() && (selectedCategory == HOME_CAT_ALL || selectedCategory == HOME_CAT_MOVIES)) {
                    item(key = "continue_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_section_continue_watching),
                            actionText = stringResource(R.string.wave_see_all),
                            onActionClick = { navController.navigateToTopLevelSafely(Screen.Movies.route) },
                        )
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

                // Recently played music shelf
                if (recentTracks.isNotEmpty() && (selectedCategory == HOME_CAT_ALL || selectedCategory == HOME_CAT_MUSIC)) {
                    item(key = "recent_music_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_continue_music),
                            actionText = stringResource(R.string.wave_see_all),
                            onActionClick = { navController.navigateToTopLevelSafely(Screen.Music.route) },
                        )
                    }
                    item(key = "recent_music_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            items(recentTracks, key = { it.id }) { track ->
                                Surface(
                                    shape = MeloLayout.CardShape,
                                    color = colors.surface,
                                    modifier = Modifier
                                        .width(148.dp)
                                        .clip(MeloLayout.CardShape)
                                        .clickable { navController.openMusic(model.ui, track) },
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .background(colors.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!track.imageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = track.imageUrl,
                                                    contentDescription = track.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Rounded.MusicNote,
                                                    contentDescription = null,
                                                    tint = colors.onPrimaryContainer,
                                                    modifier = Modifier.size(MeloLayout.IconLarge),
                                                )
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = colors.primary.copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(MeloLayout.Space2)
                                                    .size(32.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        tint = colors.onPrimary,
                                                        modifier = Modifier.size(MeloLayout.IconMedium),
                                                    )
                                                }
                                            }
                                        }
                                        Column(modifier = Modifier.padding(MeloLayout.Space2)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = track.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Featured Open Movies quick shelf
                if (movies.isNotEmpty() && (selectedCategory == HOME_CAT_ALL || selectedCategory == HOME_CAT_MOVIES)) {
                    item(key = "movies_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_section_featured_movies),
                            actionText = stringResource(R.string.wave_see_all),
                            onActionClick = { navController.navigateToTopLevelSafely(Screen.Movies.route) },
                        )
                    }
                    item(key = "movies_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            items(movies.take(8), key = { it.id }) { movie ->
                                MovieGridCard(
                                    movie = movie,
                                    isOfflineReady = movieDownloads[movie.id]?.status == MovieDownloadStatus.COMPLETED,
                                    onClick = { navController.navigateSafely(Screen.MovieDetail.createRoute(movie.id)) },
                                    modifier = Modifier.width(168.dp),
                                )
                            }
                        }
                    }
                }

                // Top News quick list
                val homeNews = newsFeed.take(5)
                if (homeNews.isNotEmpty() && (selectedCategory == HOME_CAT_ALL || selectedCategory == HOME_CAT_NEWS)) {
                    item(key = "news_header") {
                        WaveSectionHeader(
                            title = stringResource(R.string.wave_section_top_news),
                            actionText = stringResource(R.string.wave_see_all),
                            onActionClick = { navController.navigateToTopLevelSafely(Screen.News.route) },
                        )
                    }
                    items(homeNews, key = { "home_news_${it.id}" }) { article ->
                        WaveNewsCard(
                            article = article,
                            isSaved = article.id in savedIds,
                            onClick = { navController.navigateSafely(Screen.ArticleDetail.createRoute(article.id)) },
                            onToggleSave = { newsRepo.toggleSave(article) },
                            modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveForYouCard(
    item: WaveForYouItem,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fallbackBrush = when (item) {
        is WaveForYouItem.MusicPick -> Brush.linearGradient(listOf(colors.primary, colors.tertiary))
        is WaveForYouItem.MoviePick -> Brush.linearGradient(listOf(colors.secondary, colors.primary))
        is WaveForYouItem.ArticlePick -> Brush.linearGradient(listOf(colors.tertiary, colors.secondary))
    }
    val typeLabel = when (item) {
        is WaveForYouItem.MusicPick -> stringResource(R.string.wave_cat_music)
        is WaveForYouItem.MoviePick -> stringResource(R.string.wave_cat_movies)
        is WaveForYouItem.ArticlePick -> stringResource(R.string.wave_cat_news)
    }
    val reasonLabel = when (item.reason) {
        WavePickReason.MOVIE_GENRE -> stringResource(R.string.wave_rec_from_movies, item.reasonArg)
        WavePickReason.NEWS_TOPIC -> stringResource(R.string.wave_rec_from_news, newsTopicLabel(NewsTopic.fromKey(item.reasonArg)))
        WavePickReason.MUSIC_RECENT -> stringResource(R.string.wave_rec_from_music)
        WavePickReason.CURATED -> stringResource(R.string.wave_rec_curated)
    }

    Surface(
        shape = MeloLayout.CardShape,
        color = colors.surface,
        modifier = Modifier
            .width(156.dp)
            .clip(MeloLayout.CardShape)
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(fallbackBrush),
            ) {
                if (!item.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.6f to Color.Black.copy(alpha = 0.2f),
                                1f to Color.Black.copy(alpha = 0.7f),
                            )
                        )
                )
                Surface(
                    shape = MeloLayout.PillShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.TopStart).padding(MeloLayout.Space2),
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(MeloLayout.Space3),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = reasonLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
