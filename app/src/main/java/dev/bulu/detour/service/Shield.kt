package dev.bulu.detour.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Full-screen cover used when Android did not bring the Detour screen up by itself (slow start or a blocked
 * background start). A tap on it is a user action in our own window, so opening the Detour screen from here
 * is always allowed. The guarded app stays hidden underneath; nothing gets closed.
 */
class Shield(private val ctx: Context, private val wm: WindowManager) {
    private var view: View? = null
    var pkg: String? = null
        private set

    val showing get() = view != null

    @SuppressLint("SetTextI18n")
    fun show(pkg: String, appName: String, onOpen: () -> Unit, onBack: () -> Unit) {
        if (view != null && this.pkg == pkg) return
        hide()
        this.pkg = pkg
        val dp = ctx.resources.displayMetrics.density
        fun pill(text: String, filled: Boolean, click: () -> Unit) = TextView(ctx).apply {
            this.text = text
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setTextColor(if (filled) Color.rgb(0x0E, 0x3A, 0x2B) else Color.rgb(0xEC, 0xE9, 0xF4))
            background = GradientDrawable().apply {
                cornerRadius = 18 * dp
                if (filled) setColor(Color.rgb(0x8F, 0xE3, 0xC0)) else { setColor(Color.TRANSPARENT); setStroke((1.5f * dp).toInt(), Color.rgb(0x9A, 0x96, 0xA8)) }
            }
            setPadding(0, (18 * dp).toInt(), 0, (18 * dp).toInt())
            setOnClickListener { click() }
        }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(0x1F, 0x1E, 0x28))
            val side = (28 * dp).toInt()
            setPadding(side, 0, side, 0)
            isClickable = true
            addView(TextView(ctx).apply {
                text = "detour"; textSize = 15f; setTextColor(Color.rgb(0x8F, 0xE3, 0xC0))
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            })
            addView(TextView(ctx).apply {
                text = "Pause before $appName."
                textSize = 30f; setTextColor(Color.rgb(0xEC, 0xE9, 0xF4))
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, (10 * dp).toInt(), 0, (10 * dp).toInt())
            })
            addView(TextView(ctx).apply {
                text = "Tap continue to open the Detour screen, or go back."
                textSize = 16f; setTextColor(Color.rgb(0xCF, 0xCC, 0xDA))
                setPadding(0, 0, 0, (30 * dp).toInt())
            })
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(pill("Not now — take me back", true) { onBack() }, lp)
            addView(View(ctx), LinearLayout.LayoutParams(1, (12 * dp).toInt()))
            addView(pill("Continue to Detour", false) { onOpen() }, lp)
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        if (runCatching { wm.addView(root, p) }.isSuccess) view = root
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        pkg = null
    }
}
