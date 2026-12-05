package com.gitpusher.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.encodeRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private class Branches(val names: List<String>, val main: String)

@Composable
fun BranchButton(vm: MainViewModel) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) {
        IconLabel(R.drawable.gh_branch, vm.t("اختيار الفروع وإدارتها", "Choose and manage branches"))
    }
    if (open) BranchSheet(vm) { open = false }
}

@Composable
private fun BranchSheet(vm: MainViewModel, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<Branches?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reload) {
        try {
            data = vm.withRepo { api, base ->
                val main = api.get(base)["default_branch"].asString
                val names = api.call("GET", "$base/branches?per_page=100").asJsonArray.map { it.asJsonObject["name"].asString }
                Branches(names, main)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message
        }
    }

    fun act(block: suspend () -> Unit) {
        busy = true
        message = null
        scope.launch {
            try {
                block()
                reload++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    Sheet(vm.t("الفروع", "Branches"), onClose, vm.t("إغلاق", "Close")) {
        val list = data
        if (busy || (list == null && message == null)) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        if (list == null) return@Sheet
        val current = vm.branch.trim().ifEmpty { list.main }
        list.names.forEach { branch ->
            Row(Modifier.fillMaxWidth().clickable { vm.editBranch(branch); onClose() }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(branch == current, onClick = null, modifier = Modifier.padding(end = 8.dp))
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text("\u2066$branch\u2069")
                    if (branch == list.main) Text(vm.t("الافتراضي", "Default"), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                }
                if (branch != list.main) IconButton(onClick = { deleting = branch }, enabled = !busy) {
                    Icon(painterResource(R.drawable.gh_trash), vm.t("حذف الفرع", "Delete branch"), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        HorizontalDivider()
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(vm.t("اسم فرع جديد", "New branch name")) })
        Text(vm.t("يُنشأ من الفرع: ", "Created from: ") + "\u2066$current\u2069", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Button(
            onClick = {
                val wanted = name.trim()
                act {
                    vm.withRepo { api, base ->
                        val sha = api.get("$base/git/ref/heads/${encodeRef(current)}")["object"].asJsonObject["sha"].asString
                        api.post("$base/git/refs", mapOf("ref" to "refs/heads/$wanted", "sha" to sha))
                    }
                    vm.editBranch(wanted)
                    name = ""
                }
            },
            enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth(),
        ) { Text(vm.t("إنشاء الفرع", "Create branch")) }
    }

    deleting?.let { branch ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(vm.t("حذف الفرع؟", "Delete branch?")) },
            text = { Text("\u2066$branch\u2069\n" + vm.t("قد تضيع الـ commits غير المدمجة.", "Unmerged commits may be lost.")) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    val main = data?.main.orEmpty()
                    act {
                        vm.withRepo { api, base -> api.call("DELETE", "$base/git/refs/heads/${encodeRef(branch)}") }
                        if (vm.branch.trim() == branch) vm.editBranch(main)
                    }
                }) { Text(vm.t("حذف", "Delete"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(vm.t("إلغاء", "Cancel")) } },
        )
    }
}
