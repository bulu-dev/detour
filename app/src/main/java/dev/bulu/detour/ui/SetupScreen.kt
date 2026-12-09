package dev.bulu.detour.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.data.Store

/**
 * Shown on app start while the accessibility service is off. The steps tick off live when you come back
 * from the system settings; it stays until you tap "Done" (or "Later").
 */
@Composable
fun SetupScreen(serviceOn: Boolean, onChooseApps: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cfg by Store.config.collectAsStateWithLifecycle()
    val restricted = Build.VERSION.SDK_INT >= 33

    Surface(Modifier.fillMaxSize(), color = cs.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = Ui.screen, vertical = 16.dp),
        ) {
            LogoMark(Modifier.size(44.dp))
            Spacer(Modifier.height(18.dp))
            Text(if (serviceOn) "Detour is on." else "Set up Detour", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text(
                if (serviceOn) "From now on, guarded apps show the Detour screen first, and Shorts and Reels are filtered."
                else "Detour needs Android's accessibility access to notice which app opens and to cover Shorts and Reels. " +
                    "It only looks, on your phone — nothing is sent anywhere.",
                style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
            )

            Spacer(Modifier.height(24.dp))
            Step(
                n = 1, done = serviceOn, title = "Turn on Detour in Accessibility",
                text = "Tap the button, then Installed apps (or Downloaded apps) → Detour → switch on → Allow.",
            ) {
                Button(onClick = { MainActivity.openAccessibility(ctx) }, shape = RoundedCornerShape(Ui.controlRadius)) { Text("Open Accessibility") }
            }
            if (restricted && !serviceOn) {
                Step(
                    n = 2, done = serviceOn, optional = true, title = "Switch greyed out?",
                    text = "Android blocks this for apps installed from a file. Open App info, tap ⋮ in the top right, choose " +
                        "\"Allow restricted settings\", confirm, then go back to step 1. On some phones the ⋮ menu only " +
                        "appears after you tried step 1 once.",
                ) {
                    OutlinedButton(onClick = { MainActivity.openAppInfo(ctx) }, shape = RoundedCornerShape(Ui.controlRadius)) { Text("Open App info") }
                }
            }
            Step(
                n = if (restricted && !serviceOn) 3 else 2, done = cfg.guarded.isNotEmpty(), title = "Choose the apps to guard",
                text = if (cfg.guarded.isEmpty()) "No app is guarded yet." else "${cfg.guarded.size} apps guarded. You can change this any time.",
            ) {
                OutlinedButton(onClick = onChooseApps, shape = RoundedCornerShape(Ui.controlRadius)) { Text("Choose apps") }
            }

            val pm = ctx.getSystemService(android.os.PowerManager::class.java)
            Step(
                n = if (restricted && !serviceOn) 4 else 3, done = pm.isIgnoringBatteryOptimizations(ctx.packageName), optional = true,
                title = "Keep Detour running",
                text = "Recommended: some phones stop background services to save battery. Allow Detour to run unrestricted.",
            ) {
                OutlinedButton(onClick = {
                    runCatching {
                        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            android.net.Uri.parse("package:" + ctx.packageName)))
                    }
                }, shape = RoundedCornerShape(Ui.controlRadius)) { Text("Allow") }
            }

            if (dev.bulu.detour.data.Oem.isXiaomi) {
                Step(
                    n = (if (restricted && !serviceOn) 4 else 3) + 1, done = dev.bulu.detour.data.Oem.backgroundPopupsAllowed(ctx) == true,
                    title = "Xiaomi: allow pop-ups",
                    text = "Xiaomi blocks the Detour screen unless \"Display pop-up windows while running in the background\" is allowed (Other permissions).",
                ) {
                    OutlinedButton(onClick = { dev.bulu.detour.data.Oem.openPermissions(ctx) }, shape = RoundedCornerShape(Ui.controlRadius)) { Text("Open") }
                }
                Step(
                    n = (if (restricted && !serviceOn) 4 else 3) + 2, done = dev.bulu.detour.data.Oem.autostartAllowed(ctx) == true, optional = true,
                    title = "Xiaomi: Autostart",
                    text = "Turn on Autostart for Detour, otherwise Xiaomi stops the service. Also lock Detour in Recents (pull its card down).",
                ) {
                    OutlinedButton(onClick = { dev.bulu.detour.data.Oem.openAutostart(ctx) }, shape = RoundedCornerShape(Ui.controlRadius)) { Text("Open") }
                }
            }

            Spacer(Modifier.height(20.dp))
            if (serviceOn) {
                Button(onClick = onClose, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(Ui.controlRadius)) {
                    Text("Done", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                TextButton(onClick = onClose, Modifier.align(Alignment.CenterHorizontally)) { Text("Later") }
                Text("Detour does nothing until step 1 is done. This screen comes back on the next start.",
                    Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Step(n: Int, done: Boolean, title: String, text: String, optional: Boolean = false, action: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(bottom = Ui.gap), shape = RoundedCornerShape(Ui.cardRadius),
        color = if (done) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainer) {
        Row(Modifier.padding(Ui.cardPad)) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(if (done) cs.primary else if (optional) cs.surfaceContainerHighest else cs.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = cs.onPrimary)
                else Text("$n", style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (!done || !optional) Text(text, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                if (!done) { Spacer(Modifier.height(4.dp)); action() }
            }
        }
    }
}
