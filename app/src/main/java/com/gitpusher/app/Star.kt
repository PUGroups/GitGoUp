package com.gitpusher.app

import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Spark(
    val startX: Float, val driftX: Float, val rise: Float, val size: Float,
    val delay: Float, val spin: Float, val turn0: Float, val twinkle: Float,
)

private val unitStar: Path = Path().apply {
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) 1f else 0.45f
        val angle = -PI / 2 + i * PI / 5
        val x = (radius * cos(angle)).toFloat()
        val y = (radius * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * A burst of golden stars that spin and rise from the bottom bar each time [key] changes.
 * They live in their own window, created after the confirmation dialog, so they are drawn above it
 * and do not take touches.
 */
@Composable
fun FlyingStar(key: Int) {
    val progress = remember { Animatable(1f) }
    val sparks = remember(key) {
        val random = Random(key * 7919)
        List(46) {
            Spark(
                startX = (random.nextFloat() - 0.5f) * 0.22f, driftX = (random.nextFloat() - 0.5f) * 1.1f,
                rise = 0.45f + random.nextFloat() * 0.6f, size = 9f + random.nextFloat() * 20f,
                delay = random.nextFloat() * 0.35f, spin = (if (random.nextBoolean()) 1f else -1f) * (480f + random.nextFloat() * 900f),
                turn0 = random.nextFloat() * 360f, twinkle = 6f + random.nextFloat() * 10f,
            )
        }
    }
    LaunchedEffect(key) {
        if (key == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(2800, easing = LinearEasing))
    }
    val p = progress.value
    if (p >= 1f) return
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        }
        Canvas(Modifier.fillMaxSize()) {
            val originY = size.height - 110.dp.toPx()
            val gold = Color(0xFFFFC53D)
            val pale = Color(0xFFFFF1B8)
            sparks.forEach { s ->
                val t = ((p - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
                if (t <= 0f) return@forEach
                val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                val x = size.width / 2 + s.startX * size.width + s.driftX * eased * size.width * 0.8f
                val y = originY - s.rise * eased * size.height * 0.85f
                val fade = if (t < 0.7f) 1f else (1f - t) / 0.3f
                // Twinkles: the size and brightness pulse while it flies.
                val pulse = 0.75f + 0.25f * sin(t * s.twinkle * 2f)
                val radius = s.size.dp.toPx() * pulse * (0.6f + 0.6f * eased)
                translate(x, y) {
                    rotate(s.turn0 + s.spin * t, Offset.Zero) {
                        scale(radius * 2.1f, Offset.Zero) { drawPath(unitStar, gold.copy(alpha = 0.22f * fade)) }
                        scale(radius, Offset.Zero) { drawPath(unitStar, gold.copy(alpha = fade)) }
                        scale(radius * 0.45f, Offset.Zero) { drawPath(unitStar, pale.copy(alpha = fade)) }
                    }
                }
            }
        }
    }
}
