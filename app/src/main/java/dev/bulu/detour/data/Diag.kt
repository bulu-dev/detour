package dev.bulu.detour.data

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small on-device log of what Detour decided (app in front, gate started/visible, fallbacks, crashes),
 * so a problem on the phone can be shared from Settings → Diagnostics. Never contains screen content.
 */
object Diag {
    private var file: File? = null
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private const val MAX = 400

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "diag.log")
        file = f
        // Keep the tail only.
        runCatching { if (f.exists()) f.readLines().takeLast(MAX).let { f.writeText(it.joinToString("\n", postfix = "\n")) } }
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            log("CRASH in ${t.name}: ${e.stackTraceToString().lines().take(14).joinToString(" | ")}")
            prev?.uncaughtException(t, e)
        }
        log("start: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
    }

    @Synchronized
    fun log(msg: String) {
        runCatching { file?.appendText("${fmt.format(Date())}  $msg\n") }
    }

    fun read(): String = runCatching { file?.readText() }.getOrNull().orEmpty()

    @Synchronized
    fun clear() { runCatching { file?.writeText("") } }
}
