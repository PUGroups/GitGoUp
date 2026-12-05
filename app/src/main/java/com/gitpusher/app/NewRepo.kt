package com.gitpusher.app

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.ApiException
import com.gitpusher.app.core.parseRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class NameState { EMPTY, INVALID, CHECKING, FREE, TAKEN, UNKNOWN }

/** Checks the name while it is typed, and creates an empty repository without pushing any file. */
@Composable
fun NewRepoPanel(vm: MainViewModel) {
    val login = vm.login ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val input = vm.repo.trim()
    val target = parseRepo(input, login)?.takeIf { it.second.length <= 100 && it.second != "." && it.second != ".." }
    var checked by remember { mutableStateOf<Pair<Pair<String, String>, NameState>?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember(target) { mutableStateOf<String?>(null) }

    LaunchedEffect(target, attempt) {
        checked = null
        val wanted = target ?: return@LaunchedEffect
        delay(600) // wait until typing stops
        checked = wanted to try {
            if (vm.isNameFree(wanted.first, wanted.second)) NameState.FREE else NameState.TAKEN
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NameState.UNKNOWN
        }
    }

    // A result is only shown for the exact name it was asked about.
    val state = when {
        input.isEmpty() -> NameState.EMPTY
        target == null -> NameState.INVALID
        checked?.first == target -> checked!!.second
        else -> NameState.CHECKING
    }
    val green = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF8FD19A) else Color(0xFF1F7A3D)
    val red = MaterialTheme.colorScheme.error
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val (message, color, icon) = when (state) {
        NameState.EMPTY -> Triple(vm.t("اكتب اسم المستودع", "Type a repository name"), grey, R.drawable.gh_repo)
        NameState.INVALID -> Triple(vm.t("اسم غير صالح: حروف إنجليزية وأرقام و . _ -", "Invalid name: letters, digits and . _ -"), red, R.drawable.gh_x)
        NameState.CHECKING -> Triple(vm.t("جارٍ التحقق من الاسم…", "Checking the name…"), grey, R.drawable.gh_sync)
        NameState.FREE -> Triple(vm.t("الاسم متاح", "The name is available"), green, R.drawable.gh_check)
        NameState.TAKEN -> Triple(vm.t("يوجد مستودع بهذا الاسم", "A repository with this name already exists"), red, R.drawable.gh_x)
        NameState.UNKNOWN -> Triple(vm.t("تعذر التحقق، تأكد من الإنترنت", "Could not check, verify your connection"), red, R.drawable.gh_alert)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Glyph(icon, tint = color, size = 14.dp)
        Text(message, Modifier.weight(1f), color = color, fontSize = 13.sp)
        if (state == NameState.UNKNOWN) TextButton(onClick = { attempt++ }) { Text(vm.t("إعادة", "Retry")) }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    error?.let { Text(it, color = red, fontSize = 13.sp) }
    val created = vm.t("تم إنشاء المستودع", "Repository created")
    Button(
        onClick = {
            val wanted = target ?: return@Button
            busy = true
            error = null
            scope.launch {
                try {
                    vm.createEmptyRepository(wanted.first, wanted.second)
                    Toast.makeText(context, created, Toast.LENGTH_SHORT).show()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = when ((e as? ApiException)?.status) {
                        403 -> vm.t("رُفض: التوكن لا يملك صلاحية إنشاء المستودعات.", "Refused: the token cannot create repositories.")
                        422 -> vm.t("رفض GitHub الاسم، قد يكون مستعملًا.", "GitHub rejected the name, it may be taken.")
                        else -> e.message
                    }
                } finally {
                    busy = false
                }
            }
        },
        enabled = state == NameState.FREE && !busy && !vm.busy,
        modifier = Modifier.fillMaxWidth(),
    ) { IconLabel(R.drawable.gh_repo, vm.t("إنشاء مستودع فارغ", "Create empty repository")) }
}
