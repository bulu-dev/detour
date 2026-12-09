package dev.bulu.detour.data

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Phone-maker specific extras. Xiaomi/Redmi/POCO (MIUI, HyperOS) block activity starts from the background
 * unless "Display pop-up windows while running in the background" is allowed, and stop background apps
 * unless Autostart is on. Without both, the Detour screen does not appear and the service dies.
 */
object Oem {
    val isXiaomi = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

    private const val OP_BACKGROUND_START_ACTIVITY = 10021
    private const val OP_AUTO_START = 10008

    private fun miuiOp(ctx: Context, op: Int): Boolean? = runCatching {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val m = AppOpsManager::class.java.getMethod("checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
        (m.invoke(ops, op, Process.myUid(), ctx.packageName) as Int) == AppOpsManager.MODE_ALLOWED
    }.getOrNull()

    /** null = cannot tell on this phone. */
    fun backgroundPopupsAllowed(ctx: Context): Boolean? = if (isXiaomi) miuiOp(ctx, OP_BACKGROUND_START_ACTIVITY) else true
    fun autostartAllowed(ctx: Context): Boolean? = if (isXiaomi) miuiOp(ctx, OP_AUTO_START) else true

    /** Xiaomi's own permission page for this app ("Other permissions"), falling back to App info. */
    fun openPermissions(ctx: Context) {
        val tries = listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", ctx.packageName),
            Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter",
                "com.miui.permcenter.permissions.AppPermissionsEditorActivity").putExtra("extra_pkgname", ctx.packageName),
            appInfo(ctx),
        )
        start(ctx, tries)
    }

    fun openAutostart(ctx: Context) = start(ctx, listOf(
        Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        appInfo(ctx),
    ))

    private fun appInfo(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))

    private fun start(ctx: Context, tries: List<Intent>) {
        for (i in tries) {
            if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}
