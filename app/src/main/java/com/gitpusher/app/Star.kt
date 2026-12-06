package com.gitpusher.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/** A golden star that flies up from the middle of the bottom bar each time [key] changes. */
@Composable
fun FlyingStar(key: Int) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key) {
        if (key == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val p = progress.value
    if (p >= 1f) return
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.BottomCenter) {
        Icon(
            painterResource(R.drawable.ic_star_filled), null,
            Modifier.padding(bottom = 40.dp).size(44.dp).graphicsLayer {
                translationY = -p * 460.dp.toPx()
                translationX = sin(p * 9f) * 22.dp.toPx()
                rotationZ = p * 540f
                val scale = 0.8f + p * 1.1f
                scaleX = scale; scaleY = scale
                alpha = if (p < 0.7f) 1f else (1f - p) / 0.3f
            },
            tint = androidx.compose.ui.graphics.Color(0xFFF5A524),
        )
    }
}
