package dev.bulu.detour.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bulu.detour.core.Phrase
import kotlinx.coroutines.delay

/** Set by screenshot tests: no endless animations or clocks, so a frame can settle. */
object Still { @Volatile var on = false }

enum class Guard { OFF_LOOSENS, ON_LOOSENS, NONE }

/** False while strict mode locks the settings. */
val LocalCanEdit = compositionLocalOf { true }

@Composable
fun Section(title: String, modifier: Modifier = Modifier, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = Ui.block + 4.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(Ui.cardRadius), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), content = content)
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    summary: String? = null,
    checked: Boolean,
    badge: String? = null,
    /** Which direction loosens the protection; that direction is locked in strict mode. */
    guard: Guard = Guard.OFF_LOOSENS,
    onChange: (Boolean) -> Unit,
) {
    val canEdit = LocalCanEdit.current
    val enabled = canEdit || when (guard) { Guard.OFF_LOOSENS -> !checked; Guard.ON_LOOSENS -> checked; Guard.NONE -> true }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (badge != null) { Spacer(Modifier.width(8.dp)); Badge(badge) }
            }
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun Badge(text: String, color: Color = MaterialTheme.colorScheme.tertiaryContainer, onColor: Color = MaterialTheme.colorScheme.onTertiaryContainer) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = onColor)
    }
}

@Composable
fun ActionRow(title: String, summary: String? = null, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Same layout as SwitchRow: text starts at the card edge, the control (here the icon) sits on the right.
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(52.dp, 32.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon ?: Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

const val UNLOCK_SETTINGS_PHRASE = "I am changing my Detour settings with a clear head and not to scroll"

/** Strict mode: type a sentence and wait before settings can be loosened for five minutes. */
@Composable
fun StrictUnlockDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    var left by remember { mutableIntStateOf(15) }
    LaunchedEffect(Unit) { while (left > 0) { delay(1000); left-- } }
    val ok = Phrase.matches(typed, UNLOCK_SETTINGS_PHRASE) && left == 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unlock changes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Strict mode is on. Type the sentence to change settings for 5 minutes.", style = MaterialTheme.typography.bodyMedium)
                Text(UNLOCK_SETTINGS_PHRASE, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(typed, { if (Phrase.acceptEdit(typed, it)) typed = it }, Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Ui.controlRadius))
            }
        },
        confirmButton = { TextButton(onClick = onUnlocked, enabled = ok) { Text(if (left > 0) "Wait ${left}s" else "Unlock") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
