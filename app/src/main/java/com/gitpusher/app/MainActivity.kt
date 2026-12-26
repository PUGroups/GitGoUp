package com.gitpusher.app

import androidx.compose.ui.layout.onSizeChanged
import android.widget.Toast
import android.content.ClipData
import androidx.compose.ui.text.style.TextOverflow
import android.content.ClipboardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.ui.draw.blur
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay
import androidx.compose.ui.res.painterResource
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.os.Build
import com.gitpusher.app.core.Mode
import com.gitpusher.app.core.PlannedFile

private val muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val accent: Color @Composable get() = MaterialTheme.colorScheme.primary

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        vm.checkStorage()
    }

    /** The icon wanted by the current theme. It is applied only when the app goes to the background, because changing it kills the app on some phones. */
    private var iconDark: Boolean? = null

    override fun onStop() {
        super.onStop()
        iconDark?.let { if (!isChangingConfigurations) ThemeIcon.set(this, it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val system = isSystemInDarkTheme()
            val pal = palFor(
                when (vm.theme) {
                    ThemeMode.SYSTEM -> if (system) 1 else 2
                    ThemeMode.AMOLED -> 0
                    ThemeMode.DARK -> 1
                    ThemeMode.LIGHT -> 2
                },
                vm.themeColor,
            )
            val dark = !pal.light
            val scheme = schemeOf(pal)
            SideEffect {
                iconDark = dark
                // Keep the system bars readable in both themes.
                window.statusBarColor = scheme.background.toArgb()
                window.navigationBarColor = scheme.background.toArgb()
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(
                colorScheme = scheme,
                // Pixel style: large soft corners.
                shapes = Shapes(extraSmall = RoundedCornerShape(20.dp), small = RoundedCornerShape(20.dp), medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp)),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides if (vm.arabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    // The app is blurred behind any open dialog (Android 12+; ignored on older phones).
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize().wallpaper().then(if (Glass.open.isEmpty()) Modifier else Modifier.blur(16.dp))) { Screen(vm) }
                    }
                }
            }
        }
    }
}

private enum class AppTab(@DrawableRes val icon: Int, val ar: String, val en: String) {
    ACCOUNT(R.drawable.gh_person, "الحساب", "Account"),
    REPO(R.drawable.gh_repo, "المستودع", "Repo"),
    PUSH(R.drawable.gh_upload, "الرفع", "Push"),
    EDIT(R.drawable.gh_file, "الإدارة", "Manage"),
    ACTIONS(R.drawable.gh_commit, "البناء", "Actions"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Screen(vm: MainViewModel) {
    var confirmPush by remember { mutableStateOf(false) }
    // The secret: tapping the selected Push tab again starts the upload, with a star flying out of it.
    var starKey by remember { mutableStateOf(0) }
    var secretNote by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(AppTab.REPO) }
    // The Push tab has two steps: choosing files, then sending them. The step is kept in the view model, so it stays as left.
    val signedIn = vm.login != null
    // The bar is hidden while typing, so it does not take space above the keyboard.
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focus = LocalFocusManager.current
    BackHandler(enabled = signedIn && tab != AppTab.REPO) { tab = AppTab.REPO }

    // The whole screen is recorded while the side panel is open, for its frosted background.
    val screen = rememberGraphicsLayer()
    val wallpaper = rememberWallpaper()
    Column(
        Modifier.fillMaxSize()
            .drawWithContent {
                if (vm.sideOpen) {
                    screen.record {
                        wallpaper(Offset.Zero)
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(screen)
                } else drawContent()
            }
            .safeDrawingPadding()
    ) {
        // The editor needs the height while the keyboard is open.
        // The header floats over the page: its background is see-through and the page scrolls under it.
        val headerShown = !(typing && tab == AppTab.EDIT && signedIn)
        var headerHeight by remember { mutableStateOf(0.dp) }
        val density = LocalDensity.current
        val barShown = signedIn && !typing
        val inset = if (barShown) BAR_SPACE else 0.dp
        val topInset = if (headerShown) headerHeight else 0.dp
        // What is behind the floating bar is recorded, so the bar can draw it again blurred.
        val behind = rememberGraphicsLayer()
        var behindAt by remember { mutableStateOf(Offset.Zero) }
        Box(Modifier.weight(1f)) {
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { behindAt = it.positionInRoot() }
                .drawWithContent {
                    behind.record {
                        wallpaper(behindAt)
                        this@drawWithContent.drawContent()
                    }
                    // Only the content goes on screen: the window's own background shows through.
                    drawContent()
                }
                // A swipe from the side the panel lives on opens it. Rows that scroll sideways keep their own swipes.
                .pointerInput(signedIn, vm.arabic) {
                    if (!signedIn) return@pointerInput
                    var travelled = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { travelled = 0f },
                        onDragEnd = { if ((if (vm.arabic) -travelled else travelled) > 80.dp.toPx()) vm.openSide() },
                    ) { _, amount -> travelled += amount }
                }
        ) {
        CompositionLocalProvider(LocalBarInset provides inset, LocalTopInset provides topInset) {
            if (!signedIn) Page {
                SavedSession(vm)
                Account(vm)
                CoffeeButton(vm)
            } else AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val side = if (targetState.ordinal > initialState.ordinal) AnimatedContentTransitionScope.SlideDirection.Start
                    else AnimatedContentTransitionScope.SlideDirection.End
                    (slideIntoContainer(side, tween(260)) { it / 5 } + fadeIn(tween(260))) togetherWith
                        (slideOutOfContainer(side, tween(200)) { it / 5 } + fadeOut(tween(150)))
                },
                label = "tab",
            ) { current ->
                when (current) {
                    AppTab.ACCOUNT -> Page {
                        CoffeeButton(vm)
                        Account(vm)
                    }
                    AppTab.REPO -> Page { Repository(vm) }
                    AppTab.PUSH -> Column(Modifier.fillMaxSize().padding(top = LocalTopInset.current)) {
                        // The room for the header is already taken above; the pages inside must not add it again.
                        CompositionLocalProvider(LocalTopInset provides 0.dp) {
                        val count = (vm.fileList?.files?.size ?: 0) + vm.added.size
                        StepSwitch(
                            listOf(
                                R.drawable.gh_file_added to vm.t("الملفات", "Files") + if (count > 0) " ($count)" else "",
                                R.drawable.gh_upload to vm.t("الإرسال", "Send"),
                            ),
                            selected = if (vm.sending) 1 else 0,
                        ) { focus.clearFocus(); vm.sending = it == 1 }
                        AnimatedContent(
                            targetState = vm.sending, modifier = Modifier.weight(1f),
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "step",
                        ) { send ->
                            if (send) PushPage(vm, onOpen = { tab = it }, onFiles = { vm.sending = false }, onConfirm = { secretNote = false; confirmPush = true })
                            else Page {
                                StorageCard(vm)
                                ZipFile(vm)
                                ExtraFiles(vm)
                                if (vm.hasFiles) Method(vm)
                                Button(onClick = { vm.sending = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                    IconLabel(R.drawable.gh_upload, vm.t("التالي: الإرسال", "Next: send"))
                                }
                            }
                        }
                        }
                    }
                    AppTab.ACTIONS -> Page { ActionsScreen(vm) }
                    AppTab.EDIT -> EditorScreen(vm, LocalBarInset.current, LocalTopInset.current)
                }
            }
        }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = barShown, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            val count = (vm.fileList?.files?.size ?: 0) + vm.added.size
            BubbleBar(
                AppTab.values().map { item ->
                    val badge = if (item != AppTab.PUSH) null
                    else if (vm.busy) "…" else if (count > 999) "999+" else if (count > 0) "$count" else if (vm.sendTag) "1" else null
                    BubbleItem(item.icon, vm.t(item.ar, item.en), badge)
                },
                selected = tab.ordinal, behind = behind, behindAt = { behindAt },
            ) {
                focus.clearFocus()
                if (it == tab.ordinal && tab == AppTab.PUSH) {
                    if (!vm.busy && !vm.reading && (vm.hasFiles || vm.sendTag)) {
                        starKey++
                        secretNote = true
                        confirmPush = true
                    } else Toast.makeText(context, vm.t("اختر ملفات أولًا ثم اضغط مرة أخرى", "Choose files first, then tap again"), Toast.LENGTH_SHORT).show()
                } else {
                    val next = AppTab.values()[it]
                    // Choosing Push always opens its first step, Files.
                    if (next == AppTab.PUSH) vm.sending = false
                    tab = next
                }
            }
        }
        if (headerShown) Box(
            Modifier.align(Alignment.TopCenter).onSizeChanged { headerHeight = with(density) { it.height.toDp() } }
                .padding(horizontal = 12.dp, vertical = 8.dp).blurGlass(behind, { behindAt }, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 8.dp),
        ) { Header(vm) }
        }
    }
    if (vm.sideOpen && signedIn) RepoSideList(vm, screen) { vm.sideOpen = false }
    // Drawn over the tabs, so they keep their state underneath.
    AnimatedVisibility(visible = vm.downloadsOpen, enter = slideInVertically { it / 6 } + fadeIn(), exit = slideOutVertically { it / 6 } + fadeOut()) {
        DownloadsPage(vm)
    }
    ConflictHost(vm)
    UpdateHost(vm)
    val storage = rememberStorageAccess()
    if (vm.askStorage && !storage.granted) AppDialog(
        icon = R.drawable.gh_key, tone = Color(0xFFF5A524),
        title = vm.t("إذن التخزين مطلوب", "Storage access needed"),
        message = vm.t(
            "يحتاجه التطبيق لاختيار الملفات والمجلدات ولحفظ التنزيلات. اضغط منح الإذن، وفعّل السماح، ثم ارجع وأعد العملية.",
            "The app needs it to pick files and folders and to save downloads. Press Grant, allow access, come back and try again.",
        ),
        confirm = vm.t("منح الإذن", "Grant"), onConfirm = { vm.askStorage = false; storage.request() },
        cancel = vm.t("لاحقًا", "Later"), onDismiss = { vm.askStorage = false },
    )
    if (confirmPush) {
        val force = vm.hasZip && vm.mode == Mode.FORCE
        val typed = vm.repo.trim().removePrefix("https://github.com/").trimEnd('/').removeSuffix(".git")
        val target = if ('/' in typed) typed else "${vm.login.orEmpty()}/$typed"
        val count = (vm.fileList?.files?.size ?: 0) + vm.added.size
        // Each value is isolated so that it keeps its direction inside Arabic text.
        fun ltr(text: String) = "\u2066$text\u2069"
        val lines = buildList {
            add(vm.t("المستودع: ", "Repository: ") + ltr(target))
            add(vm.t("الفرع: ", "Branch: ") + ltr(vm.branch.trim().ifEmpty { "main" }))
            if (count > 0) add(vm.t("عدد الملفات: ", "Files: ") + count)
            if (vm.sendTag) add(vm.t("التاغ: ", "Tag: ") + ltr(vm.tag.trim()))
            add("")
            if (vm.newRepo) add(vm.t("سيُنشأ مستودع جديد.", "A new repository will be created."))
            if (force) add(vm.t("رفع إجباري: يُمسح تاريخ الفرع ولا يمكن التراجع!", "Force push: the branch history is erased and cannot be undone!"))
            else if (vm.deleteMissing && vm.hasZip) add(vm.t("تُحذف من المستودع الملفات غير الموجودة في zip!", "Files missing from the zip are deleted from the repository!"))
            else if (count > 0) add(vm.t("الملفات التي تحمل الاسم نفسه ستُستبدل.", "Files with the same name will be replaced."))
            add(vm.t("تأكد من اسم المستودع قبل المتابعة.", "Check the repository name before you continue."))
        }
        val risky = force || (vm.deleteMissing && vm.hasZip)
        AppDialog(
            icon = R.drawable.gh_alert, tone = if (risky) MaterialTheme.colorScheme.error else Color(0xFFF5A524),
            title = if (force) vm.t("رفع إجباري", "Force push") else vm.t("تأكيد الرفع", "Confirm upload"),
            message = lines.joinToString("\n"),
            glowing = if (secretNote) vm.t("لم تخطئ يا صديقي، لقد اكتشفت سرًا رائعًا", "You did not make a mistake, my friend. You found a wonderful secret") else null,
            confirm = vm.t("ارفع", "Upload"), onConfirm = { confirmPush = false; secretNote = false; tab = AppTab.PUSH; vm.sending = true; vm.push() }, // the Send step scrolls down to the progress itself
            cancel = vm.t("إلغاء", "Cancel"), onDismiss = { confirmPush = false; secretNote = false },
        )
    }
    // After the dialog, so the stars are drawn above it.
    FlyingStar(starKey)
    vm.error?.let { message ->
        AppDialog(
            icon = R.drawable.gh_alert, tone = MaterialTheme.colorScheme.error,
            title = vm.t("تنبيه", "Heads up"), message = message,
            confirm = vm.t("حسنًا", "OK"), onConfirm = { vm.error = null }, onDismiss = { vm.error = null },
        )
    }
}

/** Room taken by the floating bar at the bottom of the screen. */
private val BAR_SPACE = 88.dp
private val LocalBarInset = compositionLocalOf { 0.dp }
/** Room taken by the floating header at the top of the screen. */
private val LocalTopInset = compositionLocalOf { 0.dp }

@Composable
private fun Page(scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(top = LocalTopInset.current, bottom = LocalBarInset.current), // the last item can scroll above the floating bar
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
    )
}

@Composable
private fun PushPage(vm: MainViewModel, onOpen: (AppTab) -> Unit, onFiles: () -> Unit, onConfirm: () -> Unit) {
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    // Show the progress bar and console when an operation starts, and the result links when it ends.
    // Not on every log line, so the user can still scroll up while it runs.
    LaunchedEffect(vm.busy, vm.result) {
        if (vm.busy || vm.result != null) {
            focus.clearFocus()
            delay(250) // lets the new card be measured
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
    Page(scroll) {
        Section(vm.t("جاهز للإرسال", "Ready to send"), R.drawable.gh_upload, vm.t("راجع ثم ارفع، واضغط أي سطر لتعديله", "Check, then upload. Tap a line to change it")) {
            SummaryRow(vm, vm.t("المستودع", "Repository"), R.drawable.gh_repo, vm.repo.ifBlank { vm.t("اختر مستودعًا", "Choose a repository") }) { vm.openSide() }
            var pickBranch by remember { mutableStateOf(false) }
            SummaryRow(vm, vm.t("الفرع", "Branch"), R.drawable.gh_branch, vm.branch.ifBlank { "main" }) { if (vm.repo.isBlank()) vm.openSide() else pickBranch = true }
            if (pickBranch) BranchSheet(vm) { pickBranch = false }
            val zip = vm.fileList?.files?.size ?: 0
            SummaryRow(
                vm, vm.t("الملفات", "Files"), R.drawable.gh_file,
                if (!vm.hasFiles) vm.t("بلا ملفات", "No files") else vm.t("ZIP: $zip · مضافة: ${vm.added.size}", "ZIP: $zip · added: ${vm.added.size}"),
            ) { onFiles() }
            if (vm.hasFiles) SummaryRow(
                vm, vm.t("الطريقة", "Method"), R.drawable.gh_commit,
                when (vm.mode) {
                    Mode.UPDATE -> vm.t("تحديث ذكي", "Smart update") + if (vm.deleteMissing && vm.hasZip) vm.t(" · مع حذف المفقود", " · deletes missing") else ""
                    Mode.ADD -> vm.t("إضافة ملفات جديدة", "Add new files only")
                    Mode.FORCE -> vm.t("رفع إجباري", "Force push")
                },
            ) { onFiles() }
        }
        TagCard(vm)
        // Ask once for notifications, so the end of the build can be reported.
        val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        LaunchedEffect(vm.busy) {
            if (vm.busy && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // One full-width button per row, so labels never break on narrow screens or large fonts.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val ready = !vm.busy && !vm.reading && (vm.hasFiles || vm.sendTag)
            OutlinedButton(
                onClick = vm::preview, enabled = ready && vm.hasFiles && vm.mode != Mode.FORCE,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { IconLabel(R.drawable.gh_eye, vm.t("معاينة", "Preview")) }
            Button(
                onClick = onConfirm,
                enabled = ready, modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                when {
                    !vm.hasFiles && vm.sendTag -> IconLabel(R.drawable.gh_tag, vm.t("أرسل التاغ فقط", "Send tag only"))
                    vm.sendTag -> IconLabel(R.drawable.gh_upload, vm.t("ارفع الملفات + التاغ", "Push files + tag"))
                    else -> IconLabel(R.drawable.gh_upload, vm.t("ارفع الملفات", "Push files"))
                }
            }
        }
        Status(vm)
        if (vm.result != null) OutlinedButton(onClick = { onOpen(AppTab.ACTIONS) }, modifier = Modifier.fillMaxWidth()) {
            IconLabel(R.drawable.gh_commit, vm.t("متابعة البناء والإصدارات", "Follow build and releases"))
        }
    }
}

/** One line of the summary; tapping it opens the place where it is edited. */
@Composable
private fun SummaryRow(vm: MainViewModel, label: String, @DrawableRes icon: Int, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tile(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(38.dp).background(accent.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) { Glyph(icon, tint = accent, size = 20.dp) }
        Column(Modifier.weight(1f)) {
            Text(label, color = muted, fontSize = 11.sp)
            Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.background(accent.copy(alpha = 0.14f), CircleShape).padding(horizontal = 12.dp, vertical = 5.dp)) {
            Text(vm.t("تعديل", "Edit"), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        HorizontalDivider(Modifier.weight(1f))
    }
}

@Composable
internal fun Section(title: String, @DrawableRes icon: Int, hint: String? = null, expanded: Boolean? = null, onToggle: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(28.dp), MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.then(if (onToggle != null) Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onToggle) else Modifier),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Glyph(icon, tint = MaterialTheme.colorScheme.primary, size = 22.dp)
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (hint != null) Text(hint, color = muted, fontSize = 12.sp)
                }
                if (expanded != null) Glyph(if (expanded) R.drawable.gh_up else R.drawable.gh_down, muted, 24.dp)
            }
            if (expanded != false) content()
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, lines: Int = 1) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = lines == 1, minLines = lines)
}

@Composable
private fun Toggle(title: String, hint: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title)
            if (hint != null) Text(hint, color = muted, fontSize = 12.sp)
        }
        Switch(checked, onChange)
    }
}

/** Opens Chrome when it is installed, otherwise the default browser. */
private fun openInChrome(context: Context, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    return try {
        context.startActivity(Intent(intent).setPackage("com.android.chrome")); true
    } catch (e: ActivityNotFoundException) {
        try { context.startActivity(intent); true } catch (e2: ActivityNotFoundException) { false }
    }
}

private fun copyAndOpen(context: Context, vm: MainViewModel, code: String, url: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("GitHub code", code))
    if (!openInChrome(context, url)) vm.error = url
}

@Composable
private fun Account(vm: MainViewModel) {
    val login = vm.login
    if (login != null) {
        Section(vm.t("حساب GitHub", "GitHub account"), R.drawable.gh_mark) {
            val green = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF8FD19A) else Color(0xFF1F7A3D)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(vm.avatarUrl, R.drawable.gh_person, Modifier.size(44.dp).clip(CircleShape))
                Column(Modifier.weight(1f)) {
                    Text("@$login", fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Glyph(R.drawable.gh_check, tint = green, size = 12.dp)
                        Text(vm.t("متصل", "Connected"), color = green, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = vm::logout, enabled = !vm.busy) { IconLabel(R.drawable.gh_sign_out, vm.t("خروج", "Log out")) }
            }
        }
    } else {
        LoginOption(vm)
        TokenOption(vm)
    }
    ConnectionBackup(vm)
    AppearanceCard(vm)
    UpdateCard(vm)
    DeveloperCard(vm)
}

@Composable
private fun LoginOption(vm: MainViewModel) {
    val context = LocalContext.current
    val code = vm.device
    LaunchedEffect(code?.deviceCode) {
        if (code != null && vm.openedCode != code.deviceCode) {
            vm.openedCode = code.deviceCode
            copyAndOpen(context, vm, code.userCode, code.url)
        }
    }
    Section(vm.t("١. تسجيل الدخول", "1. Login"), R.drawable.gh_mark) {
        if (code == null) {
            Text(vm.t("تُفتح صفحة GitHub في Chrome لتوافق على التحكم في مستودعاتك.", "GitHub opens in Chrome so you can approve access to your repositories."), color = muted, fontSize = 13.sp)
            if (vm.builtInClientId.isEmpty()) Field("OAuth Client ID", vm.clientId, { vm.clientId = it })
            Button(onClick = vm::startLogin, enabled = !vm.signingIn, modifier = Modifier.fillMaxWidth()) { IconLabel(R.drawable.gh_mark, "Login with GitHub") }
        } else {
            Text(vm.t("نُسخ الرمز. الصقه في صفحة GitHub ثم اضغط Authorize وارجع إلى هنا.", "The code is copied. Paste it on the GitHub page, press Authorize, then come back."))
            Text(code.userCode, fontSize = 32.sp, fontFamily = FontFamily.Monospace, color = accent, modifier = Modifier.align(Alignment.CenterHorizontally))
            Button(onClick = { copyAndOpen(context, vm, code.userCode, code.url) }, modifier = Modifier.fillMaxWidth()) {
                Text(vm.t("فتح Chrome مجددًا", "Open Chrome again"))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(vm.t("بانتظار الموافقة…", "Waiting for approval…"), Modifier.weight(1f).padding(horizontal = 10.dp))
                TextButton(onClick = vm::cancelLogin) { Text(vm.t("إلغاء", "Cancel")) }
            }
        }
    }
}

@Composable
private fun TokenOption(vm: MainViewModel) {
    val context = LocalContext.current
    // Deliberately not rememberSaveable: the token must not end up in saved instance state.
    var token by remember { mutableStateOf("") }
    fun create(url: String) { if (!openInChrome(context, url)) vm.error = url }
    Section(vm.t("٢. التوكن", "2. Token"), R.drawable.gh_key) {
        OutlinedTextField(
            token, { token = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(vm.t("الصق التوكن هنا", "Paste your token")) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        )
        Button(onClick = { vm.signInWithToken(token) }, enabled = !vm.signingIn, modifier = Modifier.fillMaxWidth()) {
            Text(vm.t("دخول بالتوكن", "Connect with token"))
        }
        Text(vm.t("ليس لديك توكن؟ أنشئه ثم انسخه والصقه أعلاه.", "No token yet? Create one, copy it, and paste it above."), color = muted, fontSize = 13.sp)
        OutlinedButton(onClick = { create("https://github.com/settings/tokens/new?scopes=repo,workflow,delete_repo&description=GitGoUp") }, modifier = Modifier.fillMaxWidth()) {
            Text(vm.t("بناء توكن كلاسيك", "Create classic token"))
        }
        OutlinedButton(onClick = { create("https://github.com/settings/personal-access-tokens/new") }, modifier = Modifier.fillMaxWidth()) {
            Text(vm.t("بناء توكن Fine-grained", "Create fine-grained token"))
        }
        Text(vm.t("للتوكن Fine-grained: فعّل Contents و Workflows بصلاحية Read and write.", "Fine-grained: grant Contents and Workflows read and write."), color = muted, fontSize = 12.sp)
    }
}

/** A large, obvious button that opens and closes a section. */
@Composable
private fun Expander(@DrawableRes icon: Int, title: String, hint: String, open: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(14.dp)) {
        Glyph(icon, size = 20.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(hint, fontSize = 12.sp)
        }
        Glyph(if (open) R.drawable.gh_up else R.drawable.gh_down)
    }
}

/**
 * The owner is a fixed prefix, so only the repository name is edited. Pasting "owner/name" or a link
 * still switches to another owner; clearing the name goes back to the signed in account.
 */
@Composable
private fun RepoNameField(vm: MainViewModel) {
    val login = vm.login
    if (login == null) {
        Field("owner/name", vm.repo, vm::editRepo)
        return
    }
    val full = vm.repo.removePrefix("https://github.com/").removePrefix("http://github.com/")
    val owner = if ('/' in full) full.substringBefore('/') else login
    val name = if ('/' in full) full.substringAfter('/') else full
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OutlinedTextField(
            name,
            { typed ->
                val text = typed.removePrefix("https://github.com/").removePrefix("http://github.com/")
                vm.editRepo(if (text.isEmpty()) "" else if ('/' in text) text else "$owner/$text")
            },
            Modifier.fillMaxWidth(),
            label = { Text(vm.t("اسم المستودع", "Repository name")) },
            prefix = { Text("$owner/", color = muted) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        )
    }
}

@Composable
private fun Repository(vm: MainViewModel) {
    var request by remember { mutableStateOf<RepoRequest?>(null) }
    var advanced by remember { mutableStateOf(false) }
    Section(vm.t("المستودع", "Repository"), R.drawable.gh_repo, vm.t("أين سترفع ملفاتك", "Where your files will go")) {
        RepoNameField(vm)
        if (!vm.newRepo) vm.repoInfo?.let { info ->
            RepoStats(vm, info) { request = RepoRequest(it, info.fullName, info.isPrivate) }
        }
        RepoActionDialogs(vm, request) { request = null }
        if (!vm.newRepo && vm.repo.isNotBlank()) RepoZipButton(vm)
        if (!vm.newRepo && vm.repo.isNotBlank()) ManageButtons(vm)
        MyRepositories(vm)
        Toggle(vm.t("إنشاء مستودع جديد", "Create a new repository"), null, vm.newRepo) { vm.newRepo = it; vm.plan = null; vm.nameFromZip() }
        if (vm.newRepo) Toggle(vm.t("مستودع خاص", "Private repository"), null, vm.privateRepo) { vm.privateRepo = it }
        if (vm.newRepo) NewRepoPanel(vm)
        GroupTitle(vm.t("إعدادات الرفع", "Upload settings"))
        Field(vm.t("الفرع", "Branch"), vm.branch, vm::editBranch)
        if (!vm.newRepo && vm.repo.isNotBlank()) BranchButton(vm)
        Field(vm.t("رسالة الـ commit", "Commit message"), vm.message, { vm.message = it })
        Expander(R.drawable.gh_commit, vm.t("خيارات متقدمة", "Advanced options"), vm.t("اسم وبريد صاحب الـ commit", "Commit author name and email"), advanced) { advanced = !advanced }
        if (advanced) {
            Text(vm.t("اتركهما فارغين لاستخدام حسابك على GitHub.", "Leave empty to use your GitHub account."), color = muted, fontSize = 12.sp)
            Field(vm.t("اسم صاحب الـ commit (اختياري)", "Author name (optional)"), vm.authorName, { vm.authorName = it })
            Field(vm.t("البريد (اختياري)", "Author email (optional)"), vm.authorEmail, { vm.authorEmail = it })
        }
    }
}

@Composable
private fun ZipFile(vm: MainViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::loadZip) }
    val storage = rememberStorageAccess()
    var choosing by remember { mutableStateOf(false) }
    if (choosing) FileChooser(
        vm, setOf("zip"), multiple = false, onDismiss = { choosing = false },
        onSystem = { choosing = false; picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
    ) { files -> choosing = false; vm.loadZip(android.net.Uri.fromFile(files.first())) }
    Section(vm.t("ملف المشروع (ZIP)", "Project file (ZIP)"), R.drawable.gh_zip, vm.t("ارفع مشروعًا كاملًا في ملف واحد", "A whole project in one file")) {
        OutlinedButton(
            onClick = {
                if (!storage.granted) vm.askStorage = true
                else choosing = true
            },
            enabled = !vm.busy, modifier = Modifier.fillMaxWidth(),
        ) { IconLabel(R.drawable.gh_zip, vm.zipName ?: vm.t("اختر ملف .zip", "Choose a .zip file")) }
        if (vm.zipName != null) TextButton(onClick = vm::clearZip, enabled = !vm.busy) { IconLabel(R.drawable.gh_x, vm.t("إزالة ملف zip", "Remove zip")) }
        vm.fileList?.let { list ->
            Text("${list.files.size} ${vm.t("ملف", "files")} · ${list.skipped} ${vm.t("مُتجاهَل", "skipped")}", color = accent)
            if (list.root.isNotEmpty()) Text(vm.t("أُزيل المجلد الجذر: ", "Root folder removed: ") + list.root, color = muted)
            Code(list.files.take(100).map { it.path } + if (list.files.size > 100) listOf("… +${list.files.size - 100}") else emptyList())
        }
    }
}

@Composable
private fun Code(lines: List<String>) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().heightIn(max = 160.dp).tile(RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()).padding(10.dp)) {
            Text(lines.joinToString("\n"), fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = muted)
        }
    }
}

@Composable
private fun Method(vm: MainViewModel) {
    Section(vm.t("طريقة الرفع", "Upload method"), R.drawable.gh_upload, vm.t("كيف تُعامل الملفات الموجودة", "What happens to existing files")) {
        listOf(
            Triple(Mode.UPDATE, vm.t("تحديث ذكي", "Smart update"), vm.t("يرفع المتغير والجديد ويحافظ على التاريخ", "Changed and new files, keeps history")),
            Triple(Mode.ADD, vm.t("إضافة ملفات جديدة", "Add new files only"), vm.t("لا يعدّل ولا يحذف شيئًا", "Never edits or deletes")),
            Triple(Mode.FORCE, vm.t("رفع إجباري", "Force push"), vm.t("يمسح تاريخ الفرع", "Erases the branch history")),
        ).forEach { (mode, title, hint) ->
            val select = { vm.mode = mode; vm.plan = null }
            val active = vm.mode == mode
            val danger = mode == Mode.FORCE
            val edge = if (!active) MaterialTheme.colorScheme.outlineVariant else if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).border(if (active) 2.dp else 1.dp, edge, shape)
                    .selectable(active, role = Role.RadioButton, onClick = select).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RadioButton(active, onClick = null)
                Column {
                    Text(title, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                    Text(hint, color = if (danger) MaterialTheme.colorScheme.error else muted, fontSize = 12.sp)
                }
            }
        }
        if (vm.mode == Mode.UPDATE) Toggle(vm.t("حذف الملفات غير الموجودة في الـ zip", "Delete files missing from the zip"), null, vm.deleteMissing) { vm.deleteMissing = it; vm.plan = null }
        Toggle(vm.t("إزالة المجلد الجذر", "Remove root folder"), null, vm.stripRoot, vm::changeStrip)
        Toggle(vm.t("تجاهل الملفات غير اللازمة", "Ignore junk files"), ".git, node_modules, __MACOSX, .DS_Store", vm.skipJunk, vm::changeJunk)
    }
}

@Composable
private fun TagCard(vm: MainViewModel) {
    Section(vm.t("التاغ والإصدار (اختياري)", "Tag and release (optional)"), R.drawable.gh_tag, vm.t("لنشر نسخة جديدة للمستخدمين", "To publish a new version")) {
        Toggle(vm.t("إرسال تاغ", "Send a tag"), vm.t("وحده أو مع الملفات", "On its own or with files"), vm.sendTag) { vm.sendTag = it }
        if (vm.sendTag) {
            Text(
                if (vm.hasFiles) vm.t("يوضع التاغ على الـ commit بعد رفع الملفات.", "The tag goes on the commit after the files are pushed.")
                else vm.t("بلا ملفات: يوضع التاغ على آخر commit في الفرع.", "No files: the tag goes on the latest commit of the branch."),
                color = accent, fontSize = 12.sp,
            )
            Field(vm.t("اسم التاغ مثل v1.0.0", "Tag, e.g. v1.0.0"), vm.tag, { vm.tag = it })
            Toggle(vm.t("إنشاء Release أيضًا", "Also create a Release"), vm.t("صفحة إصدار بعنوان ووصف", "A release page with title and notes"), vm.makeRelease) { vm.makeRelease = it }
            if (vm.makeRelease) {
                Field(vm.t("عنوان الإصدار (اختياري)", "Title (optional)"), vm.releaseName, { vm.releaseName = it })
                NotesField(vm, vm.releaseBody, { vm.releaseBody = it }, vm.t("وصف الإصدار", "Description"), lines = 5)
                Toggle(vm.t("إصدار تجريبي", "Pre-release"), null, vm.prerelease) { vm.prerelease = it }
                Toggle(vm.t("مسودة", "Draft"), null, vm.draft) { vm.draft = it }
            }
        }
    }
}

@Composable
private fun ExtraFiles(vm: MainViewModel) {
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.addFiles(it) }
    val enabled = !vm.busy && !vm.reading
    val storage = rememberStorageAccess()
    var browsing by remember { mutableStateOf(false) }
    if (browsing) FolderBrowser(vm, onDismiss = { browsing = false }) { browsing = false; vm.addDirectory(it) }
    var choosingFiles by remember { mutableStateOf(false) }
    if (choosingFiles) FileChooser(
        vm, emptySet(), multiple = true, onDismiss = { choosingFiles = false },
        onSystem = { choosingFiles = false; filePicker.launch(arrayOf("*/*")) },
    ) { files -> choosingFiles = false; vm.addFiles(files.map { android.net.Uri.fromFile(it) }) }
    Section(vm.t("إضافة ملفات ومجلدات", "Add files and folders"), R.drawable.gh_file_added, vm.t("وحدها أو مع ملف zip", "On their own or with the zip")) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { if (storage.granted) choosingFiles = true else vm.askStorage = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                IconLabel(R.drawable.gh_file_added, vm.t("ملفات", "Files"))
            }
            OutlinedButton(onClick = { if (storage.granted) browsing = true else vm.askStorage = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                IconLabel(R.drawable.gh_folder, vm.t("مجلد", "Folder"))
            }
        }
        if (vm.reading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Field(vm.t("المجلد الوجهة في المستودع (اختياري)", "Destination folder in repository (optional)"), vm.addedFolder, vm::editFolder)
        var browsingRepo by remember { mutableStateOf(false) }
        TextButton(onClick = { browsingRepo = true }, enabled = vm.repo.isNotBlank() && !vm.newRepo) {
            IconLabel(R.drawable.gh_repo, vm.t("تصفح المستودع واختيار المجلد", "Browse repository and pick folder"))
        }
        if (browsingRepo) RepoBrowser(vm) { browsingRepo = false }
        if (vm.added.isNotEmpty()) {
            // One row per added folder, then one per single file.
            val (inFolders, single) = vm.added.partition { '/' in it.name }
            inFolders.groupBy { it.name.substringBefore('/') }.forEach { (folder, files) ->
                AddedRow(vm, R.drawable.gh_folder, folder, "${files.size} ${vm.t("ملف", "files")} · ${sizeText(files.sumOf { it.data.size })}", enabled) {
                    vm.removeAddedFolder(folder)
                }
            }
            single.forEach { file -> AddedRow(vm, R.drawable.gh_file, file.name, sizeText(file.data.size), enabled) { vm.removeAdded(file) } }
        }
    }
}

@Composable
private fun AddedRow(vm: MainViewModel, @DrawableRes icon: Int, name: String, detail: String, enabled: Boolean, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, tint = accent)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(name)
            Text(detail, color = muted, fontSize = 12.sp)
        }
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(painterResource(R.drawable.gh_x), vm.t("إزالة", "Remove"), Modifier.size(16.dp))
        }
    }
}

private fun sizeText(bytes: Int) = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
}

@Composable
private fun Status(vm: MainViewModel) {
    vm.plan?.let { plan ->
        Section(vm.t("المعاينة", "Preview"), R.drawable.gh_eye) {
            Text(vm.t("جديد ${plan.add.size} · معدَّل ${plan.modified.size} · محذوف ${plan.delete.size} · مطابق ${plan.same.size}", "added ${plan.add.size} · modified ${plan.modified.size} · removed ${plan.delete.size} · unchanged ${plan.same.size}"))
            var diffOf by remember(plan) { mutableStateOf<PlannedFile?>(null) }
            if (plan.modified.isNotEmpty()) Text(vm.t("اضغط ملفًا معدلًا لرؤية الفرق:", "Tap a modified file to see its diff:"), color = muted, fontSize = 12.sp)
            plan.modified.take(80).forEach { file ->
                Row(Modifier.fillMaxWidth().clickable { diffOf = file }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(R.drawable.gh_file, tint = accent)
                    Text("\u2066${file.path}\u2069", Modifier.padding(horizontal = 10.dp), fontSize = 13.sp)
                }
            }
            diffOf?.let { DiffDialog(vm, it) { diffOf = null } }
            Code(plan.add.take(80).map { "+ ${it.path}" } + plan.delete.take(80).map { "- $it" })
        }
    }
    if (vm.busy || vm.logs.isNotEmpty()) ProgressCard(vm)
}
