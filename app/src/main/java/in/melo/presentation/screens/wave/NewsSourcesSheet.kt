/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens.wave

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.wave.news.CustomNewsSource
import `in`.melo.data.wave.news.DiscoveredFeedResult
import `in`.melo.data.wave.news.FeedDiscoveryOutcome
import `in`.melo.data.wave.news.NewsSourceDirectory
import `in`.melo.data.wave.news.NewsTopic
import `in`.melo.data.wave.news.RssXmlParser
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewsSourcesSheet(
    repo: WaveNewsRepository,
    customSources: List<CustomNewsSource>,
    disabledDefaultSources: Set<String>,
    onDismiss: () -> Unit,
    onSourcesChanged: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var urlInput by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var discoveryError by remember { mutableStateOf<String?>(null) }
    var discovered by remember { mutableStateOf<DiscoveredFeedResult?>(null) }
    var customTitleInput by remember { mutableStateOf("") }
    var selectedTopic by remember { mutableStateOf(NewsTopic.TECH) }
    var editingSource by remember { mutableStateOf<CustomNewsSource?>(null) }

    val invalidUrlMsg = stringResource(R.string.wave_news_sources_error_invalid_url)
    val noFeedMsg = stringResource(R.string.wave_news_sources_error_not_found)

    fun runDiscover() {
        val raw = urlInput.trim()
        if (raw.isBlank() || searching) return
        searching = true
        discoveryError = null
        discovered = null
        scope.launch {
            when (val outcome = repo.discoverFeed(raw)) {
                is FeedDiscoveryOutcome.Found -> {
                    discovered = outcome.feed
                    customTitleInput = outcome.feed.title
                }
                is FeedDiscoveryOutcome.NotFound -> {
                    discoveryError = if (outcome.reason == "invalid_url") invalidUrlMsg else noFeedMsg
                }
            }
            searching = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = MeloLayout.PageGutter,
                end = MeloLayout.PageGutter,
                bottom = MeloLayout.Space6,
            ),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space4),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1)) {
                    Text(
                        text = stringResource(R.string.wave_news_sources_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.wave_news_sources_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // Section 1: Add custom feed by domain or RSS/Atom/JSON URL
            item(key = "add_form") {
                Surface(
                    shape = MeloLayout.PanelShape,
                    color = colors.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(MeloLayout.Space4),
                        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                    ) {
                        Text(
                            text = if (editingSource != null) {
                                stringResource(R.string.wave_news_sources_edit_title)
                            } else {
                                stringResource(R.string.wave_news_sources_add_section)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )

                        if (editingSource == null) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = {
                                    urlInput = it
                                    discoveryError = null
                                },
                                label = { Text(stringResource(R.string.wave_news_sources_url_label)) },
                                placeholder = { Text(stringResource(R.string.wave_news_sources_url_placeholder)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Search,
                                ),
                                keyboardActions = KeyboardActions(onSearch = { runDiscover() }),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                FilledTonalButton(
                                    onClick = { runDiscover() },
                                    enabled = !searching && urlInput.isNotBlank(),
                                ) {
                                    if (searching) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(Modifier.width(MeloLayout.Space2))
                                    }
                                    Text(stringResource(R.string.wave_news_sources_discover_button))
                                }
                            }
                        }

                        if (!discoveryError.isNullOrBlank()) {
                            Text(
                                text = discoveryError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error,
                            )
                        }

                        val activePreview = discovered
                        val currentEdit = editingSource
                        if (activePreview != null || currentEdit != null) {
                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)

                            if (activePreview != null) {
                                Text(
                                    text = stringResource(
                                        R.string.wave_news_sources_discovered_summary,
                                        activePreview.format.uppercase(),
                                        activePreview.sampleCount,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = activePreview.feedUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            OutlinedTextField(
                                value = customTitleInput,
                                onValueChange = { customTitleInput = it },
                                label = { Text(stringResource(R.string.wave_news_sources_name_label)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Text(
                                text = stringResource(R.string.wave_news_sources_topic_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                                items(NewsTopic.assignableTopics, key = { it.apiKey }) { topic ->
                                    WaveFilterChip(
                                        label = newsTopicLabel(topic),
                                        selected = selectedTopic == topic,
                                        onClick = { selectedTopic = topic },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2, Alignment.End),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        discovered = null
                                        editingSource = null
                                        customTitleInput = ""
                                    },
                                ) {
                                    Text(stringResource(R.string.wave_cancel))
                                }
                                Button(
                                    enabled = customTitleInput.isNotBlank(),
                                    onClick = {
                                        val now = System.currentTimeMillis()
                                        val toSave = if (currentEdit != null) {
                                            currentEdit.copy(
                                                name = customTitleInput.trim(),
                                                topic = selectedTopic.apiKey,
                                            )
                                        } else {
                                            val preview = activePreview!!
                                            CustomNewsSource(
                                                id = "custom_${RssXmlParser.sha1Short(preview.feedUrl)}",
                                                name = customTitleInput.trim(),
                                                feedUrl = preview.feedUrl,
                                                siteUrl = preview.siteUrl,
                                                topic = selectedTopic.apiKey,
                                                enabled = true,
                                                addedAtMs = now,
                                            )
                                        }
                                        repo.upsertCustomSource(toSave)
                                        urlInput = ""
                                        discovered = null
                                        editingSource = null
                                        customTitleInput = ""
                                        onSourcesChanged()
                                    },
                                ) {
                                    Text(
                                        stringResource(
                                            if (currentEdit != null) R.string.wave_news_sources_save_changes
                                            else R.string.wave_news_sources_add_confirm
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Curated 1-tap presets
            item(key = "presets_section") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Text(
                        text = stringResource(R.string.wave_news_sources_presets_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                        items(NewsSourceDirectory.presets, key = { it.id }) { preset ->
                            val alreadyAdded = customSources.any {
                                it.feedUrl.equals(preset.feedUrl, ignoreCase = true)
                            }
                            WaveFilterChip(
                                label = preset.name,
                                selected = alreadyAdded,
                                icon = if (alreadyAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                onClick = {
                                    if (!alreadyAdded) {
                                        repo.upsertCustomSource(
                                            CustomNewsSource(
                                                id = preset.id,
                                                name = preset.name,
                                                feedUrl = preset.feedUrl,
                                                siteUrl = preset.siteUrl,
                                                topic = preset.topic.apiKey,
                                                enabled = true,
                                                addedAtMs = System.currentTimeMillis(),
                                            )
                                        )
                                        onSourcesChanged()
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Section 3: User's custom sources
            item(key = "custom_list_header") {
                Text(
                    text = stringResource(R.string.wave_news_sources_custom_section, customSources.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }

            if (customSources.isEmpty()) {
                item(key = "custom_empty") {
                    Surface(
                        shape = MeloLayout.PanelShape,
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.wave_news_sources_custom_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(MeloLayout.Space4),
                        )
                    }
                }
            } else {
                item(key = "custom_list_card") {
                    Surface(
                        shape = MeloLayout.PanelShape,
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            customSources.forEachIndexed { idx, source ->
                                if (idx > 0) {
                                    HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space3),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RssFeed,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = source.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${newsTopicLabel(NewsTopic.fromKey(source.topic))} • ${source.feedUrl}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingSource = source
                                            discovered = null
                                            customTitleInput = source.name
                                            selectedTopic = NewsTopic.fromKey(source.topic)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.wave_news_sources_edit_title),
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            repo.deleteCustomSource(source.id)
                                            if (editingSource?.id == source.id) editingSource = null
                                            onSourcesChanged()
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.wave_news_sources_delete),
                                            tint = colors.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Switch(
                                        checked = source.enabled,
                                        onCheckedChange = { checked ->
                                            repo.toggleCustomSource(source.id, checked)
                                            onSourcesChanged()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 4: Built-in default outlets toggle
            item(key = "default_sources_section") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Text(
                        text = stringResource(R.string.wave_news_sources_defaults_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Surface(
                        shape = MeloLayout.PanelShape,
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            NewsSourceDirectory.defaultOutlets.forEachIndexed { idx, outlet ->
                                if (idx > 0) {
                                    HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)
                                }
                                val enabled = outlet.id !in disabledDefaultSources
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space3),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = outlet.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.onSurface,
                                        )
                                        Text(
                                            text = outlet.domain,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { checked ->
                                            repo.setDefaultSourceEnabled(outlet.id, checked)
                                            onSourcesChanged()
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(MeloLayout.Space2))
                }
            }
        }
    }
}
