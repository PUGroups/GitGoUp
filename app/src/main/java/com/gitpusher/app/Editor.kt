package com.gitpusher.app

import androidx.compose.ui.draw.shadow
import com.gitpusher.app.core.changePath
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.gitpusher.app.core.ApiException
import com.gitpusher.app.core.TextFile
import com.gitpusher.app.core.findAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Base64

private const val MAX_BYTES = 300_000
private const val MAX_LINES = 6000
private const val HISTORY = 30

/** The open file. It lives in the view model, so changing tabs or rotating keeps unsaved edits. */
class EditorState {
    var path by mutableStateOf<String?>(null)
    var repo = ""
    var branch = ""
    var account = ""
    var sha = ""
    var file: TextFile? = null
    var text = ""
    var saved = ""
    var dirty by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var wrap by mutableStateOf(true)
    /** Raised when the text is replaced from outside the field. */
    var version by mutableStateOf(0)
    /** The folder shown by the file manager, and the "repo@branch" it belongs to. */
    var folder by mutableStateOf("")
    var folderOf = ""
    /** Raised on every change, so counters on screen follow the text. */
    var edits by mutableStateOf(0)
    val history = ArrayList<String>()
    private var remembered = 0L

    /** Keeps an undo point: always before a replace, otherwise at most one per pause in typing. */
    fun remember(previous: String, always: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!always && now - remembered < 1500) { remembered = now; return }
        remembered = now
        history.add(previous)
        if (history.size > HISTORY) history.removeAt(0)
    }

    fun change(value: String) { text = value; dirty = value != saved; edits++ }
    fun set(value: String) { change(value); version++ }
    fun close() { path = null; file = null; text = ""; saved = ""; dirty = false; history.clear(); version++ }
}

private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
private fun encodePath(path: String) = path.split('/').joinToString("/") { encode(it) }

private suspend fun open(vm: MainViewModel, path: String) {
    val state = vm.editor
    val repo = vm.repoName() ?: return
    val branch = vm.branch.trim().ifEmpty { "main" }
    state.loading = true
    try {
        val json = vm.withApi { api -> api.get("/repos/$repo/contents/${encodePath(path)}?ref=${encode(branch)}") }
        val tooBig = vm.t("الملف كبير على المحرر (الحد 300 كيلوبايت و6000 سطر)", "Too large for the editor (limit 300 KB, 6000 lines)")
        if (json["type"].asString != "file") throw IllegalStateException(vm.t("ليس ملفًا عاديًا", "Not a regular file"))
        if (json["size"].asLong > MAX_BYTES) throw IllegalStateException(tooBig)
        val file = TextFile.read(Base64.getMimeDecoder().decode(json["content"].asString))
            ?: throw IllegalStateException(vm.t("ملف غير نصي، لا يمكن تعديله", "Not a text file, it cannot be edited"))
        if (file.text.count { it == '\n' } >= MAX_LINES) throw IllegalStateException(tooBig)
        state.repo = repo; state.branch = branch; state.account = vm.login.orEmpty()
        state.sha = json["sha"].asString; state.file = file
        state.saved = file.text; state.history.clear()
        state.set(file.text)
        state.path = path
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        vm.error = e.message ?: e.javaClass.simpleName
    } finally {
        state.loading = false
    }
}

/** Runs in the process scope: leaving the tab does not cancel a commit half way. */
private fun commit(vm: MainViewModel, message: String, done: (String) -> Unit) {
    val state = vm.editor
    val file = state.file ?: return
    val path = state.path ?: return
    if (state.saving) return
    state.saving = true
    val text = state.text
    val repo = state.repo
    Uploads.scope.launch {
        try {
            val body = mapOf(
                "message" to message, "branch" to state.branch, "sha" to state.sha,
                "content" to Base64.getEncoder().encodeToString(file.bytes(text)),
            )
            val answer = vm.withApi { api -> api.call("PUT", "/repos/$repo/contents/${encodePath(path)}", body).asJsonObject }
            // The same file is still open: continue from the committed version.
            if (state.path == path && state.repo == repo) {
                state.sha = answer["content"].asJsonObject["sha"].asString
                state.saved = text
                state.dirty = state.text != text
            }
            val sha = answer["commit"].asJsonObject["sha"].asString
            BuildWatch.watch(vm.getApplication(), repo, sha = sha)
            done(sha)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            vm.error = if ((e as? ApiException)?.status == 409) vm.t(
                "تغير الملف على GitHub بعد فتحه. انسخ تعديلك، ثم أعد فتح الملف.",
                "The file changed on GitHub since you opened it. Copy your edit, then open it again.",
            ) else e.message ?: e.javaClass.simpleName
        } finally {
            state.saving = false
        }
    }
}

/** The whole branch in one request, grouped by folder. Null when GitHub cuts a very large tree short. */
private suspend fun loadTree(vm: MainViewModel): Map<String, List<RepoEntry>>? {
    val repo = vm.repoName() ?: return null
    val branch = vm.branch.trim().ifEmpty { "main" }
    val json = vm.withApi { api -> api.get("/repos/$repo/git/trees/${encode(branch)}?recursive=1") }
    if (json["truncated"]?.asBoolean == true) return null
    return json["tree"].asJsonArray.map { it.asJsonObject }
        .map { RepoEntry(it["path"].asString.substringAfterLast('/'), it["path"].asString, it["type"].asString == "tree", it["size"]?.asLong ?: 0) }
        .filter { it.isFolder || it.size >= 0 }
        .groupBy { it.path.substringBeforeLast('/', "") }
        .mapValues { (_, list) -> list.sortedWith(compareBy({ !it.isFolder }, { it.name.lowercase() })) }
}

/** Follows folders that hold nothing but one other folder. */
private fun deepest(tree: Map<String, List<RepoEntry>>, start: String): String {
    var path = start
    while (true) path = tree[path]?.singleOrNull()?.takeIf { it.isFolder }?.path ?: return path
}

/** The nearest folder above that has something to choose from. */
private fun above(tree: Map<String, List<RepoEntry>>?, path: String): String {
    var parent = path.substringBeforeLast('/', "")
    while (parent.isNotEmpty() && tree?.get(parent)?.singleOrNull()?.isFolder == true) parent = parent.substringBeforeLast('/', "")
    return parent
}

/** The management tab: browse the chosen branch, edit, rename or delete files and folders. */
@Composable
private fun Explorer(vm: MainViewModel, bottomInset: Dp, topInset: Dp, onEdit: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = vm.repoName()
    val branch = vm.branch.trim().ifEmpty { "main" }
    val place = "$repo@$branch"
    // The folder is remembered in the view model, so closing the editor returns to it.
    if (vm.editor.folderOf != place) { vm.editor.folderOf = place; vm.editor.folder = "" }
    val path = vm.editor.folder
    var tree by remember(place) { mutableStateOf<Map<String, List<RepoEntry>>?>(null) }
    var entries by remember(place) { mutableStateOf<List<RepoEntry>?>(null) }
    var loaded by remember(place) { mutableStateOf(false) }
    var error by remember(place) { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RepoEntry?>(null) }
    var renaming by remember { mutableStateOf<RepoEntry?>(null) }

    LaunchedEffect(place, attempt) {
        if (repo == null) return@LaunchedEffect
        error = null; loaded = false; entries = null
        try {
            tree = loadTree(vm)
            // A deleted or renamed folder: go up until one still exists.
            tree?.let { all -> while (vm.editor.folder.isNotEmpty() && vm.editor.folder !in all) vm.editor.folder = vm.editor.folder.substringBeforeLast('/', "") }
            loaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: e.javaClass.simpleName
        }
    }
    LaunchedEffect(path, loaded) {
        if (!loaded) return@LaunchedEffect
        val all = tree
        if (all != null) entries = all[path].orEmpty()
        else {
            // Very large repositories are listed one folder at a time.
            entries = null; error = null
            try {
                entries = vm.listRepo(path)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            }
        }
    }
    BackHandler(enabled = path.isNotEmpty()) { vm.editor.folder = above(tree, path) }

    fun change(entry: RepoEntry, newPath: String?, message: String) {
        val target = repo ?: return
        busy = true
        error = null
        // The process scope: leaving the tab does not cancel a commit half way.
        Uploads.scope.launch {
            try {
                vm.withApi { api -> changePath(api, "/repos/$target", branch, entry.path, newPath, message) }
                vm.plan = null
                attempt++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vm.error = e.message ?: e.javaClass.simpleName
            } finally {
                busy = false
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(top = topInset), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (repo == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(vm.t("اختر مستودعًا من تبويب المستودع أولًا", "Choose a repository in the Repo tab first"), color = scheme.onSurfaceVariant)
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.editor.folder = above(tree, path) }, enabled = path.isNotEmpty()) {
                Icon(painterResource(R.drawable.ic_back_turn), vm.t("المجلد الأعلى", "Parent folder"), Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                MovingText("$repo @ $branch")
                MovingText("/$path")
            }
            IconButton(onClick = { attempt++ }, enabled = !busy) {
                Icon(painterResource(R.drawable.gh_sync), vm.t("تحديث", "Refresh"), Modifier.size(18.dp))
            }
        }
        if (busy || vm.editor.loading || (entries == null && error == null)) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {
            Text(it, color = scheme.error)
            TextButton(onClick = { attempt++ }) { Text(vm.t("إعادة المحاولة", "Retry")) }
        }
        if (entries?.isEmpty() == true) Text(vm.t("لا توجد ملفات", "No files"), color = scheme.onSurfaceVariant)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = bottomInset),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(entries.orEmpty(), key = { it.path }) { entry ->
                // A chain of single folders is one row, such as src/main/java.
                val target = if (entry.isFolder) tree?.let { deepest(it, entry.path) } ?: entry.path else entry.path
                val label = if (path.isEmpty()) target else target.removePrefix("$path/")
                Row(
                    Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(14.dp), scheme.surface)
                        .clickable(enabled = entry.isFolder) { vm.editor.folder = target }.padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(if (entry.isFolder) R.drawable.gh_folder else R.drawable.gh_file, scheme.primary, 18.dp)
                    Text("\u2066$label\u2069", Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp), fontSize = 14.sp)
                    val free = !busy && !vm.busy && !vm.editor.loading
                    if (!entry.isFolder) IconButton(onClick = { onEdit(entry.path) }, enabled = free, modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.gh_pencil), vm.t("تعديل", "Edit"), Modifier.size(17.dp), tint = scheme.primary)
                    }
                    IconButton(onClick = { renaming = entry }, enabled = free, modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.ic_rename), vm.t("إعادة التسمية", "Rename"), Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { deleting = entry }, enabled = free, modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.gh_trash), vm.t("حذف", "Delete"), Modifier.size(17.dp), tint = scheme.error)
                    }
                }
            }
        }
    }

    deleting?.let { entry ->
        val count = tree?.values?.sumOf { list -> list.count { !it.isFolder && it.path.startsWith(entry.path + "/") } }
        AppDialog(
            icon = R.drawable.gh_alert, tone = MaterialTheme.colorScheme.error,
            title = if (entry.isFolder) vm.t("حذف المجلد", "Delete folder") else vm.t("حذف الملف", "Delete file"),
            message = "\u2066${entry.path}\u2069\n" +
                (if (entry.isFolder && count != null) vm.t("عدد الملفات داخله: $count\n", "Files inside: $count\n") else "") +
                vm.t("يُضاف commit بالحذف على الفرع $branch.", "A commit deleting it is added to $branch."),
            confirm = vm.t("حذف", "Delete"), onConfirm = { deleting = null; change(entry, null, "Delete ${entry.path}") },
            cancel = vm.t("إلغاء", "Cancel"), onDismiss = { deleting = null },
        )
    }
    renaming?.let { entry ->
        var name by remember(entry.path) { mutableStateOf(entry.name) }
        val clean = name.trim()
        val valid = clean.isNotEmpty() && clean != entry.name && clean != "." && clean != ".." && clean != ".git" && '/' !in clean && '\\' !in clean
        Sheet(vm.t("إعادة التسمية", "Rename"), { renaming = null }, vm.t("إلغاء", "Cancel")) {
            Text("\u2066${entry.path}\u2069", fontSize = 12.sp)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(vm.t("الاسم الجديد", "New name")) })
            Button(
                onClick = {
                    renaming = null
                    val parent = entry.path.substringBeforeLast('/', "")
                    val renamed = if (parent.isEmpty()) clean else "$parent/$clean"
                    change(entry, renamed, "Rename ${entry.path} to $renamed")
                },
                enabled = valid, modifier = Modifier.fillMaxWidth(),
            ) { Text(vm.t("تغيير الاسم ورفعه", "Rename and commit")) }
        }
    }
}

/** One left-to-right line that scrolls by itself when it does not fit. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MovingText(text: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text, Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE), maxLines = 1,
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One toolbar tile: icon above label, filled when its option is on. */
@Composable
private fun RowScope.Tool(icon: Int, label: String, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tone = when {
        !enabled -> scheme.outline
        selected -> scheme.onPrimary
        else -> scheme.primary
    }
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (selected && enabled) scheme.primary else scheme.surface)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Glyph(icon, tone, 18.dp)
        Text(label, color = tone, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun EditorScreen(vm: MainViewModel, bottomInset: Dp = 0.dp, topInset: Dp = 0.dp) {
    val state = vm.editor
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    var committing by remember { mutableStateOf(false) }
    // What to do once the user agrees to lose the unsaved edit.
    var discard by remember { mutableStateOf<(() -> Unit)?>(null) }
    var query by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(0) }
    var view by remember { mutableStateOf<CodeView?>(null) }

    // Another account must not see the previous account's open file.
    LaunchedEffect(vm.login) { if (state.path != null && state.account != vm.login) state.close() }

    fun find(): List<Int> = findAll(state.text, query, !matchCase)
    fun go(step: Int) {
        val found = find()
        if (found.isEmpty()) return
        current = Math.floorMod(current + step, found.size)
        view?.show(found[current], query.length)
    }
    fun leave(action: () -> Unit) { if (state.dirty) discard = action else action() }

    // No file open: the tab is the file manager.
    if (state.path == null) {
        Explorer(vm, bottomInset, topInset) { picked -> scope.launch { open(vm, picked) } }
        return
    }
    BackHandler { leave { state.close(); searching = false } }

    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp).padding(top = topInset, bottom = bottomInset), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val path = state.path
        // Four equal tiles that always fit, so none is scrolled out of sight.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tool(R.drawable.gh_folder, vm.t("الملفات", "Files")) { leave { state.close(); searching = false } }
            Tool(R.drawable.gh_search, vm.t("بحث", "Search"), enabled = path != null, selected = searching) {
                searching = !searching
                if (!searching) view?.search("", true)
            }
            Tool(R.drawable.gh_wrap, vm.t("التفاف", "Wrap"), enabled = path != null, selected = state.wrap) { state.wrap = !state.wrap }
            Tool(R.drawable.gh_undo, vm.t("تراجع", "Undo"), enabled = path != null) {
                if (state.history.isNotEmpty()) state.set(state.history.removeAt(state.history.lastIndex))
            }
        }
        if (state.loading || state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (path != null) {
            Row(
                Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(14.dp), scheme.surface).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "⁦${if (state.dirty) "* " else ""}${path.substringAfterLast('/')}⁩",
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    MovingText(path)
                    Text("⁦${state.repo} @ ${state.branch}⁩", fontSize = 11.sp, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(onClick = { committing = true }, enabled = state.dirty && !state.saving) { IconLabel(R.drawable.gh_commit, "Commit") }
            }
            // The editor keeps its size; the search panel floats over its top edge.
            Box(Modifier.fillMaxWidth().weight(1f).padding(bottom = 6.dp)) {
            // A new view per file; replaced text is pushed into it without losing the scroll position.
            key(path) {
                var shown by remember { mutableStateOf(-1) }
                AndroidView(
                    factory = { CodeView(it).also { created -> view = created } },
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color(0xFF0D1117)),
                    update = { editor ->
                        editor.fileName = path
                        editor.onChanged = { value -> state.remember(state.text); state.change(value) }
                        if (shown != state.version) {
                            shown = state.version
                            val x = editor.scrollX
                            val y = editor.scrollY
                            val cursor = editor.selectionStart
                            editor.load(state.text)
                            editor.setSelection(cursor.coerceIn(0, state.text.length))
                            editor.post { editor.scrollTo(x, y) }
                        }
                        editor.wrap(state.wrap)
                        editor.search(if (searching) query else "", !matchCase)
                    },
                )
            }

            if (searching) {
                val count = remember(query, matchCase, state.edits) { findAll(state.text, query, !matchCase).size }
                Column(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(6.dp)
                        .shadow(14.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(scheme.surfaceVariant)
                        .border(1.5.dp, scheme.primary.copy(alpha = 0.55f), RoundedCornerShape(18.dp)).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CompactField(
                            query, { query = it; current = 0; view?.search(it, !matchCase) }, vm.t("بحث", "Find"), R.drawable.gh_search,
                            Modifier.weight(1f), if (count == 0) "0" else "\u2066${minOf(current + 1, count)}/$count\u2069",
                        )
                        IconButton(onClick = { go(-1) }, enabled = count > 0, modifier = Modifier.size(36.dp)) { Glyph(R.drawable.gh_up, size = 18.dp) }
                        IconButton(onClick = { go(1) }, enabled = count > 0, modifier = Modifier.size(36.dp)) { Glyph(R.drawable.gh_down, size = 18.dp) }
                    }
                    CompactField(replacement, { replacement = it }, vm.t("استبدال بـ", "Replace with"), R.drawable.gh_sync, Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = matchCase, onClick = { matchCase = !matchCase; current = 0; view?.search(query, !matchCase) }, label = { Text("Aa", fontSize = 12.sp) })
                        OutlinedButton(
                            onClick = {
                                val found = find()
                                if (found.isEmpty()) return@OutlinedButton
                                current = current.coerceIn(0, found.lastIndex)
                                val at = found[current]
                                state.remember(state.text, always = true)
                                state.set(state.text.replaceRange(at, at + query.length, replacement))
                                // Continue after the replaced text, even if it contains the search term.
                                current = find().indexOfFirst { it >= at + replacement.length }.coerceAtLeast(0)
                            },
                            enabled = count > 0, modifier = Modifier.weight(1f).height(38.dp), contentPadding = PaddingValues(horizontal = 8.dp),
                        ) { Text(vm.t("استبدال", "Replace"), maxLines = 1, fontSize = 13.sp) }
                        Button(
                            onClick = {
                                val found = find()
                                if (found.isEmpty()) return@Button
                                state.remember(state.text, always = true)
                                state.set(state.text.replace(query, replacement, ignoreCase = !matchCase))
                                current = 0
                                Toast.makeText(context, vm.t("استُبدل: ", "Replaced: ") + found.size, Toast.LENGTH_SHORT).show()
                            },
                            enabled = count > 0, modifier = Modifier.weight(1f).height(38.dp), contentPadding = PaddingValues(horizontal = 8.dp),
                        ) { Text(vm.t("الكل", "All") + " ($count)", maxLines = 1, fontSize = 13.sp) }
                    }
                }
            }
            }
        }
    }

    discard?.let { action ->
        AppDialog(
            icon = R.drawable.gh_alert, tone = MaterialTheme.colorScheme.error,
            title = vm.t("تعديل غير محفوظ", "Unsaved changes"), message = vm.t("ستفقد تعديلاتك على هذا الملف.", "Your edits to this file will be lost."),
            confirm = vm.t("تجاهل", "Discard"), onConfirm = { discard = null; state.set(state.saved); action() },
            cancel = vm.t("إلغاء", "Cancel"), onDismiss = { discard = null },
        )
    }
    if (committing) {
        var message by remember { mutableStateOf("Update " + state.path.orEmpty().substringAfterLast('/')) }
        Sheet("Commit", { committing = false }, vm.t("إلغاء", "Cancel")) {
            Text("\u2066${state.repo} @ ${state.branch}\u2069", fontSize = 12.sp)
            OutlinedTextField(message, { message = it }, Modifier.fillMaxWidth(), label = { Text(vm.t("رسالة الـ commit", "Commit message")) })
            Button(
                onClick = {
                    committing = false
                    context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view?.windowToken, 0)
                    val app = context.applicationContext
                    commit(vm, message.trim()) { sha -> Toast.makeText(app, "Commit ${sha.take(7)}", Toast.LENGTH_LONG).show() }
                },
                enabled = message.isNotBlank(), modifier = Modifier.fillMaxWidth(),
            ) { Text(vm.t("حفظ ورفع", "Commit and push")) }
        }
    }
}

/** A small single line field for the search panel: 40dp tall, so the text is never cut. */
@Composable
private fun CompactField(value: String, onChange: (String) -> Unit, hint: String, icon: Int, modifier: Modifier = Modifier, suffix: String? = null) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    androidx.compose.foundation.text.BasicTextField(
        value, onChange,
        modifier.height(40.dp).clip(shape).background(scheme.surface).border(1.dp, scheme.outlineVariant, shape).padding(horizontal = 10.dp),
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = scheme.onSurface),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(scheme.primary),
        decorationBox = { inner ->
            Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Glyph(icon, scheme.onSurfaceVariant, 14.dp)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, color = scheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                    inner()
                }
                if (suffix != null) Text(suffix, fontSize = 12.sp, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        },
    )
}
