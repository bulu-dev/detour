package dev.bulu.detour.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.core.Reason
import dev.bulu.detour.data.Day
import dev.bulu.detour.data.Store
import dev.bulu.detour.service.Gatekeeper
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(serviceOn: Boolean, now: Long, openTab: (Int) -> Unit, openSetup: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val stats by Store.stats.collectAsStateWithLifecycle()
    val cfg by Store.config.collectAsStateWithLifecycle()
    val today = stats[LocalDate.now().toString()] ?: Day()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = Ui.screen)) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoMark(Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text("detour", style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
        }

        if (!serviceOn) {
            Surface(Modifier.padding(top = Ui.block).fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.tertiaryContainer) {
                Column(Modifier.padding(Ui.cardPad)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Accessibility, null, tint = cs.onTertiaryContainer)
                        Spacer(Modifier.width(10.dp))
                        Text("Turn Detour on", style = MaterialTheme.typography.titleMedium, color = cs.onTertiaryContainer)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Detour uses Android's accessibility service to notice which app opens and what it shows. " +
                            "Nothing leaves your phone.",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "1. Tap the button, open \"Installed apps\" → Detour, switch it on.\n" +
                            "2. Switch greyed out? Android blocks it for apps installed from a file. Open App info → ⋮ (top right) → " +
                            "\"Allow restricted settings\", then try again.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onTertiaryContainer,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { MainActivity.openAccessibility(ctx) }) { Text("Accessibility settings") }
                        TextButton(onClick = openSetup) { Text("Step by step", color = cs.onTertiaryContainer) }
                    }
                }
            }
        } else if (dev.bulu.detour.service.DetourService.running == null && now > 0 && !Still.on) {
            // Switched on in the settings, but Android is not running it (usually after a crash).
            Surface(Modifier.padding(top = Ui.block).fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.tertiaryContainer) {
                Column(Modifier.padding(Ui.cardPad)) {
                    Text("Detour is switched on but not running", style = MaterialTheme.typography.titleMedium, color = cs.onTertiaryContainer)
                    Spacer(Modifier.height(6.dp))
                    Text("Android stopped the service. Open Accessibility, turn Detour off and on again. " +
                        (if (dev.bulu.detour.data.Oem.isXiaomi) "On Xiaomi, turn on Autostart and lock Detour in Recents (Settings → Diagnostics). "
                        else "If it keeps happening, share the log under Settings → Diagnostics."),
                        style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { MainActivity.openAccessibility(ctx) }) { Text("Accessibility settings") }
                }
            }
        } else {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, null, Modifier.size(16.dp), tint = cs.primary)
                Spacer(Modifier.width(6.dp))
                Text("Active · ${cfg.guarded.size} app${if (cfg.guarded.size == 1) "" else "s"} guarded · ${cfg.enabledRules.size} filter${if (cfg.enabledRules.size == 1) "" else "s"} on",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }

        // Hero number: turning back is the win.
        Surface(Modifier.padding(top = Ui.block).fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.primaryContainer) {
            Column(Modifier.padding(Ui.cardPad + 4.dp)) {
                Text("Turned back today", style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer)
                Text("${today.turnedBack}", style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 72.sp),
                    color = cs.onPrimaryContainer)
                Text(cheer(today), style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer)
            }
        }
        // Equal tiles: same height (intrinsic), same width, every tile has a value, a label and a hint line.
        Row(Modifier.padding(top = Ui.gap).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Ui.gap)) {
            MiniStat("Opened", today.opens, Modifier.weight(1f).fillMaxHeight(), "after typing")
            MiniStat("Blocked", today.blocked, Modifier.weight(1f).fillMaxHeight(), "short videos")
            MiniStat("Hidden", today.hidden, Modifier.weight(1f).fillMaxHeight(), "feed areas")
        }

        // Unlocked right now
        val active = Gatekeeper.unlocks.until.filter { it.value > now }
        if (active.isNotEmpty()) {
            Section("Open right now") {
                active.forEach { (pkg, until) ->
                    val (name, _) = GateActivity.appInfo(ctx, pkg)
                    val left = ((until - now) / 1000).coerceAtLeast(0)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Text("%d:%02d left".format(left / 60, left % 60), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        TextButton(onClick = { Gatekeeper.unlocks.lock(pkg); Store.saveUnlocks(Gatekeeper.unlocks.until) }) { Text("Lock now") }
                    }
                }
            }
        }

        val perApp = today.apps.filterValues { it.opens + it.turnedBack > 0 }.toList().sortedByDescending { it.second.opens + it.second.turnedBack }
        if (perApp.isNotEmpty()) {
            Section("By app today") {
                perApp.forEach { (pkg, d) ->
                    val (name, icon) = androidx.compose.runtime.remember(pkg) { GateActivity.appInfo(ctx, pkg) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(28.dp)
                            .then(Modifier.clip(RoundedCornerShape(8.dp))))
                        else Spacer(Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        Text("${d.turnedBack}", style = MaterialTheme.typography.bodyLarge, color = cs.primary, fontWeight = FontWeight.SemiBold)
                        Text(" back  ·  ", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Text("${d.opens}", style = MaterialTheme.typography.bodyLarge, color = cs.tertiary, fontWeight = FontWeight.SemiBold)
                        Text(" opened", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        Section("Last 7 days", subtitle = "Turned back vs. opened") { WeekChart(stats) }

        if (today.reasons.isNotEmpty()) {
            Section("Why you opened apps today") {
                Reason.entries.forEach { r ->
                    val n = today.reasons[r.name] ?: 0
                    if (n > 0) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                        Text(r.chip, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Text("$n×", style = MaterialTheme.typography.bodyLarge, color = if (r == Reason.BORED) cs.tertiary else cs.onSurfaceVariant)
                    }
                }
            }
        }

        if (cfg.guarded.isEmpty()) {
            Surface(Modifier.padding(top = Ui.block).fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.surfaceContainer) {
                Row(Modifier.padding(Ui.cardPad), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, null, tint = cs.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("No app is guarded yet.", Modifier.weight(1f))
                    TextButton(onClick = { openTab(1) }) { Text("Choose apps") }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun cheer(d: Day) = when {
    d.turnedBack == 0 && d.opens == 0 -> "A clean slate. Nothing opened yet."
    d.turnedBack == 0 -> "Every \"not now\" counts. The next one is yours."
    d.turnedBack >= d.opens -> "You said no more often than yes. That's the habit forming."
    else -> "Each one is time you kept."
}

@Composable
private fun MiniStat(label: String, value: Int, modifier: Modifier, hint: String) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(Ui.cardRadius), color = cs.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("$value", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
            Text(hint, style = MaterialTheme.typography.labelSmall, color = cs.outline, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun WeekChart(stats: Map<String, Day>) {
    val cs = MaterialTheme.colorScheme
    val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
    val values = days.map { stats[it.toString()] ?: Day() }
    val max = (values.maxOfOrNull { maxOf(it.turnedBack, it.opens) } ?: 0).coerceAtLeast(3)
    Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / 7f
            val bw = slot * 0.26f
            values.forEachIndexed { i, d ->
                val x = slot * i + slot / 2
                val hb = size.height * d.turnedBack / max
                val ho = size.height * d.opens / max
                drawRoundRect(cs.surfaceContainerHighest, Offset(x - bw - 2, 0f), Size(bw, size.height), CornerRadius(bw / 2))
                drawRoundRect(cs.surfaceContainerHighest, Offset(x + 2, 0f), Size(bw, size.height), CornerRadius(bw / 2))
                if (hb > 0) drawRoundRect(cs.primary, Offset(x - bw - 2, size.height - hb), Size(bw, hb), CornerRadius(bw / 2))
                if (ho > 0) drawRoundRect(cs.tertiary, Offset(x + 2, size.height - ho), Size(bw, ho), CornerRadius(bw / 2))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            days.forEach { d ->
                Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(cs.primary, "Turned back"); Spacer(Modifier.width(16.dp)); Legend(cs.tertiary, "Opened")
        }
    }
}

@Composable
private fun Legend(c: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp)) { drawCircle(c) }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The Detour mark: a road that bends around a blocked dot. Same shape as the launcher icon. */
@Composable
fun LogoMark(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Canvas(modifier) {
        val w = size.width; val s = w / 24f
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(6 * s, 21 * s)
            lineTo(6 * s, 12 * s)
            cubicTo(6 * s, 4 * s, 18 * s, 4 * s, 18 * s, 12 * s)
            lineTo(18 * s, 15 * s)
        }
        drawPath(p, cs.primary, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.6f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        val head = androidx.compose.ui.graphics.Path().apply {
            moveTo(14.2f * s, 13.6f * s); lineTo(18 * s, 18.4f * s); lineTo(21.8f * s, 13.6f * s)
        }
        drawPath(head, cs.primary, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.6f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(cs.tertiary, radius = 2.4f * s, center = Offset(12 * s, 17 * s))
    }
}
