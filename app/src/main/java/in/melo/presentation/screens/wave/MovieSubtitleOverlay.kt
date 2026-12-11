/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens.wave

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.wave.whisper.ActiveSubtitleCue
import `in`.melo.data.wave.whisper.MovieSubtitleMode
import `in`.melo.ui.theme.MeloLayout

@Composable
internal fun subtitleModeLabel(mode: MovieSubtitleMode): String = stringResource(
    when (mode) {
        MovieSubtitleMode.OFF -> R.string.wave_subtitle_mode_off
        MovieSubtitleMode.ORIGINAL -> R.string.wave_subtitle_mode_original
        MovieSubtitleMode.VIETNAMESE -> R.string.wave_subtitle_mode_vi
        MovieSubtitleMode.BILINGUAL -> R.string.wave_subtitle_mode_bilingual
    }
)

@Composable
internal fun MovieSubtitleOverlay(
    cue: ActiveSubtitleCue?,
    isGenerating: Boolean,
    errorMessage: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MeloLayout.PageGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
    ) {
        AnimatedVisibility(
            visible = isGenerating && cue == null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                shape = MeloLayout.PillShape,
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.tertiary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.wave_whisper_subtitles_generating),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank() && cue == null && !isGenerating) {
            Surface(
                shape = MeloLayout.PillShape,
                color = Color.Black.copy(alpha = 0.75f),
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.errorContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space2),
                )
            }
        }

        AnimatedVisibility(
            visible = cue != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            cue?.let { active ->
                Surface(
                    shape = MeloLayout.ArtworkShape,
                    color = Color.Black.copy(alpha = 0.76f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space2),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
                    ) {
                        Text(
                            text = active.primaryLine,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        if (!active.secondaryLine.isNullOrBlank()) {
                            Text(
                                text = active.secondaryLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MovieSubtitleModeSheet(
    currentMode: MovieSubtitleMode,
    onSelect: (MovieSubtitleMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.tertiary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.wave_whisper_subtitles_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.wave_whisper_subtitles_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(MeloLayout.Space1))
            Surface(
                shape = MeloLayout.PanelShape,
                color = colors.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    MovieSubtitleMode.entries.forEachIndexed { idx, mode ->
                        if (idx > 0) {
                            HorizontalDivider(color = colors.outlineVariant, thickness = MeloLayout.Hairline)
                        }
                        val selected = mode == currentMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(mode)
                                    onDismiss()
                                }
                                .padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = subtitleModeLabel(mode),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.primary else colors.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Spacer(Modifier.width(MeloLayout.Space2))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(MeloLayout.Space4))
        }
    }
}
