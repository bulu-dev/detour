package dev.bulu.detour.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.BuildConfig
import dev.bulu.detour.data.Pin
import dev.bulu.detour.data.Store
import dev.bulu.detour.data.ThemeMode
import dev.bulu.detour.update.UpdateInfo
import dev.bulu.detour.update.Updater
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(now: Long) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cfg by Store.config.collectAsStateWithLifecycle()
    val editUntil by Store.editUntil.collectAsStateWithLifecycle()
    val canEdit = LocalCanEdit.current
    var unlockDialog by remember { mutableStateOf(false) }
    var pinDialog by remember { mutableStateOf(false) }
    var phraseDialog by remember { mutableStateOf(false) }
    var addMotivation by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(-1f) }
    var showLog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = Ui.screen)) {
        Spacer(Modifier.height(18.dp))
        Text("Settings", style = MaterialTheme.typography.headlineSmall)

        Section("Strict mode", subtitle = "Makes it hard to loosen Detour in a weak moment") {
            SwitchRow(
                "Strict mode", "Turning filters or guarded apps off, waiting less or deleting the PIN needs a typed sentence and 15 seconds.",
                checked = cfg.strict,
            ) { on -> Store.update { it.copy(strict = on) } }
            if (cfg.strict) {
                if (canEdit) {
                    val left = ((editUntil - now) / 1000).coerceAtLeast(0)
                    ActionRow("Changes unlocked · %d:%02d left".format(left / 60, left % 60), "Tap to lock again now", Icons.Outlined.LockOpen) {
                        Store.editUntil.value = 0
                    }
                } else {
                    ActionRow("Unlock changes for 5 minutes", "Type a sentence first", Icons.Outlined.Lock) { unlockDialog = true }
                }
            }
        }

        Section("The Detour screen") {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("Wait before opening: ${cfg.waitSeconds} s", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = cfg.waitSeconds.toFloat(), valueRange = 3f..60f,
                    onValueChange = { v -> val n = v.toInt(); if (canEdit || n >= cfg.waitSeconds) Store.update { it.copy(waitSeconds = n) } },
                )
            }
            SwitchRow("Grow the wait", "Every open today adds 5 seconds, and from the 5th open the sentence gets longer.",
                checked = cfg.escalate) { on -> Store.update { it.copy(escalate = on) } }
            SwitchRow("Lock again when I leave", "Leaving the app for more than 45 seconds ends the unlock early.",
                checked = cfg.relockOnLeave) { on -> Store.update { it.copy(relockOnLeave = on) } }
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("Preselected unlock time", style = MaterialTheme.typography.bodyLarge)
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 5, 10, 15).forEach { m ->
                        FilterChip(selected = cfg.minutes == m, onClick = { if (canEdit || m <= cfg.minutes) Store.update { it.copy(minutes = m) } },
                            label = { Text("$m min") })
                    }
                }
            }
            ActionRow(
                "Sentence to type",
                cfg.customPhrase.ifBlank { "Default: changes with the reason you pick" },
                Icons.Outlined.FormatQuote, enabled = canEdit || cfg.customPhrase.isBlank(),
            ) { phraseDialog = true }
            ActionRow(
                if (cfg.pinHash.isEmpty()) "Add a PIN" else "PIN is set",
                if (cfg.pinHash.isEmpty()) "Ask for a PIN as well (useful if someone else holds it)" else "Tap to change or remove",
                Icons.Outlined.Password, enabled = canEdit || cfg.pinHash.isEmpty(),
            ) { pinDialog = true }
        }

        Section("Motivation", subtitle = "One of these shows on every Detour screen") {
            SwitchRow("Built-in sentences", "${dev.bulu.detour.core.Phrase.motivations.size} short reminders", checked = cfg.builtInMotivations,
                guard = Guard.NONE) { on -> Store.update { it.copy(builtInMotivations = on) } }
            cfg.ownMotivations.forEachIndexed { i, m ->
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { Store.update { c -> c.copy(ownMotivations = c.ownMotivations.filterIndexed { j, _ -> j != i }) } }) {
                        Icon(Icons.Outlined.Close, "Remove")
                    }
                }
            }
            ActionRow("Add your own", "Your reasons hit harder than ours", null) { addMotivation = true }
        }

        Section("Look") {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(selected = cfg.theme == m, onClick = { Store.update { it.copy(theme = m) } },
                        label = { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) })
                }
            }
        }

        Section("Diagnostics", subtitle = "If something does not work on your phone") {
            val on = dev.bulu.detour.service.Gatekeeper.isServiceOn(ctx)
            val run = dev.bulu.detour.service.DetourService.running != null
            Text(
                "Accessibility switch: ${if (on) "on" else "off"}  ·  Service running: ${if (run) "yes" else "no"}",
                Modifier.padding(horizontal = 18.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium,
                color = if (on && run) cs.primary else cs.tertiary,
            )
            val pm = ctx.getSystemService(android.os.PowerManager::class.java)
            val exempt = pm.isIgnoringBatteryOptimizations(ctx.packageName)
            ActionRow(
                if (exempt) "Battery: unrestricted" else "Let Detour run in the background",
                if (exempt) "The phone will not stop Detour to save power." else "Some phones stop the service to save battery. Tap to allow.",
                Icons.Outlined.BatteryChargingFull, enabled = !exempt,
            ) {
                runCatching {
                    ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        android.net.Uri.parse("package:" + ctx.packageName)))
                }
            }
            if (dev.bulu.detour.data.Oem.isXiaomi) {
                val popups = dev.bulu.detour.data.Oem.backgroundPopupsAllowed(ctx)
                ActionRow(
                    if (popups == true) "Xiaomi pop-ups: allowed" else "Xiaomi: allow pop-ups",
                    if (popups == true) "The Detour screen may open from the background."
                    else "Other permissions → \"Display pop-up windows while running in the background\". Without it the screen often does not appear.",
                    Icons.Outlined.OpenInNew,
                ) { dev.bulu.detour.data.Oem.openPermissions(ctx) }
                val auto = dev.bulu.detour.data.Oem.autostartAllowed(ctx)
                ActionRow(
                    if (auto == true) "Xiaomi Autostart: on" else "Xiaomi: turn on Autostart",
                    "Keeps the service from being stopped. Also lock Detour in Recents.",
                    Icons.Outlined.RestartAlt,
                ) { dev.bulu.detour.data.Oem.openAutostart(ctx) }
            }
            ActionRow("View log", "What Detour decided recently, and crashes. No screen content.", Icons.Outlined.BugReport) { showLog = true }
        }

        Section("About") {
            ActionRow("Check for updates", updateMsg ?: "Version ${BuildConfig.VERSION_NAME} · from GitHub releases", Icons.Outlined.SystemUpdate) {
                updateMsg = "Checking…"
                scope.launch {
                    val u = Updater.check()
                    update = u?.takeIf { Updater.isNewer(it.version, BuildConfig.VERSION_NAME) }
                    updateMsg = when {
                        u == null -> "Could not reach GitHub"
                        update == null -> "You have the latest version"
                        else -> "Version ${u.version} is available"
                    }
                }
            }
            if (progress >= 0f) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp))
            Text(
                "Detour works offline. It reads which app is open and what that app shows only to decide what to cover; " +
                    "nothing is stored except your settings, counters and the screen captures you make yourself. " +
                    "The only network request is the update check you start here.",
                Modifier.padding(horizontal = 18.dp, vertical = 12.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(28.dp))
    }

    if (showLog) {
        val text = remember { dev.bulu.detour.data.Diag.read().ifBlank { "(empty)" } }
        AlertDialog(
            onDismissRequest = { showLog = false },
            title = { Text("Diagnostics log") },
            text = {
                Column(Modifier.height(420.dp).verticalScroll(rememberScrollState(Int.MAX_VALUE))) { Text(text, style = Mono) }
            },
            confirmButton = {
                TextButton(onClick = {
                    ctx.startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_TEXT, text).putExtra(android.content.Intent.EXTRA_SUBJECT, "Detour log"),
                        "Share log"))
                }) { Text("Share") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { dev.bulu.detour.data.Diag.clear(); showLog = false }) { Text("Clear") }
                    TextButton(onClick = { showLog = false }) { Text("Close") }
                }
            },
        )
    }
    if (unlockDialog) StrictUnlockDialog({ unlockDialog = false }) {
        Store.editUntil.value = System.currentTimeMillis() + 5 * 60_000; unlockDialog = false
    }
    if (pinDialog) PinDialog(hasPin = cfg.pinHash.isNotEmpty(), onClose = { pinDialog = false })
    if (phraseDialog) TextDialog(
        "Sentence to type", "Leave empty to use the default. {app} becomes the app's name.", cfg.customPhrase,
        onClose = { phraseDialog = false },
    ) { v -> Store.update { it.copy(customPhrase = v.trim()) } }
    if (addMotivation) TextDialog("Add a sentence", "Something that would make you put the phone down.", "", onClose = { addMotivation = false }) { v ->
        if (v.isNotBlank()) Store.update { it.copy(ownMotivations = it.ownMotivations + v.trim()) }
    }
    update?.let { u ->
        AlertDialog(
            onDismissRequest = { update = null },
            title = { Text("Detour ${u.version}") },
            text = { Text(u.notes.ifBlank { "A new version is available." }, Modifier.height(240.dp).verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(enabled = u.apkUrl != null && progress < 0f, onClick = {
                    if (!Updater.canInstall(ctx)) { ctx.startActivity(Updater.installPermissionIntent(ctx)); return@TextButton }
                    scope.launch {
                        progress = 0f
                        val f = Updater.downloadApk(ctx, u.apkUrl!!) { progress = it }
                        progress = -1f
                        if (f != null) Updater.install(ctx, f) else updateMsg = "Download failed"
                        update = null
                    }
                }) { Text("Download and install") }
            },
            dismissButton = { TextButton(onClick = { update = null }) { Text("Later") } },
        )
    }
}

@Composable
private fun TextDialog(title: String, hint: String, initial: String, onClose: () -> Unit, onSave: (String) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(v, { v = it }, Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(Ui.controlRadius), minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(v); onClose() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
private fun PinDialog(hasPin: Boolean, onClose: () -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val ok = a.length >= 4 && a == b
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (hasPin) "Change PIN" else "Add a PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("At least 4 digits. Tip: let a friend pick it and keep it, then you need them to open guarded apps.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("New PIN" to a, "Repeat PIN" to b).forEachIndexed { i, (label, value) ->
                    OutlinedTextField(
                        value, { v -> val d = v.filter { it.isDigit() }.take(12); if (i == 0) a = d else b = d },
                        Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(Ui.controlRadius),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = { Store.update { it.copy(pinHash = Pin.hash(a)) }; onClose() }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (hasPin) TextButton(onClick = { Store.update { it.copy(pinHash = "") }; onClose() }) { Text("Remove PIN") }
                TextButton(onClick = onClose) { Text("Cancel") }
            }
        },
    )
}
