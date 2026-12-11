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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.wave.WaveSearchHistoryStore
import `in`.melo.data.wave.movies.MovieDownloadStatus
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.data.wave.news.WaveNewsRepository
import `in`.melo.data.wave.whisper.MovieSubtitleMode
import `in`.melo.playback.AudioCache
import `in`.melo.playback.DownloadCenter
import `in`.melo.presentation.components.MeloMark
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.components.wave.formatWaveBytes
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.utils.AppLocales
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Profile · AI & Privacy screen matching Slide 12 right mockup (FR-04, FR-16, FR-18, FR-19).
 */
@OptIn(UnstableApi::class)
@Composable
fun ProfileScreen(
    model: MeloModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
) {
    val context = LocalContext.current
    val movieRepo = remember(context) { WaveMovieRepository.get(context) }
    val newsRepo = remember(context) { WaveNewsRepository.get(context) }
    val searchStore = remember(context) { WaveSearchHistoryStore.get(context) }

    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val discovery by model.discovery.collectAsStateWithLifecycle()
    val ytAccount by model.youTubeAccount.collectAsStateWithLifecycle()
    val movieDownloads by movieRepo.downloads.collectAsStateWithLifecycle()
    val savedArticles by newsRepo.savedArticles.collectAsStateWithLifecycle()
    val musicDownloadsBytes by DownloadCenter.storedBytes.collectAsStateWithLifecycle()

    var audioCacheBytes by remember { mutableLongStateOf(0L) }
    var showAccountOptions by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showSubtitleModeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        movieRepo.ensureLoaded()
        newsRepo.ensureLoaded()
        audioCacheBytes = withContext(Dispatchers.IO) {
            runCatching { AudioCache.usedBytes(context) }.getOrDefault(0L)
        }
    }

    val downloadedMovieCount = remember(movieDownloads) {
        movieDownloads.values.count { it.status == MovieDownloadStatus.COMPLETED }
    }
    val totalStorageBytes = remember(movieDownloads, savedArticles, musicDownloadsBytes, audioCacheBytes) {
        movieRepo.store.totalDownloadedBytes() +
            newsRepo.store.savedStorageBytes() +
            musicDownloadsBytes +
            audioCacheBytes
    }

    val connectedServices = remember(discovery.spotifyEnabled, ytAccount) {
        buildList {
            if (discovery.spotifyEnabled) add("Spotify")
            if (ytAccount != null) add("YouTube Music")
        }.joinToString(" · ")
    }

    val clearDoneMessage = stringResource(R.string.wave_clear_history_done)
    val colors = MaterialTheme.colorScheme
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
                text = stringResource(R.string.wave_profile_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { navController.navigateSafely(Screen.Settings.route) },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.wave_settings_button),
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
                bottom = bottomSpace,
            ),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space4),
        ) {
            // Wave Account Card (optional Spotify / YouTube Music connection)
            item(key = "account_card") {
                Surface(
                    shape = MeloLayout.PanelShape,
                    color = colors.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MeloLayout.PanelShape)
                        .clickable { showAccountOptions = !showAccountOptions },
                ) {
                    Column(modifier = Modifier.padding(MeloLayout.Space4)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.primaryContainer,
                                modifier = Modifier.size(MeloLayout.ButtonMedium),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    MeloMark(
                                        refreshing = false,
                                        pullFraction = { 0f },
                                        animate = false,
                                        height = 28.dp,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.wave_account_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = if (connectedServices.isNotBlank()) {
                                        stringResource(R.string.wave_account_connected_subtitle, connectedServices)
                                    } else {
                                        stringResource(R.string.wave_account_guest_subtitle)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                            )
                        }

                        if (showAccountOptions) {
                            Spacer(Modifier.height(MeloLayout.Space3))
                            Row(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                                if (!discovery.spotifyEnabled) {
                                    OutlinedButton(
                                        onClick = { navController.navigateSafely(Screen.SpotifySignIn.route) },
                                        shape = MeloLayout.PillShape,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(stringResource(R.string.wave_connect_spotify), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (ytAccount == null) {
                                    OutlinedButton(
                                        onClick = { navController.navigateSafely(Screen.GoogleSignIn.route) },
                                        shape = MeloLayout.PillShape,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(stringResource(R.string.wave_connect_youtube), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // AI & PRIVACY group matching Slide 12
            item(key = "ai_privacy_group") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Text(
                        text = stringResource(R.string.wave_section_ai_privacy),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = MeloLayout.Space1),
                    )
                    Surface(
                        shape = MeloLayout.PanelShape,
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            ProfileToggleRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = stringResource(R.string.wave_ai_recs_title),
                                subtitle = stringResource(R.string.wave_ai_recs_subtitle),
                                checked = settings.aiRecommendationsEnabled,
                                enabled = true,
                                onCheckedChange = { enabled ->
                                    model.ui.updateSettings { it.copy(aiRecommendationsEnabled = enabled) }
                                },
                            )
                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)
                            ProfileToggleRow(
                                icon = Icons.Rounded.Lyrics,
                                title = stringResource(R.string.wave_ai_lyrics_title),
                                subtitle = stringResource(R.string.wave_ai_lyrics_subtitle),
                                checked = settings.aiWhisperAutoLyrics,
                                enabled = true,
                                onCheckedChange = { enabled ->
                                    model.ui.updateSettings { it.copy(aiWhisperAutoLyrics = enabled) }
                                },
                            )
                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)
                            val activeSubtitleMode = MovieSubtitleMode.fromStorageKey(settings.aiMovieSubtitleMode)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = MeloLayout.RowMinHeight)
                                    .clickable { showSubtitleModeSheet = true }
                                    .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space3),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Subtitles,
                                    contentDescription = null,
                                    tint = colors.tertiary,
                                    modifier = Modifier.size(MeloLayout.IconDefault),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
                                ) {
                                    Text(
                                        text = stringResource(R.string.wave_ai_subtitles_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.wave_ai_subtitles_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                Surface(
                                    shape = MeloLayout.PillShape,
                                    color = if (activeSubtitleMode == MovieSubtitleMode.OFF) colors.surfaceVariant else colors.tertiaryContainer,
                                ) {
                                    Text(
                                        text = subtitleModeLabel(activeSubtitleMode),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeSubtitleMode == MovieSubtitleMode.OFF) colors.onSurfaceVariant else colors.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space1),
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)
                            ProfileToggleRow(
                                icon = Icons.Rounded.Summarize,
                                title = stringResource(R.string.wave_ai_news_title),
                                subtitle = stringResource(R.string.wave_ai_news_subtitle),
                                checked = settings.aiNewsSummaryEnabled,
                                enabled = true,
                                onCheckedChange = { enabled ->
                                    model.ui.updateSettings { it.copy(aiNewsSummaryEnabled = enabled) }
                                },
                            )
                        }
                    }
                }
            }

            // Display, Language & Offline quick controls
            item(key = "display_offline_group") {
                Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Text(
                        text = stringResource(R.string.wave_section_display_offline),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = MeloLayout.Space1),
                    )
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
                                text = stringResource(R.string.wave_theme_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                                WaveFilterChip(
                                    label = stringResource(R.string.wave_theme_light),
                                    selected = settings.themeMode == AppSettings.THEME_LIGHT,
                                    onClick = { model.ui.updateSettings { it.copy(themeMode = AppSettings.THEME_LIGHT) } },
                                )
                                WaveFilterChip(
                                    label = stringResource(R.string.wave_theme_dark),
                                    selected = settings.themeMode == AppSettings.THEME_DARK,
                                    onClick = { model.ui.updateSettings { it.copy(themeMode = AppSettings.THEME_DARK) } },
                                )
                                WaveFilterChip(
                                    label = stringResource(R.string.wave_theme_system),
                                    selected = settings.themeMode == AppSettings.THEME_SYSTEM,
                                    onClick = { model.ui.updateSettings { it.copy(themeMode = AppSettings.THEME_SYSTEM) } },
                                )
                            }

                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)

                            Text(
                                text = stringResource(R.string.settings_app_language_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                                WaveFilterChip(
                                    label = stringResource(R.string.settings_language_system),
                                    selected = settings.language == AppSettings.LANGUAGE_SYSTEM,
                                    onClick = {
                                        model.ui.updateSettings { it.copy(language = AppSettings.LANGUAGE_SYSTEM) }
                                        AppLocales.apply(context, AppSettings.LANGUAGE_SYSTEM)
                                    },
                                )
                                WaveFilterChip(
                                    label = "Tiếng Việt",
                                    selected = settings.language == "vi",
                                    onClick = {
                                        model.ui.updateSettings { it.copy(language = "vi") }
                                        AppLocales.apply(context, "vi")
                                    },
                                )
                                WaveFilterChip(
                                    label = "English",
                                    selected = settings.language == "en",
                                    onClick = {
                                        model.ui.updateSettings { it.copy(language = "en") }
                                        AppLocales.apply(context, "en")
                                    },
                                )
                            }

                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)

                            Row(
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = MeloLayout.ControlSize),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                            ) {
                                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = colors.onSurface)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.offline_mode_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.offline_mode_description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.offlineMode,
                                    onCheckedChange = { enabled ->
                                        model.ui.updateSettings { it.copy(offlineMode = enabled) }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Downloaded storage link + Clear all history destructive row (Slide 12)
            item(key = "storage_and_clear") {
                Surface(
                    shape = MeloLayout.PanelShape,
                    color = colors.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = MeloLayout.ButtonLarge)
                                .clickable { navController.navigateSafely(Screen.WaveDownloads.route) }
                                .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space3),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.onSurface)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.wave_downloads_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.wave_downloads_summary,
                                        downloadedMovieCount,
                                        savedArticles.size,
                                        formatWaveBytes(totalStorageBytes),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = MeloLayout.ButtonLarge)
                                .clickable { showClearHistoryDialog = true }
                                .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space3),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = colors.error,
                            )
                            Text(
                                text = stringResource(R.string.wave_clear_history_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.error,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSubtitleModeSheet) {
        MovieSubtitleModeSheet(
            currentMode = MovieSubtitleMode.fromStorageKey(settings.aiMovieSubtitleMode),
            onSelect = { selected ->
                model.ui.updateSettings { it.copy(aiMovieSubtitleMode = selected.storageKey) }
            },
            onDismiss = { showSubtitleModeSheet = false },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.wave_clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.wave_clear_history_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.listeningHistory.clear()
                        movieRepo.clearWatchHistory()
                        newsRepo.clearReadHistory()
                        searchStore.clear()
                        showClearHistoryDialog = false
                        model.showMessage(clearDoneMessage)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                ) {
                    Text(stringResource(R.string.wave_clear_history_confirm_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.wave_cancel))
                }
            },
        )
    }
}

@Composable
private fun ProfileToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    badge: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val contentAlpha = if (enabled) 1f else 0.55f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MeloLayout.RowMinHeight)
            .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.tertiary.copy(alpha = contentAlpha),
            modifier = Modifier.size(MeloLayout.IconDefault),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface.copy(alpha = contentAlpha),
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badge.isNullOrBlank()) {
                    Surface(shape = MeloLayout.PillShape, color = colors.surfaceVariant) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = contentAlpha),
            )
        }
        Spacer(Modifier.width(MeloLayout.Space1))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
