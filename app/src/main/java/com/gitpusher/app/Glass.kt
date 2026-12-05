package com.gitpusher.app

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

/** The frosted look of the side panel, for dialogs. Blur needs Android 12; older phones keep a stronger tint. */
object Glass {
    /** The open dialogs, the last one on top. */
    val open = mutableStateListOf<Any>()
}

fun glass(color: Color): Color = color.copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.80f else 0.94f)

/** Registers a dialog while it is shown, and blurs it when another one opens above it. */
@Composable
fun glassModifier(): Modifier {
    val key = remember { Any() }
    DisposableEffect(key) {
        Glass.open.add(key)
        onDispose { Glass.open.remove(key) }
    }
    return if (Glass.open.contains(key) && Glass.open.last() !== key) Modifier.blur(14.dp, BlurredEdgeTreatment(RoundedCornerShape(24.dp))) else Modifier
}

/** A lighter shade behind the dialog, so the blurred screen still shows through it. Call inside the dialog. */
@Composable
fun LightDim() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setDimAmount(0.28f) }
}

@Composable
fun GlassAlert(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { LightDim(); confirmButton() },
        modifier = glassModifier(),
        dismissButton = dismissButton, icon = icon, title = title, text = text,
        containerColor = glass(MaterialTheme.colorScheme.surface),
    )
}
