package com.gitpusher.app

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class BubbleItem(@DrawableRes val icon: Int, val label: String, val badge: String?)

/**
 * A floating oval of frosted glass: [behind] holds the screen under it, drawn again blurred.
 * Blur needs Android 12; older phones show the translucent tint alone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BubbleBar(items: List<BubbleItem>, selected: Int, behind: GraphicsLayer, behindAt: () -> Offset, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val canBlur = Build.VERSION.SDK_INT >= 31
    val glass = scheme.surface.copy(alpha = if (canBlur) 0.68f else 0.93f)
    Box(
        Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(CircleShape)
            .drawBehind {
                if (canBlur) {
                    blurred.renderEffect = BlurEffect(28f, 28f, TileMode.Clamp)
                    blurred.record {
                        val at = behindAt()
                        translate(at.x - origin.x, at.y - origin.y) { drawLayer(behind) }
                    }
                    drawLayer(blurred)
                }
                drawRect(glass)
            }
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), CircleShape)
    ) {
        Row(Modifier.padding(6.dp)) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                val back by animateColorAsState(if (active) scheme.primary.copy(alpha = 0.18f) else Color.Transparent, tween(250), label = "back")
                val edge by animateColorAsState(if (active) scheme.primary.copy(alpha = 0.35f) else Color.Transparent, tween(250), label = "edge")
                val tint by animateColorAsState(if (active) scheme.primary else scheme.onSurfaceVariant, tween(250), label = "tint")
                val scale by animateFloatAsState(if (active) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "scale")
                Column(
                    Modifier.weight(1f).clip(CircleShape).background(back).border(1.dp, edge, CircleShape)
                        .selectable(active, role = Role.Tab) { onSelect(index) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    BadgedBox(badge = { item.badge?.let { Badge { Text(it) } } }) {
                        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) { Glyph(item.icon, tint, 21.dp) }
                    }
                    Text(item.label, color = tint, fontSize = 11.sp, maxLines = 1, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

/** The two step switch at the top of the Push tab. */
@Composable
fun StepSwitch(steps: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .background(frosted(scheme.surfaceVariant), RoundedCornerShape(18.dp)).padding(4.dp),
    ) {
        steps.forEachIndexed { index, (icon, label) ->
            val active = index == selected
            val back by animateColorAsState(if (active) scheme.primary else Color.Transparent, tween(250), label = "step")
            val tint by animateColorAsState(if (active) scheme.onPrimary else scheme.onSurfaceVariant, tween(250), label = "stepText")
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(back)
                    .selectable(active, role = Role.Tab) { onSelect(index) }.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(icon, tint)
                Text(label, color = tint, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}
