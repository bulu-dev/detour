package dev.bulu.detour.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import dev.bulu.detour.core.Box
import dev.bulu.detour.core.Engine
import dev.bulu.detour.core.FlatNode
import dev.bulu.detour.core.INSTAGRAM
import dev.bulu.detour.core.Rules
import dev.bulu.detour.core.Unlocks
import dev.bulu.detour.core.YOUTUBE
import dev.bulu.detour.data.Diag
import dev.bulu.detour.data.Store
import dev.bulu.detour.ui.GateActivity

/** Shared between the service and the gate screen (same process). */
object Gatekeeper {
    val unlocks = Unlocks()
    @Volatile var gateOpenFor: String? = null
    @Volatile var gateOpenedAt = 0L
    /** Set by the gate screen while it is in front. */
    @Volatile var gateVisible = false

    fun unlock(pkg: String, minutes: Int) {
        unlocks.unlock(pkg, minutes)
        Store.saveUnlocks(unlocks.until)
    }

    fun lockAll() {
        unlocks.until.keys.toList().forEach { unlocks.lock(it) }
        Store.saveUnlocks(unlocks.until)
    }

    fun isServiceOn(ctx: Context): Boolean {
        val on = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return on.split(':').any { it.startsWith(ctx.packageName + "/") }
    }
}

class DetourService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var covers: Covers
    private lateinit var inspector: Inspector
    private var ignore = setOf<String>()
    private var evalPending = false
    private var lastEval = 0L
    private var currentPkg = ""
    private var lastBlockAt = 0L
    private var blockStreak = 0
    private var lastChatSeen = 0L
    private var chatPass = false
    private var lastExpiryCheck = 0L
    private var lastResync = 0L

    /**
     * Once a second while a guarded app is in front: catches an unlock running out while the app is idle
     * (no events), and a second guarded app opened while another gate was showing.
     */
    private val guardTick = object : Runnable {
        override fun run() {
            val pkg = currentPkg
            if (!ready() || pkg !in Store.config.value.guarded) return
            if (!Gatekeeper.unlocks.isUnlocked(pkg) && !Gatekeeper.gateVisible) {
                showGate(pkg, expired = Gatekeeper.unlocks.until.containsKey(pkg))
            }
            main.postDelayed(this, 1000)
        }
    }

    private lateinit var shield: Shield

    override fun onServiceConnected() {
        Diag.init(this)
        Store.init(this)
        covers = Covers(this, getSystemService(WindowManager::class.java))
        inspector = Inspector(this, getSystemService(WindowManager::class.java))
        shield = Shield(this, getSystemService(WindowManager::class.java))
        running = this
        Diag.log("service connected, guarded=${Store.config.value.guarded.size}" + if (dev.bulu.detour.data.Oem.isXiaomi) ", xiaomi bg popups=${dev.bulu.detour.data.Oem.backgroundPopupsAllowed(this)} autostart=${dev.bulu.detour.data.Oem.autostartAllowed(this)}" else "")
        Gatekeeper.unlocks.restore(Store.loadUnlocks())
        refreshIgnore()
    }

    private fun refreshIgnore() {
        val ime = runCatching { getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName } }.getOrDefault(emptyList())
        ignore = setOf(packageName, "com.android.systemui", "android") + ime
    }

    private fun ready() = ::covers.isInitialized && ::inspector.isInitialized && ::shield.isInitialized

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (!ready()) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName && Gatekeeper.gateVisible && shield.showing) shield.hide()
        if (pkg in ignore) {
            // Notification shade or quick settings: covers would float over it.
            if (pkg == "com.android.systemui" && e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) covers.clear()
            return
        }
        val cfg = Store.config.value

        if (pkg != currentPkg) {
            val isState = e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            // A popup from another app (permission dialog, share sheet) can end without a new state event:
            // resync from the window that is really active.
            val now = System.currentTimeMillis()
            val resync = !isState && now - lastResync > 500 && run {
                lastResync = now
                rootInActiveWindow?.packageName?.toString() == pkg
            }
            if (isState || resync) {
                if (isState) refreshIgnore()
                if (pkg in ignore) return
                currentPkg = pkg
                if (shield.pkg != pkg) shield.hide()
                if (pkg in cfg.guarded) Diag.log("front: $pkg (unlocked=${Gatekeeper.unlocks.isUnlocked(pkg)})")
                Gatekeeper.unlocks.onForeground(pkg, cfg.effective(pkg).relockOnLeave)
                covers.clear()
                chatPass = false
                main.removeCallbacks(guardTick)
                if (pkg in cfg.guarded) main.postDelayed(guardTick, 1000)
            } else return
        }
        inspector.showFor(pkg, cfg.inspector && !Gatekeeper.gateVisible && (pkg == YOUTUBE || pkg == INSTAGRAM || pkg in cfg.guarded))

        if (pkg in cfg.guarded) {
            val now = System.currentTimeMillis()
            val isState = e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            if (isState || now - lastExpiryCheck > 1500) {
                lastExpiryCheck = now
                if (!Gatekeeper.unlocks.isUnlocked(pkg)) showGate(pkg, expired = Gatekeeper.unlocks.until.containsKey(pkg))
            }
        }
        if ((pkg == YOUTUBE || pkg == INSTAGRAM) && Rules.all.any { it.pkg == pkg && it.key in cfg.enabledRules }) {
            scheduleEval()
        }
    }

    private fun showGate(pkg: String, expired: Boolean) {
        val now = System.currentTimeMillis()
        if (Gatekeeper.gateVisible || shield.pkg == pkg || (Gatekeeper.gateOpenFor == pkg && now - Gatekeeper.gateOpenedAt < 2500)) return
        Gatekeeper.gateOpenFor = pkg
        Gatekeeper.gateOpenedAt = now
        covers.clear()
        inspector.showFor(pkg, false)
        val started = startGate(pkg, expired)
        Diag.log("gate requested for $pkg (startActivity ok=$started)")
        // If the Detour screen did not come up (slow start or a blocked background start), hide the app behind a
        // full-screen cover. Tapping it opens the Detour screen; a tap in our own window may always start it.
        // Some phones (Xiaomi) drop the first background start silently: try once more before the shield.
        main.postDelayed({
            if (!Gatekeeper.gateVisible && currentPkg == pkg && !Gatekeeper.unlocks.isUnlocked(pkg)) {
                Diag.log("gate not visible after 0.6 s -> retry")
                startGate(pkg, expired)
            }
        }, 600)
        main.postDelayed({
            if (!Gatekeeper.gateVisible && currentPkg == pkg && !Gatekeeper.unlocks.isUnlocked(pkg)) {
                Diag.log("gate not visible after 1.5 s -> shield for $pkg (bg popups=${dev.bulu.detour.data.Oem.backgroundPopupsAllowed(this)})")
                shield.show(pkg, GateActivity.appInfo(this, pkg).first,
                    onOpen = { Diag.log("shield: continue"); Gatekeeper.gateOpenedAt = System.currentTimeMillis(); startGate(pkg, expired) },
                    onBack = {
                        Diag.log("shield: not now")
                        Store.count { d -> d.copy(turnedBack = d.turnedBack + 1).withApp(pkg) { it.copy(turnedBack = it.turnedBack + 1) } }
                        shield.hide()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    })
            }
        }, 1500)
    }

    /** The gate screen calls this when it is in front: the shield must not sit on top of it. */
    fun hideShield() = main.post { if (ready()) shield.hide() }

    private fun startGate(pkg: String, expired: Boolean) = runCatching {
        startActivity(Intent(this, GateActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(GateActivity.EXTRA_PKG, pkg)
            .putExtra(GateActivity.EXTRA_EXPIRED, expired))
    }.onFailure { Diag.log("startActivity failed: $it") }.isSuccess

    // -------------------------------------------------------------- filters

    private fun scheduleEval() {
        if (evalPending) return
        evalPending = true
        val wait = (180 - (System.currentTimeMillis() - lastEval)).coerceAtLeast(0)
        main.postDelayed({ evalPending = false; lastEval = System.currentTimeMillis(); evaluate() }, wait)
    }

    private fun screen(): Pair<Int, Int> {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.let { it.width() to it.height() }
        else resources.displayMetrics.let { it.widthPixels to it.heightPixels }
    }

    private fun evaluate() {
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg != currentPkg || (pkg != YOUTUBE && pkg != INSTAGRAM)) { covers.clear(); return }
        if (Gatekeeper.gateOpenFor == pkg && System.currentTimeMillis() - Gatekeeper.gateOpenedAt < 1500) return
        val cfg = Store.config.value
        val (w, h) = screen()
        val nodes = flatten(root)
        val d = Engine.evaluate(pkg, nodes, w, h, cfg.enabledRules, cfg.signals)
        val now = System.currentTimeMillis()
        if (d.inChat) lastChatSeen = now

        if (d.block != null) {
            if (d.block == "ig_viewer" && cfg.igAllowFromChat && (chatPass || now - lastChatSeen < 6000)) {
                chatPass = true
            } else {
                covers.clear()
                bounce(d.block, root)
                return
            }
        } else {
            chatPass = false
            if (now - lastBlockAt > 4000) blockStreak = 0
        }
        val before = covers.count
        covers.show(d.covers)
        if (before == 0 && d.covers.isNotEmpty()) Store.count { it.copy(hidden = it.hidden + 1) }
    }

    /** Leaves a blocked screen: back first; if that keeps landing on it, tap the Home tab or go to the launcher. */
    private fun bounce(rule: String, root: AccessibilityNodeInfo) {
        val now = System.currentTimeMillis()
        if (now - lastBlockAt < 600) return
        Diag.log("block $rule")
        blockStreak = if (now - lastBlockAt < 4000) blockStreak + 1 else 1
        lastBlockAt = now
        if (blockStreak == 1) {
            Store.count { it.copy(blocked = it.blocked + 1) }
            covers.toast(if (rule.startsWith("yt")) "Shorts are blocked" else "Reels are blocked")
        }
        when {
            blockStreak <= 2 -> performGlobalAction(GLOBAL_ACTION_BACK)
            blockStreak <= 4 && clickHomeTab(root) -> Unit
            else -> performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun clickHomeTab(root: AccessibilityNodeInfo): Boolean {
        val ids = listOf("feed_tab", "pivot_home", "home_tab")
        val labels = listOf("Home", "Startseite")
        val (_, h) = screen()
        val r = Rect()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var seen = 0
        while (stack.isNotEmpty() && seen < 1500) {
            val n = stack.removeLast(); seen++
            val id = n.viewIdResourceName?.substringAfter(":id/") ?: ""
            val label = (n.contentDescription ?: n.text ?: "").toString().trim()
            n.getBoundsInScreen(r)
            if ((ids.any { id.contains(it) } || labels.any { it.equals(label, true) }) && r.top > h * 0.75) {
                var c: AccessibilityNodeInfo? = n
                while (c != null && !c.isClickable) c = c.parent
                if (c?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return false
    }

    /** Lets a swipe that started on a cover reach the app underneath, so the feed still scrolls. */
    fun replaySwipe(path: android.graphics.Path, ms: Long) {
        covers.setTouchable(false)
        main.postDelayed({ covers.setTouchable(true) }, ms.coerceIn(60, 600) + 800)
        val g = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, ms.coerceIn(60, 600)))
            .build()
        val done = object : GestureResultCallback() {
            override fun onCompleted(d: android.accessibilityservice.GestureDescription?) { main.postDelayed({ covers.setTouchable(true) }, 60) }
            override fun onCancelled(d: android.accessibilityservice.GestureDescription?) { covers.setTouchable(true) }
        }
        if (!dispatchGesture(g, done, main)) covers.setTouchable(true)
    }

    fun captureScreen(): String? {
        val root = rootInActiveWindow ?: return null
        return Inspector.dump(root, flattenWithDepth(root))
    }

    override fun onInterrupt() { if (ready()) covers.clear() }

    override fun onUnbind(intent: Intent?): Boolean {
        Diag.log("service unbound")
        if (running === this) running = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        Diag.log("service destroyed")
        if (running === this) running = null
        main.removeCallbacksAndMessages(null)
        if (ready()) { covers.clear(); inspector.showFor("", false); shield.hide() }
        super.onDestroy()
    }

    companion object {
        /** Set while Android has the service bound and running. */
        @Volatile var running: DetourService? = null
        const val MAX_NODES = 1500

        fun shortId(n: AccessibilityNodeInfo) = n.viewIdResourceName?.substringAfter(":id/") ?: ""

        fun toFlat(n: AccessibilityNodeInfo, parent: Int, r: Rect): FlatNode {
            n.getBoundsInScreen(r)
            return FlatNode(
                id = shortId(n),
                text = n.text?.toString() ?: "",
                desc = n.contentDescription?.toString() ?: "",
                cls = n.className?.toString()?.substringAfterLast('.') ?: "",
                box = Box(r.left, r.top, r.right, r.bottom),
                parent = parent,
                selected = n.isSelected,
                focused = n.isFocused,
                editable = n.isEditable,
                showingHint = Build.VERSION.SDK_INT >= 26 && n.isShowingHintText,
                clickable = n.isClickable,
                scrollable = n.isScrollable,
            )
        }

        /** Depth-first, parents before children, invisible subtrees skipped. */
        fun flatten(root: AccessibilityNodeInfo): List<FlatNode> = flattenWithDepth(root).map { it.first }

        fun flattenWithDepth(root: AccessibilityNodeInfo): List<Pair<FlatNode, Int>> {
            val out = ArrayList<Pair<FlatNode, Int>>(256)
            val r = Rect()
            val stack = ArrayDeque<Triple<AccessibilityNodeInfo, Int, Int>>()
            stack.add(Triple(root, -1, 0))
            while (stack.isNotEmpty() && out.size < MAX_NODES) {
                val (n, parent, depth) = stack.removeLast()
                if (!n.isVisibleToUser) continue
                val idx = out.size
                out += toFlat(n, parent, r) to depth
                for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let { stack.add(Triple(it, idx, depth + 1)) }
            }
            return out
        }
    }
}
