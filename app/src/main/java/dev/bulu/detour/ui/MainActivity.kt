package dev.bulu.detour.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bulu.detour.core.INSTAGRAM
import dev.bulu.detour.core.YOUTUBE
import dev.bulu.detour.data.Store
import dev.bulu.detour.service.Gatekeeper
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var serviceOn by mutableStateOf(false)
    private var tick by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        serviceOn = Gatekeeper.isServiceOn(this)
        Store.update { c ->
            if (c.onboarded) c else c.copy(
                onboarded = true,
                guarded = DEFAULT_GUARDED.filter { isInstalled(this, it) }.toSet(),
            )
        }
        setContent {
            val cfg by Store.config.collectAsStateWithLifecycle()
            DetourTheme(cfg.theme) { Root(serviceOn, tick) }
        }
    }

    override fun onResume() {
        super.onResume()
        serviceOn = Gatekeeper.isServiceOn(this)
        tick = System.currentTimeMillis()
    }

    companion object {
        val DEFAULT_GUARDED = listOf(INSTAGRAM, YOUTUBE, "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")

        fun isInstalled(ctx: Context, pkg: String) = runCatching { ctx.packageManager.getApplicationInfo(pkg, 0) }.isSuccess

        fun openAccessibility(ctx: Context) =
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

        fun openAppInfo(ctx: Context) = ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private enum class Tab(val label: String) { TODAY("Today"), APPS("Apps"), FILTERS("Filters"), SETTINGS("Settings") }

@Composable
fun Root(serviceOn: Boolean, tick: Long, startTab: Int = 0) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    // Setup guide on start while the service is off; stays until closed so the user sees the steps tick off.
    var showSetup by rememberSaveable { mutableStateOf(!serviceOn) }
    val editUntil by Store.editUntil.collectAsStateWithLifecycle()
    val cfg by Store.config.collectAsStateWithLifecycle()
    var now by androidx.compose.runtime.remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tick) { while (!Still.on) { now = System.currentTimeMillis(); delay(1000) } }
    val canEdit = !cfg.strict || now < editUntil

    CompositionLocalProvider(LocalCanEdit provides canEdit) {
        if (showSetup) {
            SetupScreen(serviceOn, onChooseApps = { showSetup = false; tab = 1 }, onClose = { showSetup = false })
            return@CompositionLocalProvider
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Tab.entries.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = {
                                Icon(when (t) {
                                    Tab.TODAY -> Icons.Outlined.Insights
                                    Tab.APPS -> Icons.Outlined.Apps
                                    Tab.FILTERS -> Icons.Outlined.FilterAlt
                                    Tab.SETTINGS -> Icons.Outlined.Tune
                                }, null)
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (Tab.entries[tab]) {
                    Tab.TODAY -> TodayScreen(serviceOn, now, openTab = { tab = it }, openSetup = { showSetup = true })
                    Tab.APPS -> AppsScreen()
                    Tab.FILTERS -> FiltersScreen()
                    Tab.SETTINGS -> SettingsScreen(now)
                }
            }
        }
    }
}
