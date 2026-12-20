package com.gitpusher.app

import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** The app's alert box: a tinted header with a round icon, then the message and large buttons. */
@Composable
fun AppDialog(
    @DrawableRes icon: Int, tone: Color, title: String, message: String,
    confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, cancel: String? = null, glowing: String? = null,
) {
    val shape = RoundedCornerShape(28.dp)
    Dialog(onDismissRequest = onDismiss) {
        LightDim()
        Surface(glassModifier().fillMaxWidth().border(1.dp, tone.copy(alpha = 0.55f), shape), shape = shape, color = glass(MaterialTheme.colorScheme.surface), contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tone.copy(alpha = 0.28f), Color.Transparent))).padding(top = 24.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(72.dp).background(tone.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(52.dp).background(tone, CircleShape), contentAlignment = Alignment.Center) {
                            Glyph(icon, tint = MaterialTheme.colorScheme.surface, size = 26.dp)
                        }
                    }
                }
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                // Long error messages scroll instead of pushing the buttons off screen.
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 10.dp)) {
                    if (glowing != null) GlowingText(glowing)
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cancel != null) OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text(cancel) }
                    Button(
                        onClick = onConfirm, modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tone, contentColor = MaterialTheme.colorScheme.surface),
                    ) { Text(confirm, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** Shown above the login options: a retry button for the saved session, and a bar while connecting. */
@Composable
fun SavedSession(vm: MainViewModel) {
    if (!vm.hasSavedSession && !vm.signingIn) return
    val scheme = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(24.dp), scheme.secondaryContainer), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = scheme.onSecondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Glyph(R.drawable.gh_sync, size = 20.dp)
                Text(
                    when {
                        vm.signingIn && vm.hasSavedSession -> vm.t("جارٍ إعادة الاتصال…", "Reconnecting…")
                        vm.signingIn -> vm.t("جارٍ الاتصال…", "Connecting…")
                        else -> vm.t("لديك جلسة محفوظة", "You have a saved session")
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
            if (vm.signingIn) LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp))
            else Button(onClick = vm::retrySignIn, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                IconLabel(R.drawable.gh_sync, vm.t("إعادة الاتصال بالجلسة المحفوظة", "Reconnect saved session"))
            }
        }
    }
}

/** A line of text that glows: its golden halo breathes in and out. */
@Composable
fun GlowingText(text: String) {
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "glow").animateFloat(
        0.35f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "glowPulse",
    )
    val gold = Color(0xFFFFC53D)
    // Pale gold shines on dark glass; on light glass the letters turn deep amber so they stay readable.
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    Text(
        text, Modifier.fillMaxWidth().padding(bottom = 10.dp), textAlign = TextAlign.Center, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
        color = if (light) Color(0xFF8A4B00) else androidx.compose.ui.graphics.lerp(Color.White, gold, 0.55f),
        style = androidx.compose.ui.text.TextStyle(
            shadow = androidx.compose.ui.graphics.Shadow(gold.copy(alpha = pulse), androidx.compose.ui.geometry.Offset.Zero, 10f + 26f * pulse),
        ),
    )
}
