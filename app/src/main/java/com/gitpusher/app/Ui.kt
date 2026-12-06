package com.gitpusher.app

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.IconButton
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

@Composable
fun Glyph(@DrawableRes icon: Int, tint: Color = LocalContentColor.current, size: Dp = 16.dp) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(size), tint = tint)
}

@Composable
fun IconLabel(@DrawableRes icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Glyph(icon)
        Text(text)
    }
}

/** App logo and name, with the language switch. */
@Composable
fun Header(vm: MainViewModel) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (vm.login != null) Avatar(
            vm.avatarUrl, R.drawable.gh_person,
            Modifier.size(56.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                .clickable(onClickLabel = vm.t("القائمة الجانبية", "Side panel")) { vm.openSide() },
        ) else Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Color(0xFF0E1419), Color(0xFF17205E)))),
            contentAlignment = Alignment.Center,
        ) {
            // The drawable keeps the launcher safe zone, so it is drawn larger than its box.
            Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.requiredSize(92.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.app_name), fontSize = 26.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, fontWeight = FontWeight.Medium)
            val login = vm.login
            if (login == null) Text(vm.t("ارفع مشروعك إلى GitHub", "Push your project to GitHub"), color = muted, fontSize = 12.sp)
            else {
                Text("\u2066@$login\u2069", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val repo = vm.repo.trim().removePrefix("https://github.com/").trimEnd('/').substringAfterLast('/')
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Glyph(R.drawable.gh_repo, MaterialTheme.colorScheme.primary, 12.dp)
                    Text(
                        if (repo.isEmpty()) vm.t("لم يُختر مستودع", "No repository") else "\u2066$repo\u2069",
                        color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        ThemeButton(vm)
        DownloadsButton(vm)
        TextButton(onClick = vm::toggleLanguage) { Text(if (vm.arabic) "EN" else "AR") }
    }
}

private val avatars = LruCache<String, ImageBitmap>(20)
private val imageClient by lazy { OkHttpClient() }

/** A GitHub avatar; shows [fallback] while loading or when offline. No token is sent. */
@Composable
fun Avatar(url: String?, @DrawableRes fallback: Int, modifier: Modifier) {
    val image by produceState<ImageBitmap?>(null, url) {
        value = url?.let { avatars.get(it) }
        if (url != null && value == null) value = withContext(Dispatchers.IO) {
            try {
                imageClient.newCall(Request.Builder().url(url).build()).execute().use { res ->
                    val bytes = if (res.isSuccessful) res.body?.bytes() else null
                    bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
                }
            } catch (e: Exception) { null }
        }?.also { avatars.put(url, it) }
    }
    val loaded = image
    if (loaded != null) Image(loaded, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { Glyph(fallback, size = 22.dp) }
}

/** Logo and details of the repository the app is connected to. */
@Composable
fun ConnectedRepo(vm: MainViewModel, info: RepoInfo, onAction: (RepoAction) -> Unit, footer: @Composable ColumnScope.() -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(info.avatarUrl, R.drawable.gh_repo, Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(info.fullName.substringAfter('/'), Modifier.weight(1f, fill = false), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                CardIcon(R.drawable.gh_pencil, vm.t("إعادة تسمية المستودع", "Rename repository"), !vm.busy) { onAction(RepoAction.RENAME) }
            }
            Text(info.fullName.substringBefore('/'), color = muted, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(info.description ?: "About", Modifier.weight(1f, fill = false), color = if (info.description == null) muted else Color.Unspecified, fontSize = 12.sp, maxLines = 2)
                CardIcon(R.drawable.gh_pencil, vm.t("تعديل About", "Edit About"), !vm.busy) { onAction(RepoAction.ABOUT) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Glyph(if (info.isPrivate) R.drawable.gh_lock else R.drawable.gh_globe, muted, 12.dp)
                Text(if (info.isPrivate) vm.t("خاص", "Private") else vm.t("عام", "Public"), color = muted, fontSize = 12.sp)
                CardIcon(R.drawable.gh_pencil, vm.t("تغيير خاص أو عام", "Change visibility"), !vm.busy) { onAction(RepoAction.VISIBILITY) }
                Spacer(Modifier.width(6.dp))
                Glyph(R.drawable.gh_branch, muted, 12.dp)
                Text(info.defaultBranch, color = muted, fontSize = 12.sp, maxLines = 1)
            }
            info.language?.let { Text(it, color = muted, fontSize = 12.sp) }
        }
        // The delete bin sits in the top corner, away from the pencils.
        CardIcon(R.drawable.gh_trash, vm.t("حذف المستودع", "Delete repository"), !vm.busy, MaterialTheme.colorScheme.error, Modifier.align(Alignment.Top)) {
            onAction(RepoAction.DELETE)
        }
    }
    footer()
    }
}

@Composable
private fun CardIcon(@DrawableRes icon: Int, label: String, enabled: Boolean, tint: Color? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(32.dp)) {
        Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(15.dp), tint = tint ?: MaterialTheme.colorScheme.primary)
    }
}
