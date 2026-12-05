package com.gitpusher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.RevertConflict
import com.gitpusher.app.core.encodeRef
import com.gitpusher.app.core.revertCommit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private class CommitItem(val sha: String, val message: String, val author: String, val date: String)
private class ChangedFile(val name: String, val status: String, val added: Int, val removed: Int, val patch: String)

/** The history of the chosen branch; a commit opens its diff, which can be reverted. */
@Composable
fun CommitsSheet(vm: MainViewModel, onClose: () -> Unit) {
    // Fixed when opened, so the revert goes to the branch whose history is shown.
    val branch = remember { vm.branch.trim().ifEmpty { "main" } }
    var commits by remember { mutableStateOf<List<CommitItem>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var opened by remember { mutableStateOf<CommitItem?>(null) }

    LaunchedEffect(reload) {
        commits = try {
            vm.withRepo { api, base ->
                api.call("GET", "$base/commits?sha=${encodeRef(branch)}&per_page=40").asJsonArray.map { it.asJsonObject }.map {
                    val info = it["commit"].asJsonObject
                    val author = info["author"].asJsonObject
                    CommitItem(it["sha"].asString, info["message"].asString, author["name"].asString, author["date"].asString.take(10))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message
            emptyList()
        }
    }

    val current = opened
    if (current != null) CommitDialog(vm, branch, current, onClose = { opened = null }) { opened = null; commits = null; reload++ }
    else Sheet(vm.t("سجل الـ commits", "Commit history"), onClose, vm.t("إغلاق", "Close")) {
        Text("\u2066$branch\u2069", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        val list = commits
        if (list == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        if (list != null && list.isEmpty() && message == null) Text(vm.t("لا توجد commits", "No commits"))
        list?.forEach { commit ->
            Column(Modifier.fillMaxWidth().clickable { opened = commit }.padding(vertical = 6.dp)) {
                Text(commit.message.lineSequence().first(), fontWeight = FontWeight.Medium, maxLines = 2)
                Text("\u2066${commit.sha.take(7)} · ${commit.author} · ${commit.date}\u2069", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun CommitDialog(vm: MainViewModel, branch: String, commit: CommitItem, onClose: () -> Unit, onReverted: () -> Unit) {
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<ChangedFile>?>(null) }
    var shown by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }

    LaunchedEffect(commit.sha) {
        try {
            files = vm.withRepo { api, base ->
                api.get("$base/commits/${commit.sha}")["files"].asJsonArray.map { it.asJsonObject }.map {
                    ChangedFile(it["filename"].asString, it["status"].asString, it["additions"].asInt, it["deletions"].asInt, it["patch"]?.asString.orEmpty())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message
        }
    }

    Sheet("\u2066${commit.sha.take(7)}\u2069", { if (!busy) onClose() }, vm.t("رجوع", "Back")) {
        Text(commit.message, fontSize = 13.sp)
        if (busy || (files == null && message == null)) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        files?.take(60)?.forEach { file ->
            Column(Modifier.fillMaxWidth().clickable { shown = if (shown == file.name) null else file.name }.padding(vertical = 6.dp)) {
                Text("\u2066${file.name}\u2069", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Text("\u2066${file.status}  +${file.added}  -${file.removed}\u2069", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            if (shown == file.name) {
                if (file.patch.isEmpty()) Text(vm.t("لا يوجد فرق نصي", "No text diff"), fontSize = 12.sp)
                else Patch(file.patch)
            }
        }
        OutlinedButton(
            onClick = { asking = true }, enabled = !busy && files != null, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { IconLabel(R.drawable.gh_undo, vm.t("التراجع عن هذا الـ commit", "Revert this commit")) }
    }

    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(vm.t("تأكيد التراجع", "Confirm revert")) },
        text = {
            Text(
                vm.t("سيُضاف commit جديد يلغي تغييرات هذا، دون مسح التاريخ. الفرع: ", "A new commit undoes these changes; history is kept. Branch: ") +
                    "\u2066$branch\u2069"
            )
        },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                busy = true
                message = null
                scope.launch {
                    try {
                        vm.withRepo { api, base -> revertCommit(api, base, branch, commit.sha) }
                        vm.plan = null
                        onReverted()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: RevertConflict) {
                        message = vm.t("تعذر التراجع: عدّل commit لاحق هذه الملفات:\n", "Cannot revert, a later commit changed:\n") +
                            e.paths.take(10).joinToString("\n")
                    } catch (e: Exception) {
                        message = e.message
                    } finally {
                        busy = false
                    }
                }
            }) { Text(vm.t("تراجع", "Revert"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(vm.t("إلغاء", "Cancel")) } },
    )
}

@Composable
private fun Patch(patch: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier.fillMaxWidth().background(Color(0xFF0D1117), RoundedCornerShape(10.dp))
                .horizontalScroll(rememberScrollState()).padding(8.dp)
        ) {
            patch.lineSequence().take(200).forEach { line ->
                val color = when (line.firstOrNull()) {
                    '+' -> Color(0xFF7EE2A0)
                    '-' -> Color(0xFFFF8A80)
                    '@' -> Color(0xFF79B8FF)
                    else -> Color(0xFFC9D1D9)
                }
                Text(line, color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace, softWrap = false)
            }
        }
    }
}
