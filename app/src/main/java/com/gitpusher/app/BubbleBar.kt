package com.gitpusher.app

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

/** The floating bottom bar: a rounded rectangle whose selected item lights up and grows a little. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BubbleBar(items: List<BubbleItem>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp), color = scheme.surface, shadowElevation = 8.dp, tonalElevation = 2.dp,
    ) {
        Row(Modifier.padding(6.dp)) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                val back by animateColorAsState(if (active) scheme.secondaryContainer else Color.Transparent, tween(250), label = "back")
                val tint by animateColorAsState(if (active) scheme.onSecondaryContainer else scheme.onSurfaceVariant, tween(250), label = "tint")
                val scale by animateFloatAsState(if (active) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "scale")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(back)
                        .selectable(active, role = Role.Tab) { onSelect(index) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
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
            .background(scheme.surfaceVariant, RoundedCornerShape(18.dp)).padding(4.dp),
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
