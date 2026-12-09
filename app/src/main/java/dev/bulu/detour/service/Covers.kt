package dev.bulu.detour.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import dev.bulu.detour.core.Cover
import dev.bulu.detour.core.Rules
import kotlin.math.abs

/** Overlay windows that sit exactly on top of hidden parts of another app. */
class Covers(private val service: DetourService, private val wm: WindowManager) {
    private val views = mutableListOf<CoverView>()
    private var touchable = true
    private var toastView: View? = null
    private val main = Handler(Looper.getMainLooper())

    val count get() = views.size

    private fun params(c: Cover) = WindowManager.LayoutParams(
        c.box.w, c.box.h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = c.box.l; y = c.box.t
        if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    fun show(all: List<Cover>) {
        val list = all.filter { it.box.w > 4 && it.box.h > 4 }
        while (views.size > list.size) runCatching { wm.removeView(views.removeAt(views.lastIndex)) }
        list.forEachIndexed { i, c ->
            val label = Rules.byKey[c.rule]?.coverLabel ?: ""
            if (i < views.size) {
                val v = views[i]
                v.label = label
                if (v.cover != c) { v.cover = c; runCatching { wm.updateViewLayout(v, params(c)) } }
                v.invalidate()
            } else {
                val v = CoverView(service, label).also { it.cover = c }
                if (runCatching { wm.addView(v, params(c)) }.isSuccess) views += v
            }
        }
    }

    fun clear() { touchable = true; show(emptyList()) }

    fun setTouchable(t: Boolean) {
        if (touchable == t) return
        touchable = t
        views.forEach { v -> v.cover?.let { c -> runCatching { wm.updateViewLayout(v, params(c)) } } }
    }

    /** A small pill at the top of the screen, for "Shorts are blocked". */
    fun toast(text: String) {
        toastView?.let { runCatching { wm.removeView(it) } }
        val v = PillView(service, text)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = (v.dp * 64).toInt() }
        if (runCatching { wm.addView(v, p) }.isSuccess) {
            toastView = v
            v.alpha = 0f
            v.animate().alpha(1f).setDuration(160).start()
            main.postDelayed({
                v.animate().alpha(0f).setDuration(220).withEndAction { runCatching { wm.removeView(v) }; if (toastView === v) toastView = null }.start()
            }, 1600)
        }
    }

    @SuppressLint("ViewConstructor")
    private class CoverView(private val service: DetourService, var label: String) : View(service) {
        var cover: Cover? = null
        val dp = resources.displayMetrics.density
        private val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) Color.rgb(0x26, 0x25, 0x31) else Color.rgb(0xF1, 0xEF, 0xF6) }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = dp * 1.5f
            color = if (dark) Color.argb(110, 0x8F, 0xE3, 0xC0) else Color.argb(140, 0x2E, 0x9C, 0x78)
        }
        private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = dp * 2.2f; strokeCap = Paint.Cap.ROUND
            color = if (dark) Color.rgb(0x8F, 0xE3, 0xC0) else Color.rgb(0x2E, 0x9C, 0x78)
        }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.rgb(0xD6, 0xD3, 0xE2) else Color.rgb(0x45, 0x43, 0x52)
            textSize = 14 * dp; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        private val rect = RectF()
        private var downX = 0f; private var downY = 0f; private var downT = 0L
        private val path = Path()

        override fun onDraw(c: Canvas) {
            val inset = dp * 3
            rect.set(inset, inset, width - inset, height - inset)
            val r = minOf(dp * 18, rect.height() / 2)
            c.drawRoundRect(rect, r, r, bg)
            c.drawRoundRect(rect, r, r, stroke)
            // A small detour arrow as the mark.
            val s = minOf(dp * 22, rect.height() * 0.42f)
            val cx = width / 2f
            val showText = label.isNotEmpty() && height > dp * 70 && width > dp * 160
            val cy = if (showText) height / 2f - dp * 16 else height / 2f
            path.reset()
            path.moveTo(cx - s * 0.6f, cy + s * 0.5f)
            path.cubicTo(cx - s * 0.6f, cy - s * 0.6f, cx + s * 0.6f, cy - s * 0.6f, cx + s * 0.6f, cy + s * 0.1f)
            c.drawPath(path, accent)
            c.drawLine(cx + s * 0.6f, cy + s * 0.1f, cx + s * 0.35f, cy - s * 0.12f, accent)
            c.drawLine(cx + s * 0.6f, cy + s * 0.1f, cx + s * 0.82f, cy - s * 0.15f, accent)
            if (showText) {
                val lw = (width - dp * 40).toInt().coerceAtLeast(10)
                val layout = StaticLayout.Builder.obtain(label, 0, label.length, text, lw)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()
                c.save()
                c.translate((width - lw) / 2f, cy + s * 0.9f)
                layout.draw(c)
                c.restore()
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; downT = e.eventTime }
                MotionEvent.ACTION_UP -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dy) > dp * 24 || abs(dx) > dp * 24) {
                        val p = Path().apply { moveTo(downX, downY); lineTo(e.rawX, e.rawY) }
                        service.replaySwipe(p, e.eventTime - downT)
                    } else {
                        animate().scaleX(0.97f).scaleY(0.97f).setDuration(70).withEndAction {
                            animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                        }.start()
                    }
                }
            }
            return true
        }
    }

    @SuppressLint("ViewConstructor")
    private class PillView(ctx: Context, private val msg: String) : View(ctx) {
        val dp = resources.displayMetrics.density
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x2A, 0x29, 0x34) }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x8F, 0xE3, 0xC0) }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0xEC, 0xE9, 0xF4); textSize = 15 * dp; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        override fun onMeasure(w: Int, h: Int) =
            setMeasuredDimension((text.measureText(msg) + dp * 58).toInt(), (dp * 44).toInt())

        override fun onDraw(c: Canvas) {
            val r = height / 2f
            c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, bg)
            c.drawCircle(dp * 22, r, dp * 5, dot)
            c.drawText(msg, dp * 38, r - (text.descent() + text.ascent()) / 2, text)
        }
    }
}
