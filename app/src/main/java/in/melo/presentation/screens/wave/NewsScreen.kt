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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import `in`.melo.data.wave.news.NewsSourceDirectory
import `in`.melo.data.wave.news.NewsTopic
import `in`.melo.data.wave.news.WaveArticle
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.formatWaveClockTime
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.launch

private const val SOURCE_ALL = "all"

@Composable
internal fun newsTopicLabel(topic: NewsTopic): String = stringResource(
    when (topic) {
        NewsTopic.ALL -> R.string.wave_news_topic_all
        NewsTopic.GENERAL -> R.string.wave_news_topic_general
        NewsTopic.TECH -> R.string.wave_news_topic_tech
        NewsTopic.ENTERTAINMENT -> R.string.wave_news_topic_entertainment
        NewsTopic.SPORTS -> R.string.wave_news_topic_sports
        NewsTopic.BUSINESS -> R.string.wave_news_topic_business
        NewsTopic.SCIENCE -> R.string.wave_news_topic_science
        NewsTopic.SAVED -> R.string.wave_news_topic_saved
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(
    model: MeloModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
) {
    val context = LocalContext.current
    val repo = remember(context) { WaveNewsRepository.get(context) }
    val feed by repo.feed.collectAsStateWithLifecycle()
    val saved by repo.savedArticles.collectAsStateWithLifecycle()
    val refreshing by repo.refreshing.collectAsStateWithLifecycle()
    val lastUpdatedMs by repo.lastUpdatedMs.collectAsStateWithLifecycle()
    val customSources by repo.customSources.collectAsStateWithLifecycle()
    val disabledDefaultSources by repo.disabledDefaultSources.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var selectedTopicKey by rememberSaveable { mutableStateOf(NewsTopic.ALL.apiKey) }
    var selectedSource by rememberSaveable { mutableStateOf(SOURCE_ALL) }
    var showSourcesSheet by remember { mutableStateOf(false) }
    val selectedTopic = remember(selectedTopicKey) {
        NewsTopic.entries.firstOrNull { it.apiKey == selectedTopicKey } ?: NewsTopic.ALL
    }

    val activeSources = remember(customSources, disabledDefaultSources) {
        buildList {
            add(SOURCE_ALL to "")
            NewsSourceDirectory.defaultOutlets
                .filterNot { it.id in disabledDefaultSources }
                .forEach { add(it.id to it.name) }
            customSources
                .filter { it.enabled }
                .forEach { add(it.id to it.name) }
        }
    }

    LaunchedEffect(activeSources, selectedSource) {
        if (selectedSource != SOURCE_ALL && activeSources.none { it.first == selectedSource }) {
            selectedSource = SOURCE_ALL
        }
    }

    LaunchedEffect(online, selectedTopic) {
        repo.ensureLoaded()
        if (selectedTopic != NewsTopic.SAVED) {
            repo.refresh(selectedTopic, force = false)
        }
    }

    val savedIds = remember(saved) { saved.map { it.id }.toSet() }
    val visibleArticles = remember(feed, saved, selectedTopic, selectedSource) {
        val base = when (selectedTopic) {
            NewsTopic.SAVED -> saved
            NewsTopic.ALL -> feed
            else -> feed.filter { it.topic == selectedTopic.apiKey }
        }
        if (selectedSource == SOURCE_ALL) base else base.filter { it.sourceId == selectedSource }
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
                text = stringResource(R.string.wave_news_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { showSourcesSheet = true },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.wave_news_sources_manage_cd),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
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

        LazyRow(
            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space1),
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            items(NewsTopic.entries, key = { it.apiKey }) { topic ->
                WaveFilterChip(
                    label = newsTopicLabel(topic),
                    selected = selectedTopic == topic,
                    onClick = {
                        selectedTopicKey = topic.apiKey
                        if (topic != NewsTopic.SAVED && online) {
                            scope.launch { repo.refresh(topic, force = false) }
                        }
                    },
                    icon = if (topic == NewsTopic.SAVED) Icons.Rounded.Bookmark else null,
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space1),
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            items(activeSources, key = { it.first }) { (id, name) ->
                val label = if (id == SOURCE_ALL) stringResource(R.string.wave_news_source_all) else name
                val isSelected = selectedSource == id
                Surface(
                    shape = MeloLayout.PillShape,
                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(MeloLayout.PillShape)
                        .clickable { selectedSource = id },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space2),
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    repo.refresh(if (selectedTopic == NewsTopic.SAVED) NewsTopic.ALL else selectedTopic, force = true)
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = MeloLayout.PageGutter,
                    end = MeloLayout.PageGutter,
                    top = MeloLayout.Space2,
                    bottom = bottomSpace,
                ),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            ) {
                if (visibleArticles.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            shape = MeloLayout.PanelShape,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(
                                    if (selectedTopic == NewsTopic.SAVED) R.string.wave_news_empty_saved
                                    else R.string.wave_news_empty_feed
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(MeloLayout.Space5),
                            )
                        }
                    }
                } else {
                    items(visibleArticles, key = { it.id }) { article ->
                        WaveNewsCard(
                            article = article,
                            isSaved = article.id in savedIds,
                            onClick = { navController.navigateSafely(Screen.ArticleDetail.createRoute(article.id)) },
                            onToggleSave = { repo.toggleSave(article) },
                        )
                    }
                }
            }
        }
    }

    if (showSourcesSheet) {
        NewsSourcesSheet(
            repo = repo,
            customSources = customSources,
            disabledDefaultSources = disabledDefaultSources,
            onDismiss = { showSourcesSheet = false },
            onSourcesChanged = {
                scope.launch {
                    repo.refresh(if (selectedTopic == NewsTopic.SAVED) NewsTopic.ALL else selectedTopic, force = true)
                }
            },
        )
    }
}

@Composable
internal fun WaveNewsCard(
    article: WaveArticle,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val topicLabel = newsTopicLabel(NewsTopic.fromKey(article.topic))
    Surface(
        shape = MeloLayout.CardShape,
        color = colors.surface,
        modifier = modifier
            .fillMaxWidth()
            .clip(MeloLayout.CardShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MeloLayout.Space3),
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                ) {
                    Text(
                        text = "${article.sourceName} · $topicLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (article.publishedAtMs > 0L) {
                        Text(
                            text = formatWaveClockTime(article.publishedAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (article.description.isNotBlank() && article.description != article.title) {
                    Text(
                        text = article.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(MeloLayout.ArtworkShape)
                            .background(colors.surfaceVariant),
                    ) {
                        AsyncImage(
                            model = article.imageUrl,
                            contentDescription = article.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(MeloLayout.Space1))
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.size(MeloLayout.ControlSize),
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = stringResource(
                            if (isSaved) R.string.wave_news_saved_offline else R.string.wave_news_save_offline
                        ),
                        tint = if (isSaved) colors.tertiary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
