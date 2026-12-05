package com.gitpusher.app

import kotlinx.coroutines.delay
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.BackHandler
import android.os.Build
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The button in the Repo tab that opens the side list. */
@Composable
fun MyRepositories(vm: MainViewModel) {
    FilledTonalButton(onClick = vm::openSide, modifier = Modifier.fillMaxWidth()) {
        IconLabel(R.drawable.gh_repo, vm.t("مستودعاتي", "My repositories") + if (vm.repos.isEmpty()) "" else " (${vm.repos.size})")
    }
}

/** A full height panel on the start side: favorites first, tap a repository to select it. */
@Composable
fun RepoSideList(vm: MainViewModel, screen: GraphicsLayer, onClose: () -> Unit) {
    // An overlay in the same window, so the screen under the panel can be drawn blurred.
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val canBlur = Build.VERSION.SDK_INT >= 31
    val list = rememberLazyListState()
    // The repository just starred: the list follows it up.
    var starred by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    // The panel slides in when shown, and slides out before the dialog goes away.
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = !leaving
    val close = { leaving = true }
    LaunchedEffect(shown.currentState, shown.isIdle) { if (leaving && shown.isIdle && !shown.currentState) onClose() }
    val rtl = vm.arabic
    val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val scheme = MaterialTheme.colorScheme
    // Sorting is stable, so the others keep GitHub's "recently pushed" order.
    val found = vm.repos.filter { it.contains(search.trim(), ignoreCase = true) }.sortedByDescending { it in vm.favorites }
    val panel = (LocalConfiguration.current.screenWidthDp * 0.84f).dp.coerceAtMost(360.dp)
    BackHandler(onBack = close)
    LaunchedEffect(starred) {
        val name = starred ?: return@LaunchedEffect
        delay(220) // lets the row move to its new place first
        val index = vm.repos.filter { it.contains(search.trim(), ignoreCase = true) }.sortedByDescending { it in vm.favorites }.indexOf(name)
        if (index >= 0) list.animateScrollToItem(index)
        starred = null
    }
    run {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)).clickable(remember { MutableInteractionSource() }, indication = null, onClick = close)) {
            AnimatedVisibility(
                shown, Modifier.align(Alignment.CenterStart),
                enter = slideInHorizontally(tween(260)) { if (rtl) it else -it } + fadeIn(),
                exit = slideOutHorizontally(tween(200)) { if (rtl) it else -it } + fadeOut(),
            ) {
            Surface(
                // Taps on the panel itself must not reach the closing area behind it.
                Modifier.fillMaxHeight().width(panel)
                    .onGloballyPositioned { origin = it.positionInRoot() }
                    .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                    .drawBehind {
                        if (canBlur) {
                            blurred.renderEffect = BlurEffect(40f, 40f, TileMode.Clamp)
                            blurred.record { translate(-origin.x, -origin.y) { drawLayer(screen) } }
                            drawLayer(blurred)
                        }
                        drawRect(scheme.surface.copy(alpha = if (canBlur) 0.72f else 0.96f))
                    }
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    // Swiping back towards the edge closes the panel.
                    .pointerInput(rtl) {
                        var travelled = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { travelled = 0f },
                            onDragEnd = { if ((if (rtl) travelled else -travelled) > 80.dp.toPx()) close() },
                        ) { _, amount -> travelled += amount }
                    },
                color = Color.Transparent, contentColor = scheme.onSurface,
            ) {
                Column(Modifier.safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountRow(vm, close)
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(vm.t("مستودعاتي", "My repositories"), Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = vm::loadRepos, enabled = !vm.loadingRepos) {
                            Icon(painterResource(R.drawable.gh_sync), vm.t("تحديث القائمة", "Refresh list"), Modifier.size(18.dp))
                        }
                        IconButton(onClick = close) { Icon(painterResource(R.drawable.gh_x), vm.t("إغلاق", "Close"), Modifier.size(18.dp)) }
                    }
                    OutlinedTextField(
                        search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(vm.t("بحث", "Search")) }, leadingIcon = { Glyph(R.drawable.gh_search) },
                    )
                    if (vm.loadingRepos) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (found.isEmpty()) Text(vm.t("لا توجد نتائج", "No results"), color = scheme.onSurfaceVariant)
                    LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(found, key = { it }) { name ->
                            val selected = name.equals(vm.repo, ignoreCase = true)
                            val favorite = name in vm.favorites
                            Row(
                                Modifier.animateItem().fillMaxWidth()
                                    .background(if (selected) scheme.secondaryContainer else Color.Transparent, RoundedCornerShape(12.dp))
                                    .selectable(selected, role = Role.RadioButton) {
                                        vm.pickRepo(name)
                                        vm.newRepo = false
                                        close()
                                    }
                                    .padding(start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name.substringAfter('/'), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(name.substringBefore('/'), color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                                }
                                FavoriteStar(vm, name, favorite) { if (!favorite) starred = name }
                            }
                        }
                    }
                }
            }
            }
        }
        }
    }
}

/** Who is signed in, with a log out icon that asks first. */
@Composable
private fun AccountRow(vm: MainViewModel, onClose: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(vm.avatarUrl, R.drawable.gh_person, Modifier.size(44.dp).clip(CircleShape))
        Text("\u2066@${vm.login.orEmpty()}\u2069", Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = { asking = true }, enabled = !vm.busy) {
            Icon(painterResource(R.drawable.gh_sign_out), vm.t("تسجيل الخروج", "Log out"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
        }
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(vm.t("تسجيل الخروج؟", "Log out?")) },
        confirmButton = { TextButton(onClick = { asking = false; onClose(); vm.logout() }) { Text(vm.t("خروج", "Log out")) } },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(vm.t("إلغاء", "Cancel")) } },
    )
}

/** Filled amber in a soft circle when saved, an outline otherwise; it pops when switched on. */
@Composable
private fun FavoriteStar(vm: MainViewModel, name: String, favorite: Boolean, onToggle: () -> Unit) {
    val amber = Color(0xFFF5A524)
    val scale by animateFloatAsState(if (favorite) 1.15f else 1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium), label = "star")
    IconButton(onClick = { vm.toggleFavorite(name); onToggle() }) {
        Box(
            Modifier.size(34.dp).background(if (favorite) amber.copy(alpha = 0.16f) else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (favorite) R.drawable.ic_star_filled else R.drawable.ic_star_line),
                if (favorite) vm.t("إزالة من المفضلة", "Remove from favorites") else vm.t("حفظ في المفضلة", "Add to favorites"),
                Modifier.size(20.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                tint = if (favorite) amber else MaterialTheme.colorScheme.outline,
            )
        }
    }
}
