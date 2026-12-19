package com.gitpusher.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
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
        val dark = scheme.background.luminance() < 0.5f
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemeColor.values().forEach { color ->
                val selected = vm.themeColor == color
                val shown = if (dark) color.dark else color.light
                val edge by animateColorAsState(if (selected) shown else Color.Transparent, tween(200), label = "edge")
                Column(
                    Modifier.clip(RoundedCornerShape(18.dp)).clickable { vm.changeThemeColor(color) }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(52.dp).border(3.dp, edge, CircleShape).padding(5.dp).background(shown, CircleShape))
                    Text(vm.t(color.ar, color.en), fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Text(vm.t("الخلفية", "Background"), color = scheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        val tiles = listOf(0) + (1..Backdrop.presets.size) + listOf(Backdrop.CUSTOM)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.forEach { index ->
                val selected = Backdrop.choice == index
                val shape = RoundedCornerShape(18.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.size(width = 64.dp, height = 96.dp).clip(shape).background(scheme.surfaceVariant)
                            .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
                            .clickable { if (index == Backdrop.CUSTOM && Backdrop.custom == null) picker.launch("image/*") else vm.changeWallpaper(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (index) {
                            0 -> Glyph(R.drawable.gh_x, scheme.onSurfaceVariant, 20.dp)
                            Backdrop.CUSTOM -> {
                                val mine = Backdrop.custom
                                if (mine == null) Glyph(R.drawable.gh_file_added, scheme.primary, 24.dp)
                                else Image(mine, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            else -> Image(remember(index, Backdrop.glow) { Backdrop.render(index, Backdrop.glow) }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    val label = when (index) {
                        0 -> vm.t("بلا", "None")
                        Backdrop.CUSTOM -> vm.t("صورتي", "My image")
                        else -> Backdrop.presets[index - 1].let { vm.t(it.ar, it.en) }
                    }
                    Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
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
