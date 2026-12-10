/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.wave

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.ui.theme.MeloLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persistent offline communication banner (Wave UX Principle #5).
 * Displays "You are offline" / "Đang offline" with optional last-updated timestamp.
 */
@Composable
fun WaveOfflineBanner(
    online: Boolean,
    lastUpdatedMs: Long? = null,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = !online,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(
            shape = MeloLayout.CardShape,
            color = colors.secondaryContainer,
            border = BorderStroke(MeloLayout.Hairline, colors.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space1),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(MeloLayout.IconMedium),
                )
                Text(
                    text = stringResource(R.string.wave_offline_banner),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val timestamp = lastUpdatedMs?.takeIf { it > 0L }?.let(::formatWaveClockTime)
                if (timestamp != null) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.wave_offline_updated_at, timestamp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSecondaryContainer,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Consistent Teal/Mint AI attribution pill ("Tạo bởi AI" / "AI gợi ý" / "Khớp: ...").
 */
@Composable
fun WaveAiBadge(
    text: String,
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer,
) {
    Surface(
        shape = MeloLayout.PillShape,
        color = containerColor,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
        ) {
            if (showIcon) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(MeloLayout.IconSmall),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Unified Wave section header used across Home, Movies, News, and Search.
 */
@Composable
fun WaveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(Modifier.width(MeloLayout.Space2))
            WaveAiBadge(text = badgeText)
        }
        Spacer(Modifier.weight(1f))
        if (!actionText.isNullOrBlank() && onActionClick != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = MeloLayout.ControlSize)
                    .clip(MeloLayout.PillShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = MeloLayout.Space2),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/**
 * Ergonomic >=48dp Wave pill chip with Navy/Teal selected fill and subtle unselected border.
 */
@Composable
fun WaveFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    val background = if (selected) colors.primary else colors.surface
    val content = if (selected) colors.onPrimary else colors.onSurface
    val border = if (selected) null else BorderStroke(MeloLayout.Hairline, colors.outlineVariant)

    Surface(
        shape = MeloLayout.PillShape,
        color = background,
        border = border,
        modifier = modifier
            .defaultMinSize(minHeight = MeloLayout.ControlSize)
            .clip(MeloLayout.PillShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space1),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(MeloLayout.IconSmall),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

fun formatWaveClockTime(epochMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))

fun formatWaveDuration(durationSec: Int): String {
    val clamped = durationSec.coerceAtLeast(0)
    val hours = clamped / 3600
    val minutes = (clamped % 3600) / 60
    val seconds = clamped % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatWaveBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
