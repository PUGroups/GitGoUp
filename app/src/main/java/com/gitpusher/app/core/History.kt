package com.gitpusher.app.core

import com.google.gson.JsonObject
import java.net.URLEncoder

fun encodeRef(ref: String): String = ref.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

/** A later commit changed these files, so undoing automatically would lose work. */
class RevertConflict(val paths: List<String>) : Exception(paths.joinToString("\n"))

private class Entry(val sha: String, val mode: String, val type: String)

private fun GitHubApi.tree(base: String, commit: JsonObject): Map<String, Entry> {
    val listing = get("$base/git/trees/${commit["tree"].asJsonObject["sha"].asString}?recursive=1")
    if (listing["truncated"]?.asBoolean == true) throw ApiException(0, "Repository tree is too large")
    return listing["tree"].asJsonArray.map { it.asJsonObject }.filter { it["type"].asString != "tree" }
        .associate { it["path"].asString to Entry(it["sha"].asString, it["mode"].asString, it["type"].asString) }
}

private fun same(a: Entry?, b: Entry?) = a?.sha == b?.sha && a?.mode == b?.mode

/**
 * Adds a new commit on [branch] that undoes [sha]; history is never rewritten. Every file the commit
 * touched must still be as that commit left it, otherwise [RevertConflict] is thrown and nothing changes.
 */
fun revertCommit(api: GitHubApi, base: String, branch: String, sha: String): String {
    val commit = api.get("$base/git/commits/$sha")
    val parents = commit["parents"].asJsonArray
    if (parents.size() != 1) throw ApiException(0, if (parents.size() == 0) "The first commit cannot be reverted" else "Merge commits cannot be reverted here")
    val head = api.get("$base/git/ref/heads/${encodeRef(branch)}")["object"].asJsonObject["sha"].asString
    val headCommit = api.get("$base/git/commits/$head")
    val before = api.tree(base, api.get("$base/git/commits/${parents[0].asJsonObject["sha"].asString}"))
    val after = api.tree(base, commit)
    val now = api.tree(base, headCommit)

    val entries = ArrayList<Map<String, Any?>>()
    val conflicts = ArrayList<String>()
    for (path in (before.keys + after.keys).sorted()) {
        val old = before[path]
        if (same(old, after[path])) continue // not touched by this commit
        if (same(now[path], old)) continue // already undone
        if (!same(now[path], after[path])) { conflicts.add(path); continue }
        entries.add(
            if (old != null) mapOf("path" to path, "mode" to old.mode, "type" to old.type, "sha" to old.sha)
            else mapOf("path" to path, "mode" to "100644", "type" to "blob", "sha" to null)
        )
    }
    if (conflicts.isNotEmpty()) throw RevertConflict(conflicts)
    if (entries.isEmpty()) throw ApiException(0, "Nothing to revert")

    val tree = api.post("$base/git/trees", mapOf("base_tree" to headCommit["tree"].asJsonObject["sha"].asString, "tree" to entries))["sha"].asString
    val title = commit["message"].asString.lineSequence().first()
    val created = api.post("$base/git/commits", mapOf("message" to "Revert \"$title\"\n\nThis reverts commit $sha.", "tree" to tree, "parents" to listOf(head)))["sha"].asString
    // Not forced: GitHub refuses if the branch moved meanwhile.
    api.call("PATCH", "$base/git/refs/heads/${encodeRef(branch)}", mapOf("sha" to created, "force" to false))
    return created
}
