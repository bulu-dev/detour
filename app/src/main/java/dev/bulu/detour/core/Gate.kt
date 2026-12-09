package dev.bulu.detour.core

/** Why someone opens a guarded app. The phrase to type depends on it. */
enum class Reason(val chip: String, val clause: String) {
    MESSAGE("Reply to a message", "to reply to a message"),
    SEARCH("Look up something", "to look up one specific thing"),
    POST("Post something", "to post something"),
    BORED("Just bored", "because I am bored"),
}

object Phrase {
    /** Letters and digits only, lower case, single spaces: case and punctuation never fail a try. */
    fun normalize(s: String) = s.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("").trim().replace(Regex("\\s+"), " ")

    fun matches(typed: String, target: String) = normalize(typed).isNotEmpty() && normalize(typed) == normalize(target)

    /** How many leading characters of the target are already typed correctly (for the live highlight). */
    fun correctPrefix(typed: String, target: String): Int {
        val t = normalize(typed); val g = normalize(target)
        var i = 0
        while (i < t.length && i < g.length && t[i] == g[i]) i++
        return i
    }

    /**
     * Typing adds a few characters at a time; swipe typing adds one word. Several words at once is a paste
     * of the sentence and is rejected.
     */
    fun acceptEdit(old: String, new: String): Boolean {
        if (new.length <= old.length + 2) return true
        if (new.length - old.length > 16) return false
        var p = 0
        while (p < old.length && p < new.length && old[p] == new[p]) p++
        val added = new.substring(p, p + (new.length - old.length).coerceAtMost(new.length - p))
        return added.trim().split(' ').filter { it.isNotEmpty() }.size <= 1
    }

    fun build(app: String, reason: Reason, custom: String, extraHard: Boolean): String {
        val base = custom.trim().takeIf { it.isNotEmpty() }?.replace("{app}", app)
            ?: if (reason == Reason.BORED) "I am opening $app because I am bored and I know a feed will not fix that"
            else "I am opening $app on purpose ${reason.clause} and I will close it when I am done"
        return if (extraHard) "$base. I have already used it a lot today and I choose this anyway" else base
    }

    val motivations = listOf(
        "The feed is endless. Your evening is not.",
        "You were looking for something. A feed will not hand it to you.",
        "One more swipe is how the last hour disappeared.",
        "Bored is fine. Bored is where ideas start.",
        "Future you will not remember a single Short from today.",
        "They are paid to keep you here. You are not paid to stay.",
        "What did you open your phone for?",
        "Ten minutes of scrolling feels like one. Check the clock afterwards.",
        "Read a page. Call a friend. Stretch. Anything with a beginning and an end.",
        "Nothing in there is urgent. If it were, someone would call.",
        "The best part of your day will not happen in this app.",
        "Attention is the only thing you spend that you can never earn back.",
        "Short videos, long evenings.",
        "You are the product being sold here, not the customer.",
        "Close the loop: reply, then leave.",
        "Your thumb is not tired. Your brain is.",
        "Scrolling is resting with the lights still on.",
        "Every app you skip today makes tomorrow's skip easier.",
        "Would you invite this feed into your living room for an hour?",
        "Be the person who checks in, not the one who gets stuck.",
    )
}

/**
 * Which guarded apps are currently unlocked. Pure and clock-injected so it can be tested.
 * An unlock ends when its time runs out, or (if [relockOnLeave]) when the app was left for longer than [grace].
 */
class Unlocks(private val clock: () -> Long = System::currentTimeMillis, val grace: Long = 45_000) {
    val until = mutableMapOf<String, Long>()
    private val leftAt = mutableMapOf<String, Long>()
    var foreground: String? = null
        private set

    /** Restores saved unlocks, ignoring ones that cannot be real (clock changed, corrupt data). */
    fun restore(saved: Map<String, Long>) {
        val now = clock()
        saved.forEach { (k, v) -> if (v > now && v - now <= 16 * 60_000L && k !in until) until[k] = v }
    }

    fun unlock(pkg: String, minutes: Int) {
        until[pkg] = clock() + minutes * 60_000L
        leftAt.remove(pkg)
    }

    fun lock(pkg: String) { until.remove(pkg); leftAt.remove(pkg) }

    fun remainingMs(pkg: String) = ((until[pkg] ?: 0L) - clock()).coerceAtLeast(0)

    /** Call when a new app comes to the front. */
    fun onForeground(pkg: String, relockOnLeave: Boolean) {
        val prev = foreground
        if (prev == pkg) return
        if (prev != null) leftAt[prev] = clock()
        if (relockOnLeave) leftAt[pkg]?.let { if (clock() - it > grace) until.remove(pkg) }
        leftAt.remove(pkg)
        foreground = pkg
    }

    fun isUnlocked(pkg: String) = clock() < (until[pkg] ?: 0L)
}

object Escalation {
    /** Each open today adds a few seconds of waiting, up to one minute. */
    fun waitSeconds(base: Int, opensToday: Int, escalate: Boolean) =
        if (!escalate) base else (base + 5 * opensToday).coerceAtMost(60).coerceAtLeast(base)
}
