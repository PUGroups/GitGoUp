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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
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

/** One star with its glow, drawn once into a small picture; every flying star then just draws that picture. */
private fun makeSprite(): ImageBitmap {
    val image = ImageBitmap(160, 160)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(image), Size(160f, 160f)) {
        translate(80f, 80f) {
            scale(69f, Offset.Zero) { drawPath(unitStar, Color(0xFFFFC53D).copy(alpha = 0.22f)) }
            scale(33f, Offset.Zero) { drawPath(unitStar, Color(0xFFFFC53D)) }
            scale(15f, Offset.Zero) { drawPath(unitStar, Color(0xFFFFF1B8)) }
        }
    }
    return image
}

/**
 * A burst of golden stars that spin and rise from the bottom bar each time [key] changes.
 * They live in their own window, created after the confirmation dialog, so they are drawn above it
 * and do not take touches.
 */
@Composable
fun FlyingStar(key: Int) {
    val progress = remember { Animatable(0f) }
    var running by remember { mutableStateOf(false) }
    val sprite = remember { makeSprite() }
    val sparks = remember(key) {
        val random = Random(key * 7919)
        List(30) {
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
        running = true
        progress.animateTo(1f, tween(2800, easing = LinearEasing))
        running = false
    }
    if (!running) return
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
            // Read here, while drawing, so each frame only redraws and nothing is recomposed.
            val p = progress.value
            val originY = size.height - 110.dp.toPx()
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
                val half = radius * (80f / 33f)
                rotate(s.turn0 + s.spin * t, Offset(x, y)) {
                    drawImage(
                        sprite, dstOffset = IntOffset((x - half).toInt(), (y - half).toInt()), dstSize = IntSize((half * 2).toInt(), (half * 2).toInt()),
                        alpha = fade, filterQuality = FilterQuality.Low,
                    )
                }
            }
        }
    }
}
