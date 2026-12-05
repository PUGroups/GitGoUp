package com.gitpusher.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Publishing exposes all history, so it also asks for the repository name to be typed. */
@Composable
internal fun VisibilityDialog(vm: MainViewModel, fullName: String, makePrivate: Boolean, onClose: () -> Unit) {
    val name = fullName.substringAfter('/')
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val danger = MaterialTheme.colorScheme.error
    val title = if (makePrivate) vm.t("تحويل إلى خاص", "Make private") else vm.t("تحويل إلى عام", "Make public")
    Sheet(title, { if (!busy) onClose() }, vm.t("إلغاء", "Cancel")) {
        Text("\u2066$fullName\u2069", fontWeight = FontWeight.Bold)
        Text(
            if (makePrivate) vm.t(
                "تحذير: قد تفقد النجوم والمتابعين، وتتوقف GitHub Pages في الخطة المجانية، ولن يستطيع الآخرون تنزيل إصداراتك.",
                "Warning: stars and watchers may be lost, GitHub Pages stops on the free plan, and others can no longer download your releases.",
            ) else vm.t(
                "تحذير: سيرى الجميع الكود وكل تاريخه. تأكد من عدم وجود كلمات مرور أو توكنات أو مفاتيح توقيع.",
                "Warning: everyone will see the code and all its history. Make sure it holds no passwords, tokens or signing keys.",
            ),
            color = danger, fontSize = 13.sp,
        )
        if (!makePrivate) {
            Text(vm.t("للتأكيد اكتب: ", "To confirm, type: ") + "\u2066$name\u2069", fontSize = 13.sp)
            OutlinedTextField(
                typed, { typed = it }, Modifier.fillMaxWidth(), singleLine = true, enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            )
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = danger, fontSize = 13.sp) }
        Button(
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        vm.changeVisibility(fullName, makePrivate)
                        onClose()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = when ((e as? ApiException)?.status) {
                            403 -> vm.t("رُفض: يجب أن تملك صلاحية إدارة المستودع.", "Refused: you need admin access to this repository.")
                            422 -> vm.t("رفض GitHub التغيير: ", "GitHub refused the change: ") + e.message
                            else -> e.message
                        }
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && (makePrivate || typed.trim() == name), modifier = Modifier.fillMaxWidth(),
        ) { Text(title) }
    }
}
