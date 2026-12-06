package com.gitpusher.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** One icon showing the current theme; each tap moves on: system, light, dark. */
@Composable
fun ThemeButton(vm: MainViewModel) {
    IconButton(onClick = { vm.changeTheme(ThemeMode.values()[(vm.theme.ordinal + 1) % ThemeMode.values().size]) }) {
        AnimatedContent(
            targetState = vm.theme,
            transitionSpec = { (scaleIn(tween(220)) + fadeIn(tween(220))) togetherWith (scaleOut(tween(150)) + fadeOut(tween(150))) },
            label = "theme",
        ) { mode ->
            val (icon, label) = when (mode) {
                ThemeMode.SYSTEM -> R.drawable.ic_theme_system to vm.t("مظهر النظام", "System theme")
                ThemeMode.AMOLED -> R.drawable.ic_theme_amoled to vm.t("وضع AMOLED", "AMOLED mode")
                ThemeMode.LIGHT -> R.drawable.ic_theme_light to vm.t("الوضع الفاتح", "Light mode")
                ThemeMode.DARK -> R.drawable.ic_theme_dark to vm.t("الوضع الداكن", "Dark mode")
            }
            Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
