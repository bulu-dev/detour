package dev.bulu.detour

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import dev.bulu.detour.core.Phrase
import dev.bulu.detour.core.Reason
import dev.bulu.detour.data.Store
import dev.bulu.detour.data.ThemeMode
import dev.bulu.detour.ui.DetourTheme
import dev.bulu.detour.ui.GateInput
import dev.bulu.detour.ui.GateScreen
import dev.bulu.detour.ui.Root
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Design screenshots for review: ./gradlew :app:testDebugUnitTest -Pshots=true  ->  shots/ */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-mdpi")
class ShotsTest {
    @Before fun setup() {
        assumeTrue(System.getProperty("detour.shots") == "true")
        dev.bulu.detour.ui.Still.on = true
        Store.init(RuntimeEnvironment.getApplication())
        Store.count { it.copy(turnedBack = 6, opens = 2, blocked = 9, hidden = 31, reasons = mapOf("MESSAGE" to 1, "BORED" to 1)) }
    }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) =
        captureRoboImage("../shots/$name.png") { DetourTheme(mode) { content() } }

    private val gate = GateInput("Instagram", null, false, Phrase.motivations[0], 10, 2, 6, "", false, "", 5)

    @Test fun gate() = shot("gate_dark", ThemeMode.DARK) { GateScreen(gate, {}, { _, _ -> }) }
    @Test fun gateReason() = shot("gate_reason_dark", ThemeMode.DARK) { GateScreen(gate, {}, { _, _ -> }, startReason = Reason.BORED) }
    @Test fun gateLight() = shot("gate_light", ThemeMode.LIGHT) { GateScreen(gate, {}, { _, _ -> }, startReason = Reason.MESSAGE) }
    @Test fun today() = shot("today_dark", ThemeMode.DARK) { Root(serviceOn = true, tick = 0) }
    @Test fun todayLight() = shot("today_light", ThemeMode.LIGHT) { Root(serviceOn = true, tick = 0) }
    @Test fun setupGuide() = shot("setup_dark", ThemeMode.DARK) { Root(serviceOn = false, tick = 0) }
    @Test fun setupDone() = shot("setup_done_light", ThemeMode.LIGHT) { dev.bulu.detour.ui.SetupScreen(true, {}, {}) }
    @Test fun appSettings() = shot("app_settings_dark", ThemeMode.DARK) {
        Store.update { c -> c.copy(guarded = c.guarded + "com.instagram.android").withOverride("com.instagram.android") { it.copy(waitSeconds = 30, minutes = 2) } }
        Store.count { d -> d.withApp("com.instagram.android") { it.copy(opens = 1, turnedBack = 4) } }
        dev.bulu.detour.ui.AppSettingsScreen("com.instagram.android") {}
    }
    @Test fun apps() = shot("apps_dark", ThemeMode.DARK) { Root(serviceOn = true, tick = 0, startTab = 1) }
    @Test fun filters() = shot("filters_dark", ThemeMode.DARK) { Root(serviceOn = true, tick = 0, startTab = 2) }
    @Test fun settings() = shot("settings_dark", ThemeMode.DARK) { Root(serviceOn = true, tick = 0, startTab = 3) }
}
