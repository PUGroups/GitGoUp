package com.gitpusher.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import java.io.File

class DownloadRecord(val path: String, val time: Long)

/** The finished downloads, newest first, kept between launches. */
object DownloadHistory {
    val items = mutableStateListOf<DownloadRecord>()
    private var loaded = false

    private fun prefs(context: Context) = context.getSharedPreferences("downloads", Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        // One "time<TAB>path" line per file; a name cannot hold a tab or a line break.
        prefs(context).getString("history", "").orEmpty().split('\n').forEach { line ->
            val time = line.substringBefore('\t').toLongOrNull()
            if (time != null) items.add(DownloadRecord(line.substringAfter('\t'), time))
        }
    }

    fun add(context: Context, file: File) {
        load(context)
        items.removeAll { it.path == file.absolutePath }
        items.add(0, DownloadRecord(file.absolutePath, System.currentTimeMillis()))
        while (items.size > 100) items.removeAt(items.lastIndex)
        store(context)
    }

    fun remove(context: Context, record: DownloadRecord) {
        items.remove(record)
        store(context)
    }

    /** Forgets the list only; the files stay on the phone. */
    fun clear(context: Context) {
        items.clear()
        store(context)
    }

    private fun store(context: Context) {
        prefs(context).edit().putString("history", items.joinToString("\n") { "${it.time}\t${it.path}" }).apply()
    }
}
