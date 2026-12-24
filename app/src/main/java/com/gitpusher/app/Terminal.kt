package com.gitpusher.app

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours of the terminal: always dark, whatever the theme, like a real console. */
object Term {
    val body = Color(0xFF0B0F14)
    val bar = Color(0xFF121821)
    val edge = Color(0xFF263040)
    val text = Color(0xFFC9D1D9)
    val dim = Color(0xFF7D8896)
    val chip = Color(0xFF1B2330)
}

/**
 * A console panel: a slim title bar with a prompt mark, the name, a line counter and a chevron; below it the output.
 * It is left to right and starts folded; tapping the bar opens it.
 */
@Composable
fun TerminalBox(title: String, count: Int?, open: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().clip(shape).background(Term.body).border(1.dp, Term.edge, shape).animateContentSize()) {
            Row(
                Modifier.fillMaxWidth().background(Term.bar).clickable(onClick = onToggle).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.background(accent.copy(alpha = 0.16f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                    Text(">_", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                }
                Text(
                    title, Modifier.weight(1f), color = Term.text, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (count != null) Box(Modifier.background(Term.chip, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("$count", color = Term.dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                Glyph(if (open) R.drawable.gh_up else R.drawable.gh_down, Term.dim, 18.dp)
            }
            if (open) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Term.edge))
                content()
            }
        }
    }
}

/** The blinking block at the end of a running console. */
@Composable
fun TerminalCursor() {
    val alpha by rememberInfiniteTransition(label = "cursor").animateFloat(
        0f, 1f, infiniteRepeatable(tween(530), RepeatMode.Reverse), label = "blink",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$ ", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.width(2.dp))
        Box(Modifier.width(7.dp).height(13.dp).background(Term.text.copy(alpha = alpha)))
    }
}
