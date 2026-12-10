/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens.wave

import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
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
import `in`.melo.data.wave.news.NewsTopic
import `in`.melo.data.wave.news.SummaryState
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveAiBadge
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.formatWaveClockTime
import `in`.melo.ui.theme.MeloLayout
import java.util.Locale

@Composable
fun ArticleDetailScreen(
    model: MeloModel,
    navController: NavHostController,
    articleId: String,
) {
    val context = LocalContext.current
    val repo = remember(context) { WaveNewsRepository.get(context) }
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val savedArticles by repo.savedArticles.collectAsStateWithLifecycle()

    val article = remember(articleId) { repo.findArticle(articleId) }
    if (article == null) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            OutlinedButton(onClick = { navController.popBackStack() }) {
                Text(stringResource(R.string.wave_back))
            }
        }
        return
    }

    val isSaved = remember(savedArticles, article.id) { savedArticles.any { it.id == article.id } }
    var summaryState by remember(article.id, settings.aiNewsSummaryEnabled) {
        mutableStateOf<SummaryState>(
            if (settings.aiNewsSummaryEnabled) SummaryState.Loading else SummaryState.Disabled
        )
    }

    LaunchedEffect(article.id) {
        repo.recordRead(article)
    }

    LaunchedEffect(article.id, settings.aiNewsSummaryEnabled, settings.language, online) {
        if (!settings.aiNewsSummaryEnabled) {
            summaryState = SummaryState.Disabled
            return@LaunchedEffect
        }
        summaryState = SummaryState.Loading
        val lang = `in`.melo.utils.AppLocales.effectiveLocale(context).language.ifBlank { "vi" }
        summaryState = repo.getOrCreateSummary(article, aiEnabled = true, lang = lang)
    }

    val colors = MaterialTheme.colorScheme
    val topicLabel = newsTopicLabel(NewsTopic.fromKey(article.topic))
    val offlineUnavailableText = stringResource(R.string.wave_news_offline_unavailable)

    fun openOriginalArticle() {
        if (!online) {
            model.showMessage(offlineUnavailableText)
            return
        }
        val uri = Uri.parse(article.link)
        val toolbarColor = colors.primary.toArgb()
        val launched = runCatching {
            val customTabs = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(
                    CustomTabColorSchemeParams.Builder()
                        .setToolbarColor(toolbarColor)
                        .build()
                )
                .setShowTitle(true)
                .build()
            customTabs.launchUrl(context, uri)
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }
    }

    fun shareArticle() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, article.title)
            putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.link}")
        }
        runCatching { context.startActivity(Intent.createChooser(intent, article.title)) }
    }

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
                text = article.sourceName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { repo.toggleSave(article) },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = stringResource(
                        if (isSaved) R.string.wave_news_saved_offline else R.string.wave_news_save_offline
                    ),
                    tint = if (isSaved) colors.tertiary else colors.onSurface,
                )
            }
            IconButton(
                onClick = ::shareArticle,
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.wave_news_share),
                    tint = colors.onSurface,
                )
            }
        }

        WaveOfflineBanner(online = online)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = MeloLayout.PageGutter,
                end = MeloLayout.PageGutter,
                top = MeloLayout.Space2,
                bottom = MiniPlayerHeight + MeloLayout.Space8,
            ),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space4),
        ) {
            item(key = "headline") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                        Surface(shape = MeloLayout.PillShape, color = colors.secondaryContainer) {
                            Text(
                                text = topicLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space1),
                            )
                        }
                        if (article.publishedAtMs > 0L) {
                            Text(
                                text = formatWaveClockTime(article.publishedAtMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    }
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                    )
                }
            }

            if (!article.imageUrl.isNullOrBlank()) {
                item(key = "hero_image") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(MeloLayout.PanelShape)
                            .background(colors.surfaceVariant),
                    ) {
                        AsyncImage(
                            model = article.imageUrl,
                            contentDescription = article.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            if (summaryState != SummaryState.Disabled) {
                item(key = "ai_summary") {
                    Surface(
                        shape = MeloLayout.PanelShape,
                        color = colors.surfaceVariant,
                        border = BorderStroke(1.dp, colors.tertiary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(MeloLayout.Space4),
                            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                            ) {
                                Text(
                                    text = stringResource(R.string.wave_ai_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                val badgeText = when (val st = summaryState) {
                                    is SummaryState.Ready -> stringResource(
                                        if (st.summary.aiGenerated) R.string.wave_ai_generated_label
                                        else R.string.wave_ai_fallback_label
                                    )
                                    else -> stringResource(R.string.wave_ai_generated_label)
                                }
                                WaveAiBadge(text = badgeText)
                            }

                            when (val st = summaryState) {
                                SummaryState.Loading -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(MeloLayout.IconMedium),
                                            strokeWidth = 2.dp,
                                            color = colors.tertiary,
                                        )
                                        Text(
                                            text = stringResource(R.string.wave_ai_loading),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                                is SummaryState.Ready -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                                        st.summary.bullets.forEach { bullet ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                                                verticalAlignment = Alignment.Top,
                                            ) {
                                                Text(
                                                    text = "•",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.tertiary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = bullet,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                                SummaryState.Disabled -> Unit
                            }
                        }
                    }
                }
            }

            item(key = "excerpt") {
                Surface(
                    shape = MeloLayout.PanelShape,
                    color = colors.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = article.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface,
                        modifier = Modifier.padding(MeloLayout.Space4),
                    )
                }
            }

            item(key = "open_original") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Button(
                        onClick = ::openOriginalArticle,
                        shape = MeloLayout.PillShape,
                        modifier = Modifier.fillMaxWidth().height(MeloLayout.ButtonLarge),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        Spacer(Modifier.width(MeloLayout.Space2))
                        Text(
                            text = stringResource(R.string.wave_news_open_original),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    OutlinedButton(
                        onClick = { repo.toggleSave(article) },
                        shape = MeloLayout.PillShape,
                        modifier = Modifier.fillMaxWidth().height(MeloLayout.ButtonMedium),
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(MeloLayout.Space2))
                        Text(
                            text = stringResource(
                                if (isSaved) R.string.wave_news_saved_offline else R.string.wave_news_save_offline
                            ),
                        )
                    }
                }
            }
        }
    }
}
