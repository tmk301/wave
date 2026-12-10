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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.presentation.components.LocalEmbeddedTopBar
import `in`.melo.presentation.components.wave.WaveFilterChip
import `in`.melo.presentation.components.wave.WaveOfflineBanner
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.presentation.screens.AudiobooksScreen
import `in`.melo.presentation.screens.HomeScreen
import `in`.melo.presentation.screens.LibraryScreen
import `in`.melo.presentation.screens.PodcastsScreen
import `in`.melo.ui.theme.MeloLayout

private const val MUSIC_SECTION_DISCOVER = 0
private const val MUSIC_SECTION_LIBRARY = 1
private const val MUSIC_SECTION_PODCASTS = 2

/**
 * Wave's Music tab wrapping the full Melo music experience (Discover, Library/Local files, Podcasts)
 * so all existing audio playback, queue, shuffle, Equalizer, and Mini Player features stay intact.
 */
@Composable
fun MusicHubScreen(
    model: MeloModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
) {
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val hasSpokenWord = settings.podcastsEnabled || settings.audiobooksEnabled
    var activeSection by rememberSaveable { mutableIntStateOf(MUSIC_SECTION_DISCOVER) }
    val resolvedSection = if (!hasSpokenWord && activeSection == MUSIC_SECTION_PODCASTS) {
        MUSIC_SECTION_DISCOVER
    } else {
        activeSection
    }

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
                text = stringResource(R.string.nav_bar_wave_music),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { navController.navigateSafely(Screen.Search.route) },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.wave_music_search_desc),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = { navController.navigateSafely(Screen.Equalizer.route) },
                modifier = Modifier.size(MeloLayout.ControlSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.settings_category_equalizer_title),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        WaveOfflineBanner(online = online)

        LazyRow(
            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space1),
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            item {
                WaveFilterChip(
                    label = stringResource(R.string.wave_music_tab_discover),
                    selected = resolvedSection == MUSIC_SECTION_DISCOVER,
                    onClick = { activeSection = MUSIC_SECTION_DISCOVER },
                    icon = Icons.Rounded.MusicNote,
                )
            }
            item {
                WaveFilterChip(
                    label = stringResource(R.string.wave_music_tab_library),
                    selected = resolvedSection == MUSIC_SECTION_LIBRARY,
                    onClick = { activeSection = MUSIC_SECTION_LIBRARY },
                    icon = Icons.Rounded.LibraryMusic,
                )
            }
            if (hasSpokenWord) {
                item {
                    WaveFilterChip(
                        label = stringResource(
                            if (settings.podcastsEnabled) R.string.wave_music_tab_podcasts else R.string.audiobooks_title
                        ),
                        selected = resolvedSection == MUSIC_SECTION_PODCASTS,
                        onClick = { activeSection = MUSIC_SECTION_PODCASTS },
                        icon = Icons.Rounded.Headphones,
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalEmbeddedTopBar provides true) {
                when (resolvedSection) {
                    MUSIC_SECTION_LIBRARY -> LibraryScreen(model, navController, paddingValues)
                    MUSIC_SECTION_PODCASTS -> {
                        if (settings.podcastsEnabled) PodcastsScreen(model, navController, paddingValues)
                        else AudiobooksScreen(model, navController, asTab = true, tabPadding = paddingValues)
                    }
                    else -> HomeScreen(model, navController, paddingValues)
                }
            }
        }
    }
}
