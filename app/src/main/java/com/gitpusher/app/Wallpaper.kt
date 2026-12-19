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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** The background behind the app: 0 = none, 1..presets.size = a built-in colour scene, [CUSTOM] = the user's picture. */
object Backdrop {
    const val CUSTOM = 9
    var choice by mutableStateOf(0)
    var glow by mutableStateOf(false)
    /** The picture the user chose from the phone. */
    var custom by mutableStateOf<ImageBitmap?>(null)

    class Preset(val ar: String, val en: String, val base: Int, val far: Int, val accent: Int)
    val presets = listOf(
        Preset("شفق", "Aurora", 0xFF0B1B3A.toInt(), 0xFF0E6B6B.toInt(), 0xFF7B3FE4.toInt()),
        Preset("غروب", "Sunset", 0xFF2B1055.toInt(), 0xFFD2456B.toInt(), 0xFFFF9A3C.toInt()),
        Preset("محيط", "Ocean", 0xFF021B3B.toInt(), 0xFF0A74B9.toInt(), 0xFF2DD4BF.toInt()),
        Preset("غابة", "Forest", 0xFF04201A.toInt(), 0xFF1F7A4D.toInt(), 0xFFB5E04A.toInt()),
        Preset("توت", "Berry", 0xFF260A3A.toInt(), 0xFF9B2D8E.toInt(), 0xFFFF5FA2.toInt()),
        Preset("جمر", "Ember", 0xFF2A0A0A.toInt(), 0xFFB5441C.toInt(), 0xFFFFC23C.toInt()),
        Preset("منتصف الليل", "Midnight", 0xFF05070F.toInt(), 0xFF1D2B64.toInt(), 0xFF4F6BFF.toInt()),
        Preset("لاجون", "Lagoon", 0xFF1E2A33.toInt(), 0xFF2F8F83.toInt(), 0xFFF8C291.toInt()),
    )

    private val cache = HashMap<Int, ImageBitmap>()

    /** A scene drawn in code: a diagonal gradient with two soft glows. No image files. */
    fun render(index: Int, bright: Boolean): ImageBitmap = cache.getOrPut(index * 2 + if (bright) 1 else 0) {
        val p = presets[index - 1]
        fun lift(c: Int) = if (!bright) c else android.graphics.Color.rgb(
            (android.graphics.Color.red(c) * 0.7f + 255 * 0.3f).toInt(), (android.graphics.Color.green(c) * 0.7f + 255 * 0.3f).toInt(),
            (android.graphics.Color.blue(c) * 0.7f + 255 * 0.3f).toInt(),
        )
        val w = 360; val h = 640
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.shader = android.graphics.LinearGradient(0f, 0f, w * 0.8f, h.toFloat(), lift(p.base), lift(p.far), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        fun glow(cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
            val c = lift(color)
            paint.shader = android.graphics.RadialGradient(cx, cy, r, android.graphics.Color.argb(alpha, android.graphics.Color.red(c), android.graphics.Color.green(c), android.graphics.Color.blue(c)), android.graphics.Color.TRANSPARENT, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        glow(w * 0.15f, h * 0.20f, w * 0.95f, p.accent, 150)
        glow(w * 0.90f, h * 0.85f, w * 1.05f, p.far, 170)
        bitmap.asImageBitmap()
    }
}

/** The picture chosen as background, or null for none. */
@Composable
private fun currentImage(): ImageBitmap? = when (Backdrop.choice) {
    0 -> null
    Backdrop.CUSTOM -> Backdrop.custom
    else -> remember(Backdrop.choice, Backdrop.glow) { Backdrop.render(Backdrop.choice.coerceIn(1, Backdrop.presets.size), Backdrop.glow) }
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
    val dim = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val edge = if (dim) Color.White.copy(alpha = 0.13f) else MaterialTheme.colorScheme.outlineVariant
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
