package com.gitpusher.app

import androidx.compose.foundation.clickable
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val success = Color(0xFF7EE2A0)
private val failure = Color(0xFFFF8A80)

/** Progress bar with a percentage, the result links, and a terminal-style log window below. */
@Composable
fun ProgressCard(vm: MainViewModel) {
    val uri = LocalUriHandler.current
    val scheme = MaterialTheme.colorScheme
    val done = vm.result
    Card(Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(24.dp), scheme.surface), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = scheme.onSurface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    vm.busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    vm.failed -> Glyph(R.drawable.gh_x, scheme.error, 20.dp)
                    else -> Glyph(R.drawable.gh_check, scheme.primary, 20.dp)
                }
                Text(vm.status.ifEmpty { vm.t("يرجى الانتظار…", "Please wait…") }, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2)
                // A preview has no measurable steps, so no number is shown for it.
                if (vm.percent > 0) Text("${vm.percent}%", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (vm.failed) scheme.error else scheme.primary)
            }
            if (vm.busy && vm.percent == 0) LinearProgressIndicator(Modifier.fillMaxWidth())
            else ProgressBar(vm.percent / 100f, vm.busy, vm.failed)
            done?.let {
                TextButton(onClick = { uri.openUri(it.commitUrl) }) { IconLabel(R.drawable.gh_commit, "Commit ${it.sha.take(7)}") }
                it.tagUrl?.let { url -> TextButton(onClick = { uri.openUri(url) }) { IconLabel(R.drawable.gh_tag, vm.t("فتح التاغ", "Open tag")) } }
                it.releaseUrl?.let { url -> TextButton(onClick = { uri.openUri(url) }) { IconLabel(R.drawable.gh_tag, vm.t("فتح الإصدار", "Open release")) } }
                if (it.releaseError != null) Text(
                    vm.t("الـ commit موجود على GitHub لكن التاغ أو الإصدار فشل، التفاصيل في السجل.", "The commit is on GitHub but the tag or release failed, see the log."),
                    color = scheme.error, fontSize = 13.sp,
                )
            }
            if (vm.logs.isNotEmpty()) LogWindow(vm)
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, running: Boolean, failed: Boolean) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(450), label = "progress")
    val color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    LinearProgressIndicator(Modifier.fillMaxWidth().height(14.dp), progress = { shown }, color = color, trackColor = color.copy(alpha = 0.22f))
}

@Composable
private fun LogWindow(vm: MainViewModel) {
    val context = LocalContext.current
    val list = rememberLazyListState()
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // Follow the newest line.
    LaunchedEffect(vm.logs.size, vm.logs.lastOrNull()) { if (vm.logs.isNotEmpty()) list.scrollToItem(vm.logs.lastIndex) }
    TerminalBox(vm.t("سجل العملية", "Activity log"), vm.logs.size, open, { open = !open }) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyColumn(Modifier.fillMaxWidth().height(200.dp).padding(horizontal = 12.dp, vertical = 8.dp), state = list) {
                items(vm.logs) { line ->
                    val color = when (line.kind) { LogKind.INFO -> Term.text; LogKind.SUCCESS -> success; LogKind.ERROR -> failure }
                    Row(Modifier.padding(vertical = 1.dp)) {
                        Text(line.time, color = Term.dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(line.text, Modifier.padding(start = 8.dp), color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                if (vm.busy) item { TerminalCursor() }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = {
            val text = vm.logs.joinToString("\n") { "${it.time} ${it.text}" }
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("GitGoUp log", text))
        }) { Text(vm.t("نسخ السجل", "Copy log")) }
        TextButton(onClick = vm::clearLogs, enabled = !vm.busy) { Text(vm.t("مسح", "Clear")) }
    }
}
