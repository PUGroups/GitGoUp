package com.gitpusher.app

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The Sky palette: three themes (AMOLED, Dark, Light) that all use the same sky blue accent. */
class Pal(
    val bg: Color, val card: Color, val field: Color, val line: Color,
    val text: Color, val sub: Color, val acc: Color, val onAcc: Color,
    val ok: Color, val bad: Color, val light: Boolean,
)

val AMOLED_PAL = Pal(Color(0xFF000000), Color(0xFF0A0F14), Color(0xFF131A21), Color(0xFF1C252E), Color(0xFFF1F6FA), Color(0xFF8A99A8), Color(0xFF38BDF8), Color(0xFF031621), Color(0xFF4ADE80), Color(0xFFF87171), false)
val DARK_PAL = Pal(Color(0xFF0E1419), Color(0xFF151C23), Color(0xFF1D2630), Color(0xFF2A3541), Color(0xFFE8EEF4), Color(0xFF93A1AF), Color(0xFF38BDF8), Color(0xFF031621), Color(0xFF4ADE80), Color(0xFFF87171), false)
val LIGHT_PAL = Pal(Color(0xFFF2F7FB), Color(0xFFFFFFFF), Color(0xFFE8F0F6), Color(0xFFD3E0EA), Color(0xFF0E1A24), Color(0xFF5A6B7B), Color(0xFF0284C7), Color(0xFFFFFFFF), Color(0xFF15803D), Color(0xFFDC2626), true)

fun schemeOf(p: Pal): ColorScheme {
    val tile = lerp(p.field, p.acc, 0.15f)
    val base = if (p.light) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = p.acc, onPrimary = p.onAcc, background = p.bg, onBackground = p.text,
        surface = p.card, onSurface = p.text, surfaceVariant = p.field, onSurfaceVariant = p.sub,
        secondary = p.acc, onSecondary = p.onAcc, secondaryContainer = tile, onSecondaryContainer = p.acc,
        error = p.bad, errorContainer = lerp(p.card, p.bad, 0.14f), onErrorContainer = p.bad,
        outline = p.sub, outlineVariant = p.line,
        surfaceContainerLowest = p.card, surfaceContainerLow = p.card, surfaceContainer = p.card,
        surfaceContainerHigh = p.card, surfaceContainerHighest = p.field,
    )
}

/** The colour themes: each one has its own accent and tints the backgrounds of all three modes. */
enum class ThemeColor(val ar: String, val en: String, val hue: Float, val dark: Color, val light: Color) {
    SKY("سماوي", "Sky", 205f, Color(0xFF38BDF8), Color(0xFF0284C7)),
    EMERALD("زمردي", "Emerald", 155f, Color(0xFF34D399), Color(0xFF059669)),
    VIOLET("بنفسجي", "Violet", 262f, Color(0xFFA78BFA), Color(0xFF7C3AED)),
    TEAL("واتساب", "WhatsApp", 168f, Color(0xFF25D366), Color(0xFF128C7E)),
    TELEGRAM("تلغرام", "Telegram", 200f, Color(0xFF2AABEE), Color(0xFF229ED9)),
    ROSE("وردي", "Rose", 345f, Color(0xFFFB7185), Color(0xFFE11D48)),
}

/** [mode]: 0 = AMOLED, 1 = Dark, 2 = Light. Sky keeps the exact colours of the design. */
fun palFor(mode: Int, color: ThemeColor): Pal {
    if (color == ThemeColor.SKY) return when (mode) { 0 -> AMOLED_PAL; 1 -> DARK_PAL; else -> LIGHT_PAL }
    val h = color.hue
    fun hsl(s: Float, l: Float) = Color.hsl(h, s, l)
    val ok = Color(0xFF4ADE80); val bad = Color(0xFFF87171)
    return when (mode) {
        0 -> Pal(Color.Black, hsl(0.30f, 0.05f), hsl(0.26f, 0.09f), hsl(0.24f, 0.14f), hsl(0.30f, 0.94f), hsl(0.14f, 0.62f), color.dark, hsl(0.6f, 0.08f), ok, bad, false)
        1 -> Pal(hsl(0.25f, 0.07f), hsl(0.24f, 0.10f), hsl(0.23f, 0.14f), hsl(0.22f, 0.20f), hsl(0.30f, 0.93f), hsl(0.14f, 0.62f), color.dark, hsl(0.6f, 0.08f), ok, bad, false)
        else -> Pal(hsl(0.45f, 0.96f), Color.White, hsl(0.40f, 0.94f), hsl(0.30f, 0.87f), hsl(0.50f, 0.09f), hsl(0.15f, 0.38f), color.light, Color.White, Color(0xFF15803D), Color(0xFFDC2626), true)
    }
}
