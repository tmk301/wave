/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import `in`.melo.data.AppIcon
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.theme.LocalMeloDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

// Wave's concentric ripples geometry: 1 solid center dot + 3 uniform concentric rings.
private const val DotRadius = 0.165f
private val RingCenters = floatArrayOf(0.3975f, 0.6675f, 0.9375f)
private const val RingStrokeRatio = 0.125f
private const val RippleSeconds = 1.05f

/**
 * Wave's concentric-ripples mark, coloured like the icon on the home screen. It doubles as the
 * pull-to-refresh indicator: the ripples breathe outward as you pull, pulse sequentially from the
 * centre while a refresh runs, and settle back to rest with a soft gleam.
 */
@Composable
fun MeloMark(
    refreshing: Boolean,
    pullFraction: () -> Float,
    animate: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val icon by remember(context) { AppIcon.live(context) }.collectAsState()
    val dark = LocalMeloDarkTheme.current
    val (top, bottom) = (icon ?: AppIcon.Default).let { if (dark) it.markDark else it.markLight }
    val reduced = LocalReducedMotion.current || !animate

    val clock = remember { mutableFloatStateOf(0f) }
    var pulsing by remember { mutableStateOf(false) }
    val released = remember { floatArrayOf(1f, 1f, 1f, 1f) }
    val settle = remember { Animatable(1f) }
    val gleam = remember { Animatable(-1f) }

    LaunchedEffect(refreshing, reduced) {
        if (reduced) {
            pulsing = false
            settle.snapTo(1f)
        } else if (refreshing) {
            settle.snapTo(1f)
            pulsing = true
            val start = withFrameNanos { it }
            while (true) {
                clock.floatValue = (withFrameNanos { it } - start) / 1_000_000_000f
            }
        } else if (pulsing) {
            for (i in 0..3) released[i] = rippleScale(clock.floatValue, i)
            pulsing = false
            settle.snapTo(0f)
            launch {
                gleam.snapTo(0f)
                gleam.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
                gleam.snapTo(-1f)
            }
            settle.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 260f))
        }
    }
    // One gleam whenever the mark comes into view.
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        delay(280)
        gleam.snapTo(0f)
        gleam.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        gleam.snapTo(-1f)
    }

    val semantics = if (contentDescription != null) {
        Modifier.clearAndSetSemantics { this.contentDescription = contentDescription; heading() }
    } else {
        Modifier.clearAndSetSemantics {}
    }
    Canvas(
        modifier
            .height(height)
            .aspectRatio(1f)
            .then(semantics),
    ) {
        val diameter = min(size.width, size.height)
        val radius = diameter * 0.45f
        val center = Offset(size.width / 2f, size.height / 2f)
        val pull = if (reduced || pulsing) 0f else pullFraction().coerceIn(0f, 1f)

        fun scaleFor(index: Int): Float = when {
            reduced -> 1f
            pulsing -> rippleScale(clock.floatValue, index)
            settle.isRunning -> lerp(released[index], 1f, settle.value)
            else -> 1f + 0.08f * ((pull * 1.4f) - index * 0.14f).coerceIn(0f, 1f)
        }

        val sweep = when {
            gleam.value >= 0f -> gleam.value
            pulsing -> (clock.floatValue / 1.4f) % 1f
            pull > 0f -> pull
            else -> -1f
        }
        val alpha = if (reduced && refreshing) 0.6f else 1f
        val fill = Brush.verticalGradient(
            listOf(top.copy(alpha = alpha), bottom.copy(alpha = alpha)),
            startY = center.y - radius,
            endY = center.y + radius,
        )
        val shine = if (sweep in 0f..1f) {
            val x = lerp(-0.45f, 1.45f, sweep) * size.width
            Brush.linearGradient(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = if (dark) 0.62f else 0.4f),
                1f to Color.Transparent,
                start = Offset(x - diameter * 0.24f, center.y + radius),
                end = Offset(x + diameter * 0.24f, center.y - radius),
            )
        } else null

        val dotR = radius * DotRadius * scaleFor(0)
        drawCircle(brush = fill, radius = dotR, center = center)
        if (shine != null) drawCircle(brush = shine, radius = dotR, center = center)

        val strokeWidth = radius * RingStrokeRatio
        for (i in RingCenters.indices) {
            val ringR = radius * RingCenters[i] * scaleFor(i + 1)
            val stroke = Stroke(width = strokeWidth)
            drawCircle(brush = fill, radius = ringR, center = center, style = stroke)
            if (shine != null) drawCircle(brush = shine, radius = ringR, center = center, style = stroke)
        }
    }
}

/** Outward ripple pulse while refreshing, staggered from the center dot to the outer ring. */
private fun rippleScale(seconds: Float, ringIndex: Int): Float {
    val phase = -ringIndex * 0.55f
    val wave = 0.5f + 0.5f * sin(2f * PI.toFloat() * seconds / RippleSeconds + phase)
    val envelope = min(1f, seconds / 0.3f)
    return 1f + (wave - 0.5f) * 0.14f * envelope
}
