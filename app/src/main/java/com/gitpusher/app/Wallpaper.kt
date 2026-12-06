package com.gitpusher.app

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.FilterQuality
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** The picture behind the app: 0 = none, 1..4 = the wallpapers below. */
object Backdrop {
    var choice by mutableStateOf(0)
    var glow by mutableStateOf(false)
    /** The picture the user chose from the phone (choice 5). */
    var custom by mutableStateOf<ImageBitmap?>(null)
    val matte = listOf(R.drawable.wp_night_blue, R.drawable.wp_nature_green, R.drawable.wp_love_purple, R.drawable.wp_school_orange)
    val bright = listOf(R.drawable.wp_night_blue_glow, R.drawable.wp_nature_green_glow, R.drawable.wp_love_purple_glow, R.drawable.wp_school_orange_glow)
    val names = listOf("ليلي" to "Night", "طبيعة" to "Nature", "حب" to "Love", "مدرسة" to "School")
}

/** The picture chosen as background, or null for none. */
@Composable
private fun currentImage(): ImageBitmap? {
    val id = if (Backdrop.choice == 0 || Backdrop.choice == 5) null else (if (Backdrop.glow) Backdrop.bright else Backdrop.matte)[Backdrop.choice - 1]
    return if (Backdrop.choice == 5) Backdrop.custom else if (id != null) ImageBitmap.imageResource(id) else null
}

/** A very soft copy of [src]: shrunk a lot, then enlarged smoothly. Works on every Android version. */
private fun soften(src: ImageBitmap): ImageBitmap = try {
    val bitmap = src.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
    val tiny = Bitmap.createScaledBitmap(bitmap, max(1, bitmap.width / 18), max(1, bitmap.height / 18), true)
    Bitmap.createScaledBitmap(tiny, max(1, bitmap.width / 3), max(1, bitmap.height / 3), true).asImageBitmap()
} catch (e: Exception) { src }

/** Draws [image] to cover the whole window; [at] is where this drawing area starts inside the window. */
private fun DrawScope.drawCover(image: ImageBitmap, windowWidth: Int, windowHeight: Int, at: Offset) {
    val width = max(windowWidth.toFloat(), size.width)
    val height = max(windowHeight.toFloat(), size.height)
    val scale = max(width / image.width, height / image.height)
    val drawn = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt())
    clipRect {
        drawImage(
            image, dstOffset = IntOffset(((width - drawn.width) / 2 - at.x).roundToInt(), ((height - drawn.height) / 2 - at.y).roundToInt()),
            dstSize = drawn, filterQuality = FilterQuality.Low,
        )
    }
}

/** What is drawn behind the screen. [Offset] is where the drawing area starts inside the window. */
@Composable
fun rememberWallpaper(): DrawScope.(at: Offset) -> Unit {
    val base = MaterialTheme.colorScheme.background
    val light = base.luminance() > 0.5f
    val image = currentImage()
    val view = LocalView.current
    // A veil keeps the text readable: strong in the light theme, gentle in the dark ones.
    val veil = base.copy(alpha = if (light) 0.82f else if (Backdrop.glow) 0.25f else 0.40f)
    return remember(base, image, view) {
        { at ->
            drawRect(base)
            if (image != null) {
                drawCover(image, view.rootView.width, view.rootView.height, at)
                drawRect(veil)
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
 * A card of the Sky design: a 1dp line border and a solid [color]. With a wallpaper, the card is frosted glass:
 * the wallpaper behind it is drawn blurred under a see-through [color].
 */
@Composable
fun Modifier.frostedGlass(shape: Shape, color: Color = MaterialTheme.colorScheme.surface): Modifier {
    val edge = MaterialTheme.colorScheme.outlineVariant
    val image = currentImage()
    if (image == null) return clip(shape).background(color).border(1.dp, edge, shape)
    val soft = remember(image) { soften(image) }
    val view = LocalView.current
    val base = MaterialTheme.colorScheme.background
    val light = base.luminance() > 0.5f
    var at by remember { mutableStateOf(Offset.Zero) }
    val veil = base.copy(alpha = if (light) 0.55f else 0.20f)
    val fill = color.copy(alpha = if (light) 0.55f else 0.50f)
    return onGloballyPositioned { at = it.positionInRoot() }
        .clip(shape)
        // The position is read while drawing, so scrolling only redraws the card.
        .drawBehind {
            drawCover(soft, view.rootView.width, view.rootView.height, at)
            drawRect(veil)
            drawRect(fill)
        }
        .border(1.dp, edge, shape)
}

/** A pill or card of see-through glass, for the bars that float over the screen. */
@Composable
fun Modifier.softGlass(shape: Shape, color: Color = MaterialTheme.colorScheme.surface, alpha: Float = 0.55f): Modifier {
    val base = MaterialTheme.colorScheme.background
    val light = base.luminance() > 0.5f
    val rim = Color.White.copy(alpha = if (light) 0.7f else 0.14f)
    val image = currentImage() ?: return clip(shape).background(color.copy(alpha = alpha)).border(1.dp, rim, shape)
    val soft = remember(image) { soften(image) }
    val view = LocalView.current
    var at by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { at = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            drawCover(soft, view.rootView.width, view.rootView.height, at)
            drawRect(base.copy(alpha = if (light) 0.35f else 0.18f))
            drawRect(color.copy(alpha = alpha * 0.8f))
        }
        .border(1.dp, rim, shape)
}
