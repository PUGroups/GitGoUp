package com.gitpusher.app.core

/**
 * Deletes [path] (a file, or a folder with everything in it), or moves it to [newPath], as one commit
 * on [branch]. File contents are reused, nothing is uploaded. Returns the number of files changed.
 */
fun changePath(api: GitHubApi, base: String, branch: String, path: String, newPath: String?, message: String): Int {
    val head = api.get("$base/git/ref/heads/${encodeRef(branch)}")["object"].asJsonObject["sha"].asString
    val tree = api.get("$base/git/commits/$head")["tree"].asJsonObject["sha"].asString
    val listing = api.get("$base/git/trees/$tree?recursive=1")
    if (listing["truncated"]?.asBoolean == true) throw ApiException(0, "Repository tree is too large")
    val files = listing["tree"].asJsonArray.map { it.asJsonObject }.filter { it["type"].asString != "tree" }
    fun inside(file: String, root: String) = file == root || file.startsWith("$root/")

    val chosen = files.filter { inside(it["path"].asString, path) }
    if (chosen.isEmpty()) throw ApiException(404, "Not found on this branch: $path")
    if (newPath != null && files.any { inside(it["path"].asString, newPath) || newPath.startsWith(it["path"].asString + "/") })
        throw ApiException(422, "Already exists: $newPath")

    val entries = ArrayList<Map<String, Any?>>()
    chosen.forEach {
        val old = it["path"].asString
        val mode = it["mode"].asString
        val type = it["type"].asString
        entries.add(mapOf("path" to old, "mode" to mode, "type" to type, "sha" to null))
        if (newPath != null) entries.add(mapOf("path" to newPath + old.removePrefix(path), "mode" to mode, "type" to type, "sha" to it["sha"].asString))
    }
    val newTree = api.post("$base/git/trees", mapOf("base_tree" to tree, "tree" to entries))["sha"].asString
    val commit = api.post("$base/git/commits", mapOf("message" to message, "tree" to newTree, "parents" to listOf(head)))["sha"].asString
    // Not forced: GitHub refuses if the branch moved meanwhile.
    api.call("PATCH", "$base/git/refs/heads/${encodeRef(branch)}", mapOf("sha" to commit, "force" to false))
    return chosen.size
}
