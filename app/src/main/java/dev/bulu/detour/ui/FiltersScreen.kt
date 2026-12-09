package dev.bulu.detour.ui

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.core.Act
import dev.bulu.detour.core.INSTAGRAM
import dev.bulu.detour.core.Rules
import dev.bulu.detour.core.Signals
import dev.bulu.detour.core.YOUTUBE
import dev.bulu.detour.data.Store
import dev.bulu.detour.service.Inspector
import java.io.File

@Composable
fun FiltersScreen() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cfg by Store.config.collectAsStateWithLifecycle()
    var tuning by remember { mutableStateOf<String?>(null) }
    var viewing by remember { mutableStateOf<File?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = Ui.screen)) {
        Spacer(Modifier.height(18.dp))
        Text("Focus filters", style = MaterialTheme.typography.headlineSmall)
        Text("Keep messages and search, lose the endless video. Works even while an app is unlocked.",
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))

        listOf(YOUTUBE to "YouTube", INSTAGRAM to "Instagram").forEach { (pkg, name) ->
            val installed = MainActivity.isInstalled(ctx, pkg)
            Section(name, subtitle = if (installed) null else "Not installed on this phone") {
                Rules.all.filter { it.pkg == pkg }.forEach { r ->
                    SwitchRow(
                        r.title, r.summary, checked = cfg.rules[r.key] == true,
                        badge = if (r.experimental) "experimental" else if (r.act == Act.BLOCK) "blocks" else null,
                    ) { on -> Store.update { it.copy(rules = it.rules + (r.key to on)) } }
                }
                if (pkg == INSTAGRAM) {
                    SwitchRow(
                        "Allow reels sent in chats",
                        "A reel opened from a direct message plays; the Reels tab stays blocked.",
                        checked = cfg.igAllowFromChat, guard = Guard.ON_LOOSENS,
                    ) { on -> Store.update { it.copy(igAllowFromChat = on) } }
                }
                ActionRow("Tune detection", "View ids and words used to recognise $name screens", Icons.Outlined.Tune) { tuning = pkg }
            }
        }

        Section("Screen inspector", subtitle = "When a filter misses something after an app update") {
            SwitchRow(
                "Show capture button", "A small round button appears in YouTube and Instagram. Tap it on a screen that should be hidden.",
                checked = cfg.inspector, guard = Guard.NONE,
            ) { on -> Store.update { it.copy(inspector = on) } }
            val files = remember(refresh, cfg.inspector) { Inspector.list(ctx) }
            if (files.isEmpty()) {
                Text("No captures yet.", Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            files.take(8).forEach { f ->
                ActionRow(f.nameWithoutExtension, "${f.length() / 1024} KB · tap to view or share", Icons.Outlined.Description) { viewing = f }
            }
        }
        Spacer(Modifier.height(28.dp))
    }

    tuning?.let { pkg -> TuningDialog(pkg) { tuning = null } }
    viewing?.let { f ->
        val text = remember(f) { runCatching { f.readText() }.getOrDefault("") }
        AlertDialog(
            onDismissRequest = { viewing = null },
            title = { Text(f.nameWithoutExtension) },
            text = {
                Column(Modifier.height(420.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                    Text(text, style = Mono)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ctx.startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            .putExtra(Intent.EXTRA_SUBJECT, "Detour capture ${f.name}"), "Share capture",
                    ))
                }) { Text("Share") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { f.delete(); viewing = null; refresh++ }) { Text("Delete") }
                    TextButton(onClick = { viewing = null }) { Text("Close") }
                }
            },
        )
    }
}

@Composable
private fun TuningDialog(pkg: String, onClose: () -> Unit) {
    val cfg by Store.config.collectAsStateWithLifecycle()
    val canEdit = LocalCanEdit.current
    val defs = Signals.all.filter { it.pkg == pkg }
    val drafts = remember { defs.associate { it.key to mutableStateOf((cfg.signals[it.key] ?: it.defaults).joinToString(", ")) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Tune detection") },
        text = {
            Column(Modifier.height(460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Comma separated, case does not matter. Use the screen inspector to find the right names.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                defs.forEach { d ->
                    var v by drafts.getValue(d.key)
                    OutlinedTextField(
                        v, { v = it }, Modifier.fillMaxWidth(), enabled = canEdit,
                        label = { Text(d.label) }, supportingText = { Text(d.help) }, shape = RoundedCornerShape(Ui.controlRadius),
                    )
                }
                ActionRow("Reset to defaults", null, Icons.Outlined.Restore, enabled = canEdit) {
                    defs.forEach { d -> drafts.getValue(d.key).value = d.defaults.joinToString(", ") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = canEdit, onClick = {
                Store.update { c ->
                    c.copy(signals = c.signals + drafts.mapValues { (_, s) -> s.value.split(',').map { it.trim() }.filter { it.isNotEmpty() } })
                }
                onClose()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
