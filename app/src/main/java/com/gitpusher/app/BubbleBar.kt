package com.gitpusher.app

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class BubbleItem(@DrawableRes val icon: Int, val label: String, val badge: String?)

/**
 * The floating frosted-glass pill of the Sky design. The selected tab grows into a solid accent pill with its label;
 * the others show only an icon. Blur needs Android 12; older phones show a near solid pill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BubbleBar(items: List<BubbleItem>, selected: Int, behind: GraphicsLayer, behindAt: () -> Offset, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val light = scheme.background.luminance() > 0.5f
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val canBlur = Build.VERSION.SDK_INT >= 31
    remember(blurred) { if (canBlur) blurred.renderEffect = BlurEffect(36f, 36f, TileMode.Clamp); 0 }
    val glass = if (canBlur) (if (light) Color.White else Color.Black).copy(alpha = if (light) 0.42f else 0.38f) else scheme.surface.copy(alpha = 0.95f)
    val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.9f else 0.28f), Color.White.copy(alpha = if (light) 0.35f else 0.06f)))
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().height(66.dp)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(CircleShape)
            .drawBehind {
                if (canBlur) {
                    blurred.record {
                        val at = behindAt()
                        translate(at.x - origin.x, at.y - origin.y) { drawLayer(behind) }
                    }
                    drawLayer(blurred)
                }
                drawRect(glass)
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.35f else 0.10f), Color.Transparent)))
            }
            .border(1.dp, rim, CircleShape).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val active = index == selected
            // One progress value drives the width, the colours and the label, so they always move together without a bounce.
            val p by animateFloatAsState(if (active) 1f else 0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "tab")
            val back = scheme.primary.copy(alpha = p)
            val tint = lerp(scheme.onSurfaceVariant, scheme.onPrimary, p)
            Box(
                Modifier.weight(1f + 1.7f * p).fillMaxHeight().clip(CircleShape).background(back)
                    .selectable(active, role = Role.Tab) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The icon is the same element in both states, so it glides instead of being replaced.
                    BadgedBox(badge = { item.badge?.let { Badge(Modifier.graphicsLayer { alpha = 1f - p }) { Text(it) } } }) { Glyph(item.icon, tint, 24.dp) }
                    // The name and the count open out as the tab widens, and the icon is pushed aside smoothly.
                    Row(
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            layout((placeable.width * p).roundToInt(), placeable.height) { placeable.placeRelative(0, 0) }
                        }.graphicsLayer { alpha = p },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(item.label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 5.dp))
                        item.badge?.let {
                            Box(Modifier.background(scheme.onPrimary, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp)) {
                                Text(it, color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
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
            .frostedGlass(RoundedCornerShape(26.dp), scheme.surfaceVariant).padding(5.dp),
    ) {
        steps.forEachIndexed { index, (icon, label) ->
            val active = index == selected
            val back by animateColorAsState(if (active) scheme.onSurface else Color.Transparent, tween(250), label = "step")
            val tint by animateColorAsState(if (active) scheme.background else scheme.onSurfaceVariant, tween(250), label = "stepText")
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(back)
                    .selectable(active, role = Role.Tab) { onSelect(index) }.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(icon, tint)
                Text(label, color = tint, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** Frosted glass like the bottom bar: what is behind is drawn again, blurred, under a light tint and a bright rim. */
@Composable
fun Modifier.blurGlass(behind: GraphicsLayer, behindAt: () -> Offset, shape: Shape): Modifier {
    if (Build.VERSION.SDK_INT < 31) return softGlass(shape)
    val scheme = MaterialTheme.colorScheme
    val light = scheme.background.luminance() > 0.5f
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    remember(blurred) { blurred.renderEffect = BlurEffect(36f, 36f, TileMode.Clamp); 0 }
    val glass = (if (light) Color.White else Color.Black).copy(alpha = if (light) 0.42f else 0.34f)
    val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.9f else 0.30f), Color.White.copy(alpha = if (light) 0.35f else 0.07f)))
    return onGloballyPositioned { origin = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            blurred.record {
                val at = behindAt()
                translate(at.x - origin.x, at.y - origin.y) { drawLayer(behind) }
            }
            drawLayer(blurred)
            drawRect(glass)
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.35f else 0.10f), Color.Transparent)))
        }
        .border(1.dp, rim, shape)
}
