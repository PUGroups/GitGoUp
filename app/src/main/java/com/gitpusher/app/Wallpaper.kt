package com.gitpusher.app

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

/** What is drawn behind the screen. [Offset] is where the drawing area starts inside the window. */
@Composable
fun rememberWallpaper(): DrawScope.(at: Offset) -> Unit {
    val base = MaterialTheme.colorScheme.background
    val light = base.luminance() > 0.5f
    val id = if (Backdrop.choice == 0 || Backdrop.choice == 5) null else (if (Backdrop.glow) Backdrop.bright else Backdrop.matte)[Backdrop.choice - 1]
    val image = if (Backdrop.choice == 5) Backdrop.custom else if (id != null) ImageBitmap.imageResource(id) else null
    val view = LocalView.current
    // A veil keeps the text readable: strong in the light theme, gentle in the dark ones.
    val veil = base.copy(alpha = if (light) 0.82f else if (Backdrop.glow) 0.25f else 0.40f)
    return remember(base, image, view) {
        { at ->
            drawRect(base)
            if (image != null) {
                val width = max(view.rootView.width.toFloat(), size.width)
                val height = max(view.rootView.height.toFloat(), size.height)
                val scale = max(width / image.width, height / image.height)
                val drawn = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt())
                clipRect {
                    drawImage(image, dstOffset = IntOffset(((width - drawn.width) / 2 - at.x).roundToInt(), ((height - drawn.height) / 2 - at.y).roundToInt()), dstSize = drawn)
                }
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

/** A card of the Sky design: solid [color] with a 1dp line border; see-through when a wallpaper is shown. */
@Composable
fun Modifier.frostedGlass(shape: Shape, color: Color = MaterialTheme.colorScheme.surface): Modifier =
    clip(shape).background(if (Backdrop.choice == 0) color else color.copy(alpha = 0.74f)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)

/** A pill or card of see-through glass, for the bars that float over the screen. */
@Composable
fun Modifier.softGlass(shape: Shape, color: Color = MaterialTheme.colorScheme.surface, alpha: Float = 0.55f): Modifier =
    clip(shape).background(color.copy(alpha = alpha)).border(1.dp, Color.White.copy(alpha = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) 0.7f else 0.14f), shape)
