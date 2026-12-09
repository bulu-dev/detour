package dev.bulu.detour.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(val pkg: String, val name: String, val icon: ImageBitmap?)

/** Apps that are usually worth guarding; shown first. */
val SUGGESTED = setOf(
    "com.instagram.android", "com.google.android.youtube", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
    "com.facebook.katana", "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage", "com.pinterest",
    "tv.twitch.android.app", "com.instagram.barcelona", "com.linkedin.android", "com.netflix.mediaclient",
)

fun loadApps(ctx: Context): List<AppEntry> {
    val pm = ctx.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .filter { it.packageName != ctx.packageName }
        .map { ai ->
            AppEntry(ai.packageName, pm.getApplicationLabel(ai).toString(),
                runCatching { pm.getApplicationIcon(ai).toBitmap(72, 72).asImageBitmap() }.getOrNull())
        }
        .sortedWith(compareBy<AppEntry> { it.pkg !in SUGGESTED }.thenBy { it.name.lowercase() })
}

@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cfg by Store.config.collectAsStateWithLifecycle()
    val canEdit = LocalCanEdit.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<String?>(null) }
    detail?.let { AppSettingsScreen(it) { detail = null }; return }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { loadApps(ctx) } }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = Ui.screen)) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("Guarded apps", style = MaterialTheme.typography.headlineSmall)
            Text("Opening these shows the Detour screen first. Tap an app to give it its own wait, unlock time, sentence or PIN.",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                placeholder = { Text("Search apps") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true, shape = RoundedCornerShape(Ui.controlRadius),
            )
        }
        val list = apps
        if (list == null) {
            item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
            val shown = list.filter { query.isBlank() || it.name.contains(query, true) }
            if (shown.isEmpty()) item {
                Text(if (list.isEmpty()) "No apps found." else "No app matches \"$query\".",
                    Modifier.padding(vertical = 24.dp), color = cs.onSurfaceVariant)
            }
            items(shown, key = { it.pkg }) { a ->
                val on = a.pkg in cfg.guarded
                val enabled = canEdit || !on
                val own = cfg.overrides[a.pkg]?.count ?: 0
                // Tap the row for this app's own settings; the switch guards it.
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Ui.controlRadius))
                        .clickable { detail = a.pkg }.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (a.icon != null) Image(a.icon, null, Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)))
                    else Spacer(Modifier.size(40.dp))
                    Spacer(Modifier.width(14.dp))
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text(a.name, style = MaterialTheme.typography.bodyLarge)
                        when {
                            own > 0 -> Text("$own own setting${if (own == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                            a.pkg in SUGGESTED && !on -> Text("Often a time sink", style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
                            on -> Text("Global settings", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Switch(on, { toggle(a.pkg, it) }, enabled = enabled)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun toggle(pkg: String, on: Boolean) = Store.update { c -> c.copy(guarded = if (on) c.guarded + pkg else c.guarded - pkg) }
