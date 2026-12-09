package dev.bulu.detour.data

import android.content.Context
import android.content.SharedPreferences
import dev.bulu.detour.core.Rules
import dev.bulu.detour.core.Signals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.LocalDate
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** Per-app settings. null = use the global value. */
data class AppOverride(
    val waitSeconds: Int? = null,
    val minutes: Int? = null,
    val escalate: Boolean? = null,
    val relockOnLeave: Boolean? = null,
    val customPhrase: String? = null,
    val askPin: Boolean? = null,
) {
    val isEmpty get() = this == AppOverride()
    val count get() = listOf(waitSeconds, minutes, escalate, relockOnLeave, customPhrase, askPin).count { it != null }

    fun toJson() = JSONObject().apply {
        waitSeconds?.let { put("waitSeconds", it) }; minutes?.let { put("minutes", it) }
        escalate?.let { put("escalate", it) }; relockOnLeave?.let { put("relockOnLeave", it) }
        customPhrase?.let { put("customPhrase", it) }; askPin?.let { put("askPin", it) }
    }

    companion object {
        fun from(o: JSONObject) = AppOverride(
            waitSeconds = if (o.has("waitSeconds")) o.getInt("waitSeconds") else null,
            minutes = if (o.has("minutes")) o.getInt("minutes") else null,
            escalate = if (o.has("escalate")) o.getBoolean("escalate") else null,
            relockOnLeave = if (o.has("relockOnLeave")) o.getBoolean("relockOnLeave") else null,
            customPhrase = if (o.has("customPhrase")) o.getString("customPhrase") else null,
            askPin = if (o.has("askPin")) o.getBoolean("askPin") else null,
        )
    }
}

/** The settings that really apply to one app: its own value where set, the global one otherwise. */
data class Effective(
    val waitSeconds: Int,
    val minutes: Int,
    val escalate: Boolean,
    val relockOnLeave: Boolean,
    val customPhrase: String,
    val askPin: Boolean,
) {
    /** True if [next] makes the gate easier to pass than this (locked in strict mode). */
    fun loosenedBy(next: Effective) = next.waitSeconds < waitSeconds || next.minutes > minutes ||
        (escalate && !next.escalate) || (relockOnLeave && !next.relockOnLeave) || (askPin && !next.askPin) ||
        next.customPhrase != customPhrase
}

data class Config(
    val onboarded: Boolean = false,
    val guarded: Set<String> = emptySet(),
    val rules: Map<String, Boolean> = Rules.all.associate { it.key to it.defaultOn },
    val signals: Map<String, List<String>> = Signals.defaults(),
    val waitSeconds: Int = 10,
    val escalate: Boolean = true,
    val minutes: Int = 5,
    val relockOnLeave: Boolean = true,
    val pinHash: String = "",
    val customPhrase: String = "",
    val ownMotivations: List<String> = emptyList(),
    val builtInMotivations: Boolean = true,
    val igAllowFromChat: Boolean = false,
    val strict: Boolean = false,
    val inspector: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val overrides: Map<String, AppOverride> = emptyMap(),
) {
    fun effective(pkg: String): Effective {
        val o = overrides[pkg] ?: AppOverride()
        return Effective(
            waitSeconds = o.waitSeconds ?: waitSeconds,
            minutes = o.minutes ?: minutes,
            escalate = o.escalate ?: escalate,
            relockOnLeave = o.relockOnLeave ?: relockOnLeave,
            customPhrase = o.customPhrase ?: customPhrase,
            askPin = pinHash.isNotEmpty() && (o.askPin ?: true),
        )
    }

    fun withOverride(pkg: String, f: (AppOverride) -> AppOverride): Config {
        val n = f(overrides[pkg] ?: AppOverride())
        return copy(overrides = if (n.isEmpty) overrides - pkg else overrides + (pkg to n))
    }

    val enabledRules get() = rules.filterValues { it }.keys
    val motivations get() = (if (builtInMotivations) dev.bulu.detour.core.Phrase.motivations else emptyList()) + ownMotivations

    fun toJson(): String = JSONObject().apply {
        put("v", 1)
        put("onboarded", onboarded)
        put("guarded", JSONArray(guarded.toList()))
        put("rules", JSONObject(rules as Map<*, *>))
        put("signals", JSONObject().apply { signals.forEach { (k, v) -> put(k, JSONArray(v)) } })
        put("waitSeconds", waitSeconds); put("escalate", escalate); put("minutes", minutes)
        put("relockOnLeave", relockOnLeave); put("pinHash", pinHash); put("customPhrase", customPhrase)
        put("ownMotivations", JSONArray(ownMotivations)); put("builtInMotivations", builtInMotivations)
        put("igAllowFromChat", igAllowFromChat); put("strict", strict); put("inspector", inspector)
        put("theme", theme.name)
        put("overrides", JSONObject().apply { overrides.forEach { (k, v) -> put(k, v.toJson()) } })
    }.toString()

    companion object {
        private fun JSONArray?.strings() = if (this == null) emptyList() else (0 until length()).map { getString(it) }

        fun fromJson(s: String?): Config {
            if (s.isNullOrBlank()) return Config()
            val d = Config()
            return runCatching {
                val o = JSONObject(s)
                val rules = d.rules.toMutableMap()
                o.optJSONObject("rules")?.let { r -> r.keys().forEach { k -> if (k in rules) rules[k] = r.getBoolean(k) } }
                val sig = d.signals.toMutableMap()
                o.optJSONObject("signals")?.let { r -> r.keys().forEach { k -> if (k in sig) sig[k] = r.getJSONArray(k).strings() } }
                Config(
                    onboarded = o.optBoolean("onboarded"),
                    guarded = o.optJSONArray("guarded").strings().toSet(),
                    rules = rules, signals = sig,
                    waitSeconds = o.optInt("waitSeconds", d.waitSeconds),
                    escalate = o.optBoolean("escalate", d.escalate),
                    minutes = o.optInt("minutes", d.minutes),
                    relockOnLeave = o.optBoolean("relockOnLeave", d.relockOnLeave),
                    pinHash = o.optString("pinHash"),
                    customPhrase = o.optString("customPhrase"),
                    ownMotivations = o.optJSONArray("ownMotivations").strings(),
                    builtInMotivations = o.optBoolean("builtInMotivations", true),
                    igAllowFromChat = o.optBoolean("igAllowFromChat"),
                    strict = o.optBoolean("strict"),
                    inspector = o.optBoolean("inspector"),
                    theme = runCatching { ThemeMode.valueOf(o.optString("theme")) }.getOrDefault(ThemeMode.SYSTEM),
                    overrides = o.optJSONObject("overrides")?.let { r ->
                        r.keys().asSequence().associateWith { AppOverride.from(r.getJSONObject(it)) }.filterValues { !it.isEmpty }
                    } ?: emptyMap(),
                )
            }.getOrDefault(d)
        }
    }
}

data class AppDay(val opens: Int = 0, val turnedBack: Int = 0)

/** Counters for one day. */
data class Day(
    val opens: Int = 0,
    val turnedBack: Int = 0,
    val blocked: Int = 0,
    val hidden: Int = 0,
    val reasons: Map<String, Int> = emptyMap(),
    /** Per app: opens and turned back. */
    val apps: Map<String, AppDay> = emptyMap(),
) {
    fun app(pkg: String) = apps[pkg] ?: AppDay()
    fun withApp(pkg: String, f: (AppDay) -> AppDay) = copy(apps = apps + (pkg to f(app(pkg))))

    fun toJson() = JSONObject().apply {
        put("o", opens); put("t", turnedBack); put("b", blocked); put("h", hidden)
        put("r", JSONObject(reasons as Map<*, *>))
        put("a", JSONObject().apply { apps.forEach { (k, v) -> put(k, JSONArray(listOf(v.opens, v.turnedBack))) } })
    }

    companion object {
        fun from(o: JSONObject) = Day(
            o.optInt("o"), o.optInt("t"), o.optInt("b"), o.optInt("h"),
            o.optJSONObject("r")?.let { r -> r.keys().asSequence().associateWith { r.getInt(it) } } ?: emptyMap(),
            o.optJSONObject("a")?.let { r ->
                r.keys().asSequence().associateWith { k -> r.getJSONArray(k).let { AppDay(it.optInt(0), it.optInt(1)) } }
            } ?: emptyMap(),
        )
    }
}

object Store {
    private lateinit var prefs: SharedPreferences
    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> = _config
    private val _stats = MutableStateFlow<Map<String, Day>>(emptyMap())
    val stats: StateFlow<Map<String, Day>> = _stats
    /** Settings edits unlocked in strict mode until this time. */
    val editUntil = MutableStateFlow(0L)

    @Volatile private var ready = false

    @Synchronized
    fun init(ctx: Context) {
        if (ready) return
        prefs = ctx.applicationContext.getSharedPreferences("detour", Context.MODE_PRIVATE)
        _config.value = Config.fromJson(prefs.getString("config", null))
        _stats.value = runCatching {
            val o = JSONObject(prefs.getString("stats", "{}")!!)
            o.keys().asSequence().associateWith { Day.from(o.getJSONObject(it)) }
        }.getOrDefault(emptyMap())
        ready = true
    }

    fun update(f: (Config) -> Config) {
        val n = f(_config.value)
        _config.value = n
        prefs.edit().putString("config", n.toJson()).commit()
    }

    fun today(): String = LocalDate.now().toString()
    fun day(date: String = today()) = _stats.value[date] ?: Day()

    fun count(f: (Day) -> Day) {
        val key = today()
        val m = _stats.value.toMutableMap()
        m[key] = f(m[key] ?: Day())
        // Keep 90 days.
        val cut = LocalDate.now().minusDays(90).toString()
        m.keys.filter { it < cut }.forEach { m.remove(it) }
        _stats.value = m
        prefs.edit().putString("stats", JSONObject().apply { m.forEach { (k, v) -> put(k, v.toJson()) } }.toString()).commit()
    }

    fun canEdit(): Boolean = !_config.value.strict || System.currentTimeMillis() < editUntil.value

    // Unlocks survive a service restart.
    fun saveUnlocks(m: Map<String, Long>) =
        prefs.edit().putString("unlocks", JSONObject(m as Map<*, *>).toString()).commit()

    fun loadUnlocks(): Map<String, Long> = runCatching {
        val o = JSONObject(prefs.getString("unlocks", "{}")!!)
        o.keys().asSequence().associateWith { o.getLong(it) }
    }.getOrDefault(emptyMap())
}

object Pin {
    fun hash(pin: String, salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }): String {
        val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded
        return hex(salt) + ":" + hex(k)
    }

    fun check(pin: String, stored: String): Boolean {
        val parts = stored.split(':')
        if (parts.size != 2) return false
        return hash(pin, unhex(parts[0])) == stored
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
