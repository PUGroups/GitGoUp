package com.gitpusher.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Mode (system, AMOLED, dark, light) and colour theme; the whole app changes at once. */
@Composable
fun AppearanceCard(vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.setCustomWallpaper(uri) }
    Section(vm.t("المظهر", "Appearance"), R.drawable.ic_theme_dark, vm.t("الوضع واللون والخلفية", "Mode, colour and background"), expanded = open, onToggle = { open = !open }) {
        Text(vm.t("الوضع", "Mode"), color = scheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.SYSTEM to vm.t("النظام", "System"), ThemeMode.AMOLED to "AMOLED",
                ThemeMode.DARK to vm.t("داكن", "Dark"), ThemeMode.LIGHT to vm.t("فاتح", "Light"),
            ).forEach { (mode, label) ->
                FilterChip(vm.theme == mode, { vm.changeTheme(mode) }, label = { Text(label, maxLines = 1, fontSize = 12.sp) }, modifier = Modifier.weight(1f))
            }
        }
        Text(vm.t("اللون", "Colour"), color = scheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        ThemeColor.values().toList().chunked(3).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            group.forEach { color ->
                val selected = vm.themeColor == color
                val dark = scheme.background.luminance() < 0.5f
                val shown = if (dark) color.dark else color.light
                val edge by animateColorAsState(if (selected) shown else Color.Transparent, tween(200), label = "edge")
                Column(
                    Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).clickable { vm.changeThemeColor(color) }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(52.dp).border(3.dp, edge, CircleShape).padding(5.dp).background(shown, CircleShape))
                    Text(vm.t(color.ar, color.en), fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        }
        Text(vm.t("الخلفية", "Background"), color = scheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        (0..5).chunked(3).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            group.forEach { index ->
                val selected = Backdrop.choice == index
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.size(width = 56.dp, height = 84.dp).clip(shape).background(scheme.surfaceVariant)
                            .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
                            .clickable { if (index == 5 && Backdrop.custom == null) picker.launch("image/*") else vm.changeWallpaper(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (index == 0) Glyph(R.drawable.gh_x, scheme.onSurfaceVariant, 20.dp)
                        else if (index == 5) {
                            val mine = Backdrop.custom
                            if (mine == null) Glyph(R.drawable.gh_file_added, scheme.primary, 24.dp)
                            else androidx.compose.foundation.Image(mine, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        } else androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource((if (Backdrop.glow) Backdrop.bright else Backdrop.matte)[index - 1]), null,
                            Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    }
                    Text(if (index == 0) vm.t("بلا", "None") else if (index == 5) vm.t("صورتي", "My image") else vm.t(Backdrop.names[index - 1].first, Backdrop.names[index - 1].second), fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        }
        if (Backdrop.custom != null) androidx.compose.material3.TextButton(onClick = { picker.launch("image/*") }) { IconLabel(R.drawable.gh_file_added, vm.t("اختيار صورة أخرى", "Choose another image")) }
        Row(Modifier.fillMaxWidth().clickable(enabled = Backdrop.choice != 0) { vm.changeWallpaperGlow(!Backdrop.glow) }, verticalAlignment = Alignment.CenterVertically) {
            Text(vm.t("خلفية مضيئة", "Glowing background"), Modifier.weight(1f), color = if (Backdrop.choice != 0) scheme.onSurface else scheme.onSurfaceVariant)
            androidx.compose.material3.Switch(Backdrop.glow, { vm.changeWallpaperGlow(it) }, enabled = Backdrop.choice != 0)
        }
    }
}
