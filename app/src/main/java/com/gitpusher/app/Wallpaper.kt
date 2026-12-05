package com.gitpusher.app

import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.roundToInt

/** The doodle background, tinted for the theme. [at] is where the drawing area starts inside the window. */
@Composable
fun rememberWallpaper(blurred: Boolean = false): DrawScope.(at: Offset) -> Unit {
    val image = ImageBitmap.imageResource(if (blurred) R.drawable.bg_doodle_blur else R.drawable.bg_doodle)
    val view = LocalView.current
    val base = MaterialTheme.colorScheme.background
    val tint = if (base.luminance() < 0.5f) Color(0xFF9CC2EF).copy(alpha = if (blurred) 0.75f else 0.30f)
        else MaterialTheme.colorScheme.primary.copy(alpha = if (blurred) 0.45f else 0.16f)
    return remember(image, view, base, tint) {
        { at ->
            drawRect(base)
            val width = max(view.rootView.width.toFloat(), size.width)
            val height = max(view.rootView.height.toFloat(), size.height)
            val scale = max(width / image.width, height / image.height)
            val drawn = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt())
            clipRect {
                drawImage(
                    image, dstOffset = IntOffset(((width - drawn.width) / 2 - at.x).roundToInt(), ((height - drawn.height) / 2 - at.y).roundToInt()),
                    dstSize = drawn, colorFilter = ColorFilter.tint(tint),
                )
            }
        }
    }
}

@Composable
fun Modifier.wallpaper(): Modifier {
    val draw = rememberWallpaper()
    return drawBehind { draw(Offset.Zero) }
}

/**
 * Frosted glass for a card: the background behind it, blurred, under a see-through [color].
 * The blurred copy is a ready made picture, so it scrolls smoothly and works on every Android version.
 */
@Composable
fun Modifier.frostedGlass(shape: Shape, color: Color = MaterialTheme.colorScheme.surface): Modifier {
    val draw = rememberWallpaper(blurred = true)
    var at by remember { mutableStateOf(Offset.Zero) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fill = color.copy(alpha = if (dark) 0.52f else 0.60f)
    return onGloballyPositioned { at = it.positionInRoot() }
        .clip(shape)
        .drawBehind { draw(at); drawRect(fill) }
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.30f), shape)
}
