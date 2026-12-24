package com.gitpusher.app

import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Wavy progress indicators in the style of the newest Android (Material 3 Expressive):
 * a moving wave for the finished part, a small gap, then a flat track. Waiting (no progress given)
 * shows a wave that is cut at both ends and travels on.
 * They have the same names as the Material ones, so every screen in the app uses them.
 */

private fun ease(x: Float): Float = FastOutSlowInEasing.transform(x.coerceIn(0f, 1f))

private fun DrawScope.line(from: Offset, to: Offset, color: Color, width: Float) =
    drawLine(color, from, to, width, StrokeCap.Round)

@Composable
fun LinearProgressIndicator(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
    strokeWidth: Dp = 4.dp,
    height: Dp = 16.dp,
) {
    val transition = rememberInfiniteTransition(label = "wavy")
    val phase = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "phase")
    val travel = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1900, easing = LinearEasing)), label = "travel")
    // Progress glides to each new value instead of jumping, so a bar fed in small steps still moves continuously.
    val shown by animateFloatAsState(progress?.invoke()?.coerceIn(0f, 1f) ?: 0f, tween(700, easing = LinearOutSlowInEasing), label = "glide")
    // A fixed height: a plain Canvas has none and would collapse to a hairline.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.height(height)) {
      // Mirrored in right to left languages, so the bar fills and the wave travels from the start side.
      scale(if (rtl) -1f else 1f, 1f, Offset(size.width / 2, size.height / 2)) {
        val sw = strokeWidth.toPx().coerceAtMost(size.height * 0.5f)
        val half = sw / 2
        val cy = size.height / 2
        val amp = (size.height / 2 - half).coerceAtLeast(0f).coerceAtMost(3.dp.toPx())
        val lambda = 22.dp.toPx()
        val gap = sw * 1.6f
        val left = half
        val right = size.width - half
        fun wave(a: Float, b: Float) {
            if (b - a < 1f) return
            val path = Path()
            // The ripples run from the head back to the tail, so the head is what seems to crawl forward.
            // Short waves are flatter, and both ends settle to the middle line, so the shape never snaps.
            val grow = ((b - a) / (lambda * 1.5f)).coerceIn(0f, 1f)
            var x = a
            while (true) {
                val edge = min(1f, min(x - a, b - x) / (lambda * 0.5f))
                val y = cy + amp * grow * edge * sin(2 * PI * (x / lambda + phase.value)).toFloat()
                if (x == a) path.moveTo(x, y) else path.lineTo(x, y)
                if (x >= b) break
                x = min(x + 2f, b)
            }
            drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        fun track(a: Float, b: Float) { if (b - a >= 1f) line(Offset(a, cy), Offset(b, cy), trackColor, sw) }

        if (progress != null) {
            val end = left + shown * (right - left)
            if (end - left > 1f) wave(left, end)
            track(if (end - left > 1f) end + gap else left, right)
        } else {
            // The head runs ahead and the tail follows, so the wave stretches and shrinks as it goes.
            val head = ease(travel.value / 0.75f)
            val tail = ease((travel.value - 0.25f) / 0.75f)
            val a = left + tail * (right - left)
            val b = left + head * (right - left)
            track(left, a - gap)
            wave(a, b)
            track(b + gap, right)
        }
      }
    }
}

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
    strokeWidth: Dp = 4.dp,
) {
    val transition = rememberInfiniteTransition(label = "wavyCircle")
    val phase = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "phase")
    val spin = transition.animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "spin")
    val grow = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse), label = "grow")
    val shown by animateFloatAsState(progress?.invoke()?.coerceIn(0f, 1f) ?: 0f, tween(700, easing = LinearOutSlowInEasing), label = "glide")
    Canvas(modifier.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)) {
        val side = min(size.width, size.height)
        val sw = (strokeWidth.toPx() * if (side < 30.dp.toPx()) 0.7f else 0.9f).coerceAtMost(side * 0.22f)
        val amp = if (side < 30.dp.toPx()) sw * 0.4f else sw * 0.55f
        val r = (side - sw) / 2 - amp
        if (r <= 0f) return@Canvas
        val centre = Offset(size.width / 2, size.height / 2)
        val waves = max(3, (2 * PI * r / 9.dp.toPx()).roundToInt())
        val gapDegrees = Math.toDegrees((sw * 1.5f / r).toDouble()).toFloat()
        fun wave(start: Float, sweep: Float) {
            if (sweep < 1f) return
            val path = Path()
            val steps = max(2, (sweep / 3f).toInt())
            for (i in 0..steps) {
                val angle = Math.toRadians((start + sweep * i / steps).toDouble())
                val radius = r + amp * sin(waves * angle + 2 * PI * phase.value).toFloat()
                val p = Offset(centre.x + radius * cos(angle).toFloat(), centre.y + radius * sin(angle).toFloat())
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        fun track(start: Float, sweep: Float) {
            if (sweep < 1f) return
            drawArc(
                trackColor, start, sweep, false, Offset(centre.x - r, centre.y - r), Size(2 * r, 2 * r),
                style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
        if (progress != null) {
            val sweep = shown * 360f
            if (sweep > 1f) wave(-90f, max(0f, sweep - gapDegrees))
            track(-90f + sweep + gapDegrees, 360f - sweep - 2 * gapDegrees)
        } else {
            val sweep = 40f + 230f * ease(grow.value)
            val start = -90f + spin.value
            wave(start, sweep)
            track(start + sweep + gapDegrees, 360f - sweep - 2 * gapDegrees)
        }
    }
}
