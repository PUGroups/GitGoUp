package com.gitpusher.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val VALID_NAME = Regex("[A-Za-z0-9_.-]{1,100}")

@Composable
fun RenameRepoButton(vm: MainViewModel, fullName: String) {
    var open by remember(fullName) { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) {
        IconLabel(R.drawable.gh_pencil, vm.t("إعادة تسمية المستودع", "Rename repository"))
    }
    if (open) RenameRepoDialog(vm, fullName) { open = false }
}

@Composable
private fun RenameRepoDialog(vm: MainViewModel, fullName: String, onClose: () -> Unit) {
    val current = fullName.substringAfter('/')
    var typed by remember { mutableStateOf(current) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val name = typed.trim()
    val valid = VALID_NAME.matches(name) && name != "." && name != ".." && !name.endsWith(".git")
    Sheet(vm.t("إعادة تسمية المستودع", "Rename repository"), { if (!busy) onClose() }, vm.t("إلغاء", "Cancel")) {
        Text("\u2066$fullName\u2069", fontSize = 13.sp)
        OutlinedTextField(
            typed, { typed = it }, Modifier.fillMaxWidth(), singleLine = true, enabled = !busy, isError = !valid,
            label = { Text(vm.t("الاسم الجديد", "New name")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        )
        if (!valid) Text(vm.t("المسموح: حروف إنجليزية وأرقام و . _ -", "Allowed: letters, digits and . _ -"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Text(
            vm.t(
                "يحول GitHub الروابط القديمة تلقائيًا، لكن حدّث الروابط المكتوبة في README والملفات.",
                "GitHub redirects old links, but update the links written in your README and files.",
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
        )
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        Button(
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        vm.renameRepository(fullName, name)
                        onClose()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = when ((e as? ApiException)?.status) {
                            403 -> vm.t("رُفض: يجب أن تملك صلاحية إدارة المستودع.", "Refused: you need admin access to this repository.")
                            422 -> vm.t("الاسم مستعمل أو غير مقبول.", "The name is taken or not accepted.")
                            else -> e.message
                        }
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = valid && name != current && !busy, modifier = Modifier.fillMaxWidth(),
        ) { Text(vm.t("تغيير الاسم", "Rename")) }
    }
}
