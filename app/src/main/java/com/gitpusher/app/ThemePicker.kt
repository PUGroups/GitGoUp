package com.gitpusher.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** System, light and dark as three icons in one rounded strip. */
@Composable
fun ThemePicker(vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(scheme.surfaceVariant, RoundedCornerShape(18.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            Triple(ThemeMode.SYSTEM, R.drawable.ic_theme_system, vm.t("مظهر النظام", "System theme")),
            Triple(ThemeMode.LIGHT, R.drawable.ic_theme_light, vm.t("الوضع الفاتح", "Light mode")),
            Triple(ThemeMode.DARK, R.drawable.ic_theme_dark, vm.t("الوضع الداكن", "Dark mode")),
        ).forEach { (mode, icon, label) ->
            val active = vm.theme == mode
            val back by animateColorAsState(if (active) scheme.primary else Color.Transparent, tween(250), label = "themeBack")
            val tint by animateColorAsState(if (active) scheme.onPrimary else scheme.onSurfaceVariant, tween(250), label = "themeTint")
            val turn by animateFloatAsState(if (active) 360f else 0f, spring(stiffness = Spring.StiffnessLow), label = "themeTurn")
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(back)
                    .selectable(active, role = Role.RadioButton) { vm.changeTheme(mode) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = turn }, tint = tint)
            }
        }
    }
}
