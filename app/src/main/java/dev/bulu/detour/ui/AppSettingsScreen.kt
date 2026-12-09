package dev.bulu.detour.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.data.AppOverride
import dev.bulu.detour.data.Store

/**
 * Settings for one app. Every value shows whether it comes from the global settings or is this app's own;
 * the app's own value wins. In strict mode, changes that make the gate easier are locked.
 */
@Composable
fun AppSettingsScreen(pkg: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cfg by Store.config.collectAsStateWithLifecycle()
    val stats by Store.stats.collectAsStateWithLifecycle()
    val canEdit = LocalCanEdit.current
    val (name, icon) = remember(pkg) { GateActivity.appInfo(ctx, pkg) }
    val o = cfg.overrides[pkg] ?: AppOverride()
    val eff = cfg.effective(pkg)
    val today = (stats[Store.today()] ?: dev.bulu.detour.data.Day()).app(pkg)
    var blocked by remember { mutableStateOf(false) }

    /** Applies a change unless strict mode forbids it because it loosens the gate. */
    fun change(f: (AppOverride) -> AppOverride) {
        val next = Store.config.value.withOverride(pkg, f)
        if (!canEdit && eff.loosenedBy(next.effective(pkg))) { blocked = true; return }
        blocked = false
        Store.update { next }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = Ui.screen)) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Spacer(Modifier.width(4.dp))
            if (icon != null) Image(icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (o.isEmpty) "Uses the global settings" else "${o.count} own setting${if (o.count == 1) "" else "s"} · the rest is global",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
        }

        val guarded = pkg in cfg.guarded
        Section("Guard") {
            SwitchRow("Show the Detour screen", "Before $name opens", checked = guarded) { on ->
                Store.update { c -> c.copy(guarded = if (on) c.guarded + pkg else c.guarded - pkg) }
            }
        }

        Row(Modifier.padding(top = Ui.gap).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Ui.gap)) {
            Tile("Turned back today", today.turnedBack, Modifier.weight(1f).fillMaxHeight(), primary = true)
            Tile("Opened today", today.opens, Modifier.weight(1f).fillMaxHeight(), primary = false)
        }

        if (blocked) {
            Surface(Modifier.padding(top = Ui.gap).fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.tertiaryContainer) {
                Text("Strict mode: this would make $name easier to open. Unlock changes under Settings first.",
                    Modifier.padding(Ui.cardPad), style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer)
            }
        }

        Section("Detour screen for $name", subtitle = "Own values win over the global ones. Reset brings back the global value.") {
            Setting("Wait before opening", o.waitSeconds != null, "${cfg.waitSeconds} s", onOwn = { change { it.copy(waitSeconds = cfg.waitSeconds) } },
                onReset = { change { it.copy(waitSeconds = null) } }) {
                Text("${eff.waitSeconds} s", style = MaterialTheme.typography.bodyLarge)
                Slider(eff.waitSeconds.toFloat(), { v -> change { it.copy(waitSeconds = v.toInt()) } }, valueRange = 3f..60f)
            }
            Setting("Preselected unlock time", o.minutes != null, "${cfg.minutes} min", onOwn = { change { it.copy(minutes = cfg.minutes) } },
                onReset = { change { it.copy(minutes = null) } }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 5, 10, 15).forEach { m ->
                        FilterChip(selected = eff.minutes == m, onClick = { change { it.copy(minutes = m) } }, label = { Text("$m min") })
                    }
                }
            }
            Setting("Grow the wait", o.escalate != null, onOff(cfg.escalate), onOwn = { change { it.copy(escalate = cfg.escalate) } },
                onReset = { change { it.copy(escalate = null) } }) {
                ToggleLine("Each open of $name today adds 5 s", eff.escalate) { v -> change { it.copy(escalate = v) } }
            }
            Setting("Lock again when I leave", o.relockOnLeave != null, onOff(cfg.relockOnLeave),
                onOwn = { change { it.copy(relockOnLeave = cfg.relockOnLeave) } }, onReset = { change { it.copy(relockOnLeave = null) } }) {
                ToggleLine("Leaving for more than 45 s ends the unlock", eff.relockOnLeave) { v -> change { it.copy(relockOnLeave = v) } }
            }
            Setting("Sentence to type", o.customPhrase != null, cfg.customPhrase.ifBlank { "depends on the reason" },
                onOwn = { change { it.copy(customPhrase = cfg.customPhrase) } }, onReset = { change { it.copy(customPhrase = null) } }) {
                var draft by remember(o.customPhrase != null) { mutableStateOf(o.customPhrase ?: "") }
                OutlinedTextField(
                    draft, { draft = it }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(Ui.controlRadius), minLines = 2,
                    placeholder = { Text("Empty = depends on the reason. {app} = $name") },
                )
                TextButton(onClick = { change { it.copy(customPhrase = draft.trim()) } }, enabled = draft.trim() != (o.customPhrase ?: "")) {
                    Text("Save sentence")
                }
            }
            val hasPin = cfg.pinHash.isNotEmpty()
            Setting("Ask for the PIN", o.askPin != null, if (hasPin) "on" else "no PIN set",
                onOwn = { change { it.copy(askPin = true) } }, onReset = { change { it.copy(askPin = null) } }, ownEnabled = hasPin) {
                ToggleLine(if (hasPin) "PIN needed to open $name" else "Set a PIN in Settings first", eff.askPin, enabled = hasPin) { v ->
                    change { it.copy(askPin = v) }
                }
            }
        }
        if (!o.isEmpty) {
            TextButton(onClick = { change { AppOverride() } }, Modifier.padding(top = 8.dp)) { Text("Reset all to global") }
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun onOff(b: Boolean) = if (b) "on" else "off"

/** One setting: title, where the value comes from, and the control once the app has its own value. */
@Composable
private fun Setting(
    title: String,
    own: Boolean,
    globalValue: String,
    onOwn: () -> Unit,
    onReset: () -> Unit,
    ownEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(8.dp))
                    if (own) Badge("own", cs.primaryContainer, cs.onPrimaryContainer)
                    else Badge("global", cs.surfaceContainerHighest, cs.onSurfaceVariant)
                }
                Text(if (own) "Global would be: $globalValue" else "Global: $globalValue",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            if (own) TextButton(onClick = onReset) { Text("Reset") }
            else TextButton(onClick = onOwn, enabled = ownEnabled) { Text("Set own") }
        }
        if (own) { Spacer(Modifier.height(6.dp)); content() }
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Switch(checked, onChange, enabled = enabled)
    }
}

@Composable
private fun Tile(label: String, value: Int, modifier: Modifier, primary: Boolean) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(Ui.cardRadius), color = if (primary) cs.primaryContainer else cs.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("$value", style = MaterialTheme.typography.headlineSmall, color = if (primary) cs.onPrimaryContainer else cs.onSurface)
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (primary) cs.onPrimaryContainer else cs.onSurfaceVariant)
        }
    }
}
