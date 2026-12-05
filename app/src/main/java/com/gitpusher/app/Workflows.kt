package com.gitpusher.app

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class Workflow(val id: Long, val name: String)

/** Starts a workflow by hand on the chosen branch. [onStarted] reloads the runs. */
@Composable
fun RunWorkflowButton(vm: MainViewModel, onStarted: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Button(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        IconLabel(R.drawable.gh_commit, vm.t("تشغيل workflow", "Run workflow"))
    }
    if (open) WorkflowSheet(vm, onStarted) { open = false }
}

@Composable
private fun WorkflowSheet(vm: MainViewModel, onStarted: () -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val branch = remember { vm.branch.trim().ifEmpty { "main" } }
    var list by remember { mutableStateOf<List<Workflow>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        list = try {
            vm.withRepo { api, base ->
                api.get("$base/actions/workflows?per_page=50")["workflows"].asJsonArray.map { it.asJsonObject }
                    .filter { it["state"].asString == "active" }.map { Workflow(it["id"].asLong, it["name"].asString) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message
            emptyList()
        }
    }

    Sheet(vm.t("تشغيل workflow", "Run workflow"), onClose, vm.t("إغلاق", "Close")) {
        Text(vm.t("على الفرع: ", "On branch: ") + "\u2066$branch\u2069", fontSize = 13.sp)
        if (list == null || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        if (list?.isEmpty() == true && message == null) Text(vm.t("لا توجد workflows", "No workflows"))
        list?.forEach { workflow ->
            val started = vm.t("بدأ التشغيل", "Workflow started")
            OutlinedButton(
                onClick = {
                    busy = true
                    message = null
                    scope.launch {
                        try {
                            vm.withRepo { api, base -> api.call("POST", "$base/actions/workflows/${workflow.id}/dispatches", mapOf("ref" to branch)) }
                            Toast.makeText(context, started, Toast.LENGTH_SHORT).show()
                            delay(3000) // GitHub needs a moment to list the new run
                            onStarted()
                            onClose()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            message = if ((e as? ApiException)?.status == 422) vm.t(
                                "رفض GitHub: يجب أن يحتوي الملف على workflow_dispatch على هذا الفرع، وبلا مدخلات إلزامية. ",
                                "Refused: the workflow needs workflow_dispatch on this branch and no required inputs. ",
                            ) + e.message else e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy, modifier = Modifier.fillMaxWidth(),
            ) { Text(workflow.name) }
        }
    }
}
