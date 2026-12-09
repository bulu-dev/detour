package dev.bulu.detour.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import dev.bulu.detour.core.FlatNode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Screen inspector: a small floating button in YouTube/Instagram that saves what the app shows
 * (view ids, texts, descriptions, positions). Used to fix the detection without a computer.
 */
class Inspector(private val service: DetourService, private val wm: WindowManager) {
    private var bubble: View? = null
    private var pkg = ""

    fun showFor(p: String, on: Boolean) {
        pkg = p
        if (!on) { bubble?.let { runCatching { wm.removeView(it) } }; bubble = null; return }
        if (bubble != null) return
        val v = Bubble(service) { capture() }
        val size = (v.dp * 52).toInt()
        val lp = WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL; x = (v.dp * 8).toInt() }
        if (runCatching { wm.addView(v, lp) }.isSuccess) bubble = v
    }

    private fun capture() {
        val text = service.captureScreen() ?: return
        val f = save(service, pkg, text)
        (bubble as? Bubble)?.flash()
        android.widget.Toast.makeText(service, "Screen saved: ${f.name}", android.widget.Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("ViewConstructor")
    private class Bubble(ctx: Context, val onTap: () -> Unit) : View(ctx) {
        val dp = resources.displayMetrics.density
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 0x2A, 0x29, 0x34) }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp * 2.5f; color = Color.rgb(0x8F, 0xE3, 0xC0) }
        private var hot = false

        fun flash() { hot = true; invalidate(); postDelayed({ hot = false; invalidate() }, 400) }

        override fun onDraw(c: Canvas) {
            val r = width / 2f
            c.drawCircle(r, r, r - dp * 2, bg)
            c.drawCircle(r, r, r * 0.42f, ring.apply { style = if (hot) Paint.Style.FILL else Paint.Style.STROKE })
            c.drawCircle(r, r, r - dp * 3, ring.apply { style = Paint.Style.STROKE })
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP) onTap()
            return true
        }
    }

    companion object {
        fun dir(ctx: Context) = File(ctx.filesDir, "inspector").apply { mkdirs() }

        fun list(ctx: Context): List<File> = dir(ctx).listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

        fun save(ctx: Context, pkg: String, text: String): File {
            val app = pkg.substringAfterLast('.')
            val f = File(dir(ctx), "${app}_${SimpleDateFormat("MMdd-HHmmss", Locale.US).format(Date())}.txt")
            f.writeText(text)
            list(ctx).drop(40).forEach { it.delete() }
            return f
        }

        fun line(n: FlatNode, depth: Int) = buildString {
            append("  ".repeat(depth.coerceAtMost(30)))
            append(n.cls.ifEmpty { "?" })
            if (n.id.isNotEmpty()) append(" #").append(n.id)
            if (n.text.isNotBlank()) append(" text=\"").append(n.text.take(80).replace('\n', ' ')).append('"')
            if (n.desc.isNotBlank()) append(" desc=\"").append(n.desc.take(120).replace('\n', ' ')).append('"')
            val flags = listOfNotNull(
                "sel".takeIf { n.selected }, "foc".takeIf { n.focused }, "edit".takeIf { n.editable },
                "hint".takeIf { n.showingHint }, "click".takeIf { n.clickable }, "scroll".takeIf { n.scrollable },
            )
            if (flags.isNotEmpty()) append(" [").append(flags.joinToString(",")).append(']')
            append(" @").append(n.box.l).append(',').append(n.box.t).append(' ').append(n.box.w).append('x').append(n.box.h)
        }

        fun dump(root: AccessibilityNodeInfo, nodes: List<Pair<FlatNode, Int>>): String = buildString {
            append("# Detour screen capture\n# app: ").append(root.packageName).append('\n')
            append("# time: ").append(Date()).append("\n# nodes: ").append(nodes.size).append("\n\n")
            nodes.forEach { (n, d) -> append(line(n, d)).append('\n') }
        }
    }
}
