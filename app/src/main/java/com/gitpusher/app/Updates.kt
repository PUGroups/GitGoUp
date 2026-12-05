package com.gitpusher.app

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitpusher.app.core.newerVersion
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

private const val LATEST = "https://api.github.com/repos/PUGroups/GitGoUp/releases/latest"

class Update(val version: String, val notes: String, val url: String)

/** New versions come from the releases of the project's own repository; no account token is sent. */
object Updates {
    var available by mutableStateOf<Update?>(null)
    /** Set when the automatic check found one, to show it once. */
    var announce by mutableStateOf(false)

    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(LATEST).header("Accept", "application/vnd.github+json").header("User-Agent", "GitGoUp").build()
        OkHttpClient().newCall(request).execute().use { response ->
            if (response.code == 404) return@use null // no release yet
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val json = JsonParser.parseString(response.body!!.string()).asJsonObject
            val version = json["tag_name"].asString.removePrefix("v")
            val apk = json["assets"].asJsonArray.map { it.asJsonObject }.firstOrNull { it["name"].asString.endsWith(".apk", true) }
            if (apk == null || !newerVersion(version, BuildConfig.VERSION_NAME)) null
            else Update(version, json["body"]?.takeUnless { it.isJsonNull }?.asString.orEmpty(), apk["browser_download_url"].asString)
        }
    }.also { available = it }

    /** At most once a day, silently. */
    suspend fun checkDaily(context: Context) {
        val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("checked", 0) < 86_400_000L) return
        try {
            if (check() != null) announce = true
            prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { /* offline: tried again next start */ }
    }
}

/** Downloads through the download manager; its "complete" message opens Android's installer. */
@Composable
private fun rememberUpdateStart(vm: MainViewModel): (Update) -> Unit {
    val context = LocalContext.current
    val storage = rememberStorageAccess()
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { update ->
        if (!storage.granted) vm.askStorage = true
        else {
            if (Build.VERSION.SDK_INT >= 33) notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            val url = update.url
            if (Downloads.start(context, "GitGoUp-${update.version}.apk", vm.downloadDir) { url }) vm.downloadsOpen = true
            else vm.error = vm.t("انتظر انتهاء التنزيل الحالي", "Wait for the current download")
        }
        Unit
    }
}

@Composable
fun UpdateCard(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val start = rememberUpdateStart(vm)
    Section(vm.t("تحديث التطبيق", "App update"), R.drawable.gh_sync, vm.t("الإصدار الحالي: ", "Current version: ") + BuildConfig.VERSION_NAME) {
        val update = Updates.available
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, fontSize = 13.sp) }
        if (update != null) Button(onClick = { start(update) }, modifier = Modifier.fillMaxWidth()) {
            IconLabel(R.drawable.gh_download, vm.t("تنزيل الإصدار ", "Download version ") + update.version)
        }
        OutlinedButton(
            onClick = {
                busy = true
                message = null
                scope.launch {
                    try {
                        message = if (Updates.check() == null) vm.t("لديك أحدث إصدار", "You have the latest version") else null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = vm.t("تعذر التحقق: ", "Could not check: ") + e.message
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
        ) { IconLabel(R.drawable.gh_sync, vm.t("التحقق من التحديثات", "Check for updates")) }
    }
}

@Composable
fun UpdateHost(vm: MainViewModel) {
    val context = LocalContext.current
    val start = rememberUpdateStart(vm)
    LaunchedEffect(Unit) { Updates.checkDaily(context.applicationContext) }
    val update = Updates.available
    if (Updates.announce && update != null) AlertDialog(
        onDismissRequest = { Updates.announce = false },
        title = { Text(vm.t("إصدار جديد ", "New version ") + update.version) },
        text = { Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) { Markdown(update.notes, withoutHtml = true) } },
        confirmButton = { TextButton(onClick = { Updates.announce = false; start(update) }) { Text(vm.t("تنزيل", "Download")) } },
        dismissButton = { TextButton(onClick = { Updates.announce = false }) { Text(vm.t("لاحقًا", "Later")) } },
    )
}
