package com.gitpusher.app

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
fun rememberWallpaper(): DrawScope.(at: Offset) -> Unit {
    val image = ImageBitmap.imageResource(R.drawable.bg_doodle)
    val view = LocalView.current
    val base = MaterialTheme.colorScheme.background
    val tint = if (base.luminance() < 0.5f) Color(0xFF9CC2EF).copy(alpha = 0.30f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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

/** The see-through fill of the cards, so the background shows through them. */
@Composable
fun frosted(color: Color = MaterialTheme.colorScheme.surface): Color =
    color.copy(alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.60f else 0.68f)

/** The thin light edge that makes a card read as glass. */
@Composable
fun frostedEdge(): Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
