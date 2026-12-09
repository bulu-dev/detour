package dev.bulu.detour.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dev.bulu.detour.core.Escalation
import dev.bulu.detour.data.Diag
import dev.bulu.detour.data.Store
import dev.bulu.detour.service.Gatekeeper

/** The obstacle shown in front of a guarded app. */
class GateActivity : ComponentActivity() {
    private var input by mutableStateOf<GateInput?>(null)
    private var pkg = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        load(intent, savedInstanceState?.getString("motivation"))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = turnBack()
        })
        setContent {
            DetourTheme(Store.config.value.theme) {
                input?.let { GateScreen(it, onTurnBack = ::turnBack, onOpen = { r, m -> open(r.name, m) }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val p = intent.getStringExtra(EXTRA_PKG) ?: return
        setIntent(intent)
        // A retried start for the same app keeps the screen as it is (typed text, motivation).
        if (p == pkg && input != null && !intent.getBooleanExtra(EXTRA_EXPIRED, false)) return
        load(intent)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        input?.let { out.putString("motivation", it.motivation) }
    }

    private fun load(i: Intent, keepMotivation: String? = null) {
        pkg = i.getStringExtra(EXTRA_PKG) ?: run { finish(); return }
        Diag.log("gate loaded for $pkg")
        Gatekeeper.gateOpenFor = pkg
        val cfg = Store.config.value
        val day = Store.day()
        val eff = cfg.effective(pkg)
        // Escalation counts this app's opens today, so a rarely used app is not punished for another one.
        val appOpens = day.app(pkg).opens
        val (name, icon) = appInfo(this, pkg)
        val motivations = cfg.motivations.ifEmpty { listOf("What did you open your phone for?") }
        input = GateInput(
            appName = name, icon = icon,
            expired = i.getBooleanExtra(EXTRA_EXPIRED, false),
            motivation = keepMotivation ?: motivations.random(),
            waitSeconds = Escalation.waitSeconds(eff.waitSeconds, appOpens, eff.escalate),
            opensToday = day.opens, turnedBackToday = day.turnedBack,
            customPhrase = eff.customPhrase,
            extraHard = eff.escalate && appOpens >= 5,
            pinHash = if (eff.askPin) cfg.pinHash else "",
            minutes = eff.minutes,
        )
    }

    override fun onResume() { super.onResume(); Gatekeeper.gateVisible = true; Diag.log("gate visible"); dev.bulu.detour.service.DetourService.running?.hideShield() }
    override fun onPause() { super.onPause(); Gatekeeper.gateVisible = false }

    private fun turnBack() {
        Store.count { d -> d.copy(turnedBack = d.turnedBack + 1).withApp(pkg) { it.copy(turnedBack = it.turnedBack + 1) } }
        Gatekeeper.unlocks.lock(pkg)
        Store.saveUnlocks(Gatekeeper.unlocks.until)
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        // Keep gateOpenFor: suppresses a relaunch while the guarded app still sends events on its way out.
        Gatekeeper.gateOpenedAt = System.currentTimeMillis()
        finish()
    }

    private fun open(reason: String, minutes: Int) {
        Diag.log("unlocked $pkg for $minutes min ($reason)")
        Store.count { d ->
            d.copy(opens = d.opens + 1, reasons = d.reasons + (reason to (d.reasons[reason] ?: 0) + 1))
                .withApp(pkg) { it.copy(opens = it.opens + 1) }
        }
        Gatekeeper.unlock(pkg, minutes)
        Gatekeeper.gateOpenFor = null
        finish()
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_EXPIRED = "expired"

        fun appInfo(ctx: Context, pkg: String): Pair<String, ImageBitmap?> = runCatching {
            val pm = ctx.packageManager
            val ai = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(ai).toString() to pm.getApplicationIcon(ai).toBitmap(96, 96).asImageBitmap()
        }.getOrDefault(fallbackName(pkg) to null)

        /** Readable name when the app is not visible to us (uninstalled): skip generic parts like com, android, app. */
        fun fallbackName(pkg: String) = pkg.split('.').filter { it !in setOf("com", "org", "android", "app", "ss", "ugc", "google") }
            .maxByOrNull { it.length }.orEmpty().ifEmpty { pkg }.replaceFirstChar { it.uppercase() }
    }
}
