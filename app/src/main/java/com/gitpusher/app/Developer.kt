package com.gitpusher.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val DEVELOPER = "PUGroups"
private const val EMAIL = "toufik.bid2@gmail.com"

@Composable
fun DeveloperCard(vm: MainViewModel) {
    val context = LocalContext.current
    val copied = vm.t("لا يوجد تطبيق بريد، تم نسخ العنوان", "No email app, address copied")
    Section(vm.t("المطور", "Developer"), R.drawable.gh_person) {
        Text(DEVELOPER, fontWeight = FontWeight.Bold)
        Text(EMAIL, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        FilledTonalButton(onClick = { reportBug(context, copied) }, modifier = Modifier.fillMaxWidth()) {
            IconLabel(R.drawable.gh_bug, vm.t("الإبلاغ عن خطأ", "Report a bug"))
        }
    }
}

/** Opens the email app with the app and device details already filled in. */
private fun reportBug(context: Context, copied: String) {
    val subject = "GitGoUp ${BuildConfig.VERSION_NAME} bug report"
    val body = "Describe the problem:\n\n\nSteps to reproduce:\n\n\n---\n" +
        "App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
        "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
        "Device: ${Build.MANUFACTURER} ${Build.MODEL}"
    val uri = Uri.parse("mailto:$EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
    try {
        context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
    } catch (e: ActivityNotFoundException) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("email", EMAIL))
        Toast.makeText(context, copied, Toast.LENGTH_LONG).show()
    }
}
