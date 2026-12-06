package com.gitpusher.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** The launcher icon follows the theme: dark icon for the dark themes, light icon for the light one. */
object ThemeIcon {
    fun set(context: Context, dark: Boolean) {
        val manager = context.packageManager
        fun enable(name: String, on: Boolean) {
            val component = ComponentName(context, "com.gitpusher.app.$name")
            val wanted = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            val now = manager.getComponentEnabledSetting(component)
            val already = now == wanted || (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && on == (name == "IconDark"))
            if (!already) manager.setComponentEnabledSetting(component, wanted, PackageManager.DONT_KILL_APP)
        }
        // The new one is enabled first, so the app always keeps a launcher entry.
        if (dark) { enable("IconDark", true); enable("IconLight", false) } else { enable("IconLight", true); enable("IconDark", false) }
    }
}
