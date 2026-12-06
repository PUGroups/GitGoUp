package com.gitpusher.app

import java.util.Date
import java.text.DateFormat
import java.io.File
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.activity.compose.BackHandler
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** The arrow in the header, which opens the downloads page, and the "download complete" message. */
@Composable
fun DownloadsButton(vm: MainViewModel) {
    val context = LocalContext.current
    val state = Downloads.state
    val percent = Downloads.percent
    val tone = if (Downloads.name == null) MaterialTheme.colorScheme.primary else downloadTone(state)
    IconButton(onClick = { vm.downloadsOpen = true }) {
        Box(contentAlignment = Alignment.Center) {
            if (Downloads.name != null && state == DownloadState.RUNNING) {
                if (percent >= 0) CircularProgressIndicator(progress = { percent / 100f }, modifier = Modifier.size(40.dp), strokeWidth = 5.dp)
                else CircularProgressIndicator(Modifier.size(40.dp), strokeWidth = 5.dp)
            }
            // The ring alone shows progress here; the number is on the page and in the notification.
            Glyph(R.drawable.gh_download, tone, 20.dp)
        }
    }
    if (Downloads.announce) AppDialog(
        icon = R.drawable.gh_check, tone = Color(0xFF2EA66B),
        title = vm.t("اكتمل التنزيل", "Download complete"), message = "⁦${Downloads.file?.name}⁩",
        confirm = vm.t("فتح", "Open"), onConfirm = { Downloads.announce = false; Downloads.open(context) },
        cancel = vm.t("لاحقًا", "Later"), onDismiss = { Downloads.announce = false },
    )
}

@Composable
private fun downloadTone(state: DownloadState) = when (state) {
    DownloadState.FAILED -> MaterialTheme.colorScheme.error
    DownloadState.STOPPED -> Color(0xFFF5A524)
    else -> MaterialTheme.colorScheme.primary
}

/** The download in progress, or the last one, with its actions. */
@Composable
private fun CurrentDownload(vm: MainViewModel) {
    val context = LocalContext.current
    val storage = rememberStorageAccess()
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val name = Downloads.name ?: return
    val state = Downloads.state
    val percent = Downloads.percent
    val tone = downloadTone(state)
    PageCard {
        Text("⁦$name⁩")
        Text(
            when (state) {
                DownloadState.RUNNING -> vm.t("جارٍ التنزيل", "Downloading") + if (percent >= 0) " $percent%" else "…"
                DownloadState.DONE -> vm.t("اكتمل", "Complete")
                DownloadState.FAILED -> vm.t("فشل: ", "Failed: ") + Downloads.error.orEmpty()
                DownloadState.STOPPED -> vm.t("أُوقف", "Stopped")
            },
            color = tone,
        )
        if (state == DownloadState.RUNNING) {
            if (percent >= 0) LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
            if (Downloads.detail.isNotEmpty()) Text("\u2066${Downloads.detail}\u2069", fontSize = 13.sp)
            OutlinedButton(onClick = { Downloads.stop(context) }, modifier = Modifier.fillMaxWidth()) { IconLabel(R.drawable.gh_x, vm.t("إيقاف", "Stop")) }
        }
        if (state == DownloadState.FAILED || state == DownloadState.STOPPED) {
            Button(onClick = { if (storage.granted) Downloads.retry() else vm.askStorage = true }, modifier = Modifier.fillMaxWidth()) { IconLabel(R.drawable.gh_sync, vm.t("إعادة المحاولة", "Retry")) }
        }
        if (state != DownloadState.DONE) TextButton(
            onClick = {
                val link = Downloads.directLink ?: return@TextButton
                scope.launch {
                    try {
                        // The signed link carries no account token.
                        val url = link()
                        Downloads.stop(context)
                        uri.openUri(url)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        vm.error = e.message
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(vm.t("التنزيل عبر المتصفح", "Download in browser")) }
        if (state == DownloadState.DONE) {
            Downloads.file?.let { Text("⁦${it.absolutePath}⁩", fontSize = 12.sp) }
            Button(onClick = { Downloads.open(context) }, modifier = Modifier.fillMaxWidth()) { IconLabel(R.drawable.gh_file, vm.t("فتح", "Open")) }
        }
    }
}

/** A full page: the save folder, the current download, and everything downloaded before. */
@Composable
fun DownloadsPage(vm: MainViewModel) {
    val context = LocalContext.current
    val storage = rememberStorageAccess()
    var browsing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<DownloadRecord?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var checks by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { DownloadHistory.load(context) }
    BackHandler { vm.downloadsOpen = false }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(Modifier.fillMaxSize().wallpaper(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.downloadsOpen = false }) {
                    Icon(painterResource(R.drawable.gh_x), vm.t("إغلاق", "Close"), Modifier.size(20.dp))
                }
                Text(vm.t("مدير التنزيلات", "Download manager"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            LazyColumn(
                Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    PageCard {
                        Text(vm.t("مكان التنزيل", "Download folder"), fontWeight = FontWeight.Bold)
                        Text("\u2066${vm.downloadDir}\u2069", color = muted, fontSize = 12.sp)
                        FilledTonalButton(onClick = { if (storage.granted) browsing = true else storage.request() }, modifier = Modifier.fillMaxWidth()) {
                            IconLabel(
                                if (storage.granted) R.drawable.gh_folder else R.drawable.gh_key,
                                if (storage.granted) vm.t("تغيير المجلد", "Change folder") else vm.t("طلب إذن التخزين", "Allow storage access"),
                            )
                        }
                    }
                }
                item { CurrentDownload(vm) }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(vm.t("الملفات المحملة", "Downloaded files") + " (${DownloadHistory.items.size})", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        if (DownloadHistory.items.isNotEmpty()) TextButton(onClick = { clearing = true }) {
                            IconLabel(R.drawable.gh_trash, vm.t("تنظيف السجل", "Clear history"))
                        }
                    }
                }
                if (DownloadHistory.items.isEmpty()) item { Text(vm.t("لا توجد تنزيلات بعد", "No downloads yet"), color = muted) }
                items(DownloadHistory.items, key = { it.path }) { record ->
                    val file = File(record.path)
                    // Read again after a deletion or a return to the app.
                    val size = remember(record.path, checks, storage.granted, Downloads.state) { if (file.isFile) file.length() else -1L }
                    PageCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Glyph(if (file.extension.equals("zip", true)) R.drawable.gh_zip else R.drawable.gh_file, MaterialTheme.colorScheme.primary, 22.dp)
                            Column(Modifier.weight(1f)) {
                                Text("\u2066${file.name}\u2069", fontWeight = FontWeight.Medium)
                                val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(record.time))
                                val info = if (size < 0) vm.t("الملف غير موجود", "File not found") else Formatter.formatShortFileSize(context, size)
                                Text("$info · $date", color = if (size < 0) MaterialTheme.colorScheme.error else muted, fontSize = 12.sp)
                                Text("\u2066${file.parent.orEmpty()}\u2069", color = muted, fontSize = 11.sp)
                            }
                            IconButton(onClick = { deleting = record }) {
                                Icon(painterResource(R.drawable.gh_trash), vm.t("حذف", "Delete"), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (size >= 0) OutlinedButton(onClick = { Downloads.open(context, file) }, modifier = Modifier.fillMaxWidth()) {
                            IconLabel(R.drawable.gh_eye, vm.t("فتح", "Open"))
                        }
                    }
                }
            }
        }
    }
    if (browsing) FolderBrowser(vm, onDismiss = { browsing = false }, confirm = vm.t("حفظ هنا", "Save here")) {
        browsing = false
        vm.changeDownloadDir(it)
    }
    if (clearing) GlassAlert(
        onDismissRequest = { clearing = false },
        title = { Text(vm.t("تنظيف السجل؟", "Clear history?")) },
        text = { Text(vm.t("تُمسح القائمة فقط، وتبقى الملفات في الهاتف.", "Only the list is cleared. The files stay on your phone.")) },
        confirmButton = { TextButton(onClick = { clearing = false; DownloadHistory.clear(context) }) { Text(vm.t("تنظيف", "Clear")) } },
        dismissButton = { TextButton(onClick = { clearing = false }) { Text(vm.t("إلغاء", "Cancel")) } },
    )
    deleting?.let { record ->
        GlassAlert(
            onDismissRequest = { deleting = null },
            title = { Text(vm.t("حذف التنزيل", "Remove download")) },
            text = { Text("\u2066${File(record.path).name}\u2069") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    val file = File(record.path)
                    if (file.isFile && !file.delete()) vm.error = vm.t("تعذر حذف الملف", "Could not delete the file")
                    else DownloadHistory.remove(context, record)
                    checks++
                }) { Text(vm.t("حذف الملف", "Delete file"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null; DownloadHistory.remove(context, record) }) {
                    Text(vm.t("من القائمة فقط", "Remove from list only"))
                }
            },
        )
    }
}

@Composable
private fun PageCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(20.dp), MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
