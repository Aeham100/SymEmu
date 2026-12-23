// Ui.kt: the look shared by the app's screens (no UI library: the APK stays small): colours for the light and dark theme,
// text, buttons, cards, and the drawing of a phone made from its catalogue entry
package com.symemu.android

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.LinearLayout
import android.widget.TextView

class Palette(val dark: Boolean) {
    val background = if (dark) 0xFF0F1417.toInt() else 0xFFF3F6F7.toInt()
    val card = if (dark) 0xFF1A2126.toInt() else 0xFFFFFFFF.toInt()
    val line = if (dark) 0xFF2B353C.toInt() else 0xFFDCE3E6.toInt()
    val text = if (dark) 0xFFE8EEF0.toInt() else 0xFF14201F.toInt()
    val dim = if (dark) 0xFF9FADB3.toInt() else 0xFF55646B.toInt()
    val accent = if (dark) 0xFF4CC9B0.toInt() else 0xFF00796B.toInt()
    val onAccent = if (dark) 0xFF06231E.toInt() else 0xFFFFFFFF.toInt()
    val good = if (dark) 0xFF6FD08C.toInt() else 0xFF1E7D3C.toInt()
    val warn = if (dark) 0xFFE9B44C.toInt() else 0xFF8A5A00.toInt()
    val bad = if (dark) 0xFFF28B82.toInt() else 0xFFB3261E.toInt()

    fun proof(p: Proof) = when (p) { Proof.INCLUDED, Proof.ANDROID -> good; Proof.DESKTOP -> dim; Proof.DRAFT -> warn }
}

class Ui(val ctx: Context) {
    val c = Palette((ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    private val d = ctx.resources.displayMetrics.density
    fun dp(v: Int) = (v * d + 0.5f).toInt()

    fun column(pad: Int = 0) = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; dp(pad).let { setPadding(it, it, it, it) } }
    fun row() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun text(s: CharSequence, size: Float = 14f, color: Int = c.text, bold: Boolean = false) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun shape(fill: Int, radius: Int = 14, stroke: Int = 0) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }

    fun pressable(fill: Int, radius: Int = 14, stroke: Int = 0): Drawable =
        RippleDrawable(ColorStateList.valueOf(if (c.dark) 0x33FFFFFF else 0x22000000), shape(fill, radius, stroke), shape(Color.WHITE, radius))

    fun button(label: String, primary: Boolean = false, color: Int? = null, f: () -> Unit) = text(label, 15f,
        if (primary) c.onAccent else (color ?: c.accent), bold = true).apply {
        gravity = Gravity.CENTER
        minHeight = dp(48)
        setPadding(dp(18), dp(10), dp(18), dp(10))
        background = pressable(if (primary) c.accent else c.card, 24, if (primary) 0 else c.line)
        isClickable = true
        isFocusable = true
        setOnClickListener { f() }
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(v: View, i: android.view.accessibility.AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.Button"
            }
        }
    }

    fun gap(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    /** a root view's padding follows the system bars and the camera cut-out (edge to edge since targetSdk 35) */
    fun insets(v: View, extra: Int = 0) = v.setOnApplyWindowInsetsListener { w, ins ->
        val e = dp(extra)
        if (Build.VERSION.SDK_INT >= 30) {
            val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            w.setPadding(b.left + e, b.top + e, b.right + e, b.bottom + e)
        } else {
            @Suppress("DEPRECATION")
            w.setPadding(ins.systemWindowInsetLeft + e, ins.systemWindowInsetTop + e, ins.systemWindowInsetRight + e, ins.systemWindowInsetBottom + e)
        }
        ins
    }

    /** dark icons in the system bars on a light background; call after setContentView */
    fun bars(w: Window) {
        if (Build.VERSION.SDK_INT >= 30) {
            val m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            w.insetsController?.setSystemBarsAppearance(if (c.dark) 0 else m, m)
        } else {
            @Suppress("DEPRECATION")
            w.decorView.systemUiVisibility = if (c.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        w.decorView.setBackgroundColor(c.background)
    }
}

/** full screen while a phone runs */
fun hideBars(w: Window) {
    if (Build.VERSION.SDK_INT >= 30) w.insetsController?.let {
        it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        it.hide(WindowInsets.Type.systemBars())
    } else @Suppress("DEPRECATION") {
        w.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
}

/** a small drawing of the phone: its screen's real proportions and its kind of keys */
class PhoneArt(private val m: PhoneModel, private val c: Palette) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(cv: Canvas) {
        val b = bounds
        val wide = m.width > m.height
        val ar = m.width.toFloat() / m.height
        // the body around the screen: a wide phone lies, the others stand
        val bh = if (wide) b.height() * 0.70f else b.height() * 0.94f
        val bw = if (wide) b.width() * 0.96f else bh * (if (m.pad == Pad.FRONT) 0.52f else 0.46f)
        val body = RectF(b.exactCenterX() - bw / 2, b.exactCenterY() - bh / 2, b.exactCenterX() + bw / 2, b.exactCenterY() + bh / 2)
        p.style = Paint.Style.FILL
        p.color = if (c.dark) 0xFF3A464D.toInt() else 0xFF37474F.toInt()
        val r = bh * 0.09f
        cv.drawRoundRect(body, r, r, p)
        val pad = bw * 0.08f
        val keysH = if (wide) bh * 0.34f else if (m.pad == Pad.FRONT) bh * 0.10f else bh * 0.40f
        val aw = bw - 2 * pad
        val ah = bh - keysH - 2 * pad
        val sw = minOf(aw, ah * ar)
        val sh = sw / ar
        val s = RectF(b.exactCenterX() - sw / 2, body.top + pad, b.exactCenterX() + sw / 2, body.top + pad + sh)
        p.color = hue()
        cv.drawRect(s, p)
        p.color = 0x55FFFFFF
        cv.drawRect(s.left, s.top, s.right, s.top + s.height() * 0.13f, p)
        p.color = 0xFFB0BEC5.toInt()
        val rows = if (m.pad == Pad.FRONT) 1 else 4
        val cols = if (m.pad == Pad.QWERTY) 10 else 3
        val top = s.bottom + pad
        val ch = (body.bottom - pad * 0.7f - top) / rows
        for (y in 0 until rows) for (x in 0 until cols) {
            val kw = aw / cols
            val cx = body.left + pad + kw * (x + 0.5f)
            val cy = top + ch * (y + 0.5f)
            cv.drawRoundRect(RectF(cx - kw * 0.34f, cy - ch * 0.28f, cx + kw * 0.34f, cy + ch * 0.28f), 2f, 2f, p)
        }
    }

    private fun hue(): Int = when (m.group) {
        "Included" -> 0xFF26A69A.toInt()
        "S60 1st Edition" -> 0xFF7E57C2.toInt()
        "S60 2nd Edition" -> 0xFF5C6BC0.toInt()
        "S60 3rd Edition" -> 0xFF1E88E5.toInt()
        "S60 5th Edition" -> 0xFF039BE5.toInt()
        "Symbian^3, Anna and Belle" -> 0xFF00897B.toInt()
        "Sony Ericsson UIQ" -> 0xFF43A047.toInt()
        else -> 0xFFEF6C00.toInt()
    }

    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** a panel from the bottom edge: a title, then rows or any view; closes on a tap outside */
class Sheet(private val ui: Ui, title: String, sub: String = "") {
    private val c = ui.c
    private val dialog = android.app.Dialog(ui.ctx, android.R.style.Theme_Material_Dialog_NoActionBar)
    val body: LinearLayout = ui.column()
    var onClosed: () -> Unit = {}

    init {
        val col = ui.column(20)
        col.background = GradientDrawable().apply {
            setColor(c.card)
            val r = ui.dp(22).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }
        col.addView(ui.text(title, 20f, bold = true))
        if (sub.isNotEmpty()) col.addView(ui.text(sub, 13f, c.dim))
        col.addView(ui.gap(12))
        col.addView(android.widget.ScrollView(ui.ctx).apply { addView(body); isVerticalFadingEdgeEnabled = true })
        dialog.setContentView(col)
        dialog.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            val m = ui.ctx.resources.displayMetrics
            setLayout(minOf(m.widthPixels, ui.dp(560)), android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dialog.setOnDismissListener { onClosed() }
    }

    fun item(label: String, note: String = "", color: Int = c.text, enabled: Boolean = true, f: () -> Unit): Sheet {
        val r = ui.column()
        r.setPadding(ui.dp(12), ui.dp(11), ui.dp(12), ui.dp(11))
        r.addView(ui.text(label, 16f, if (enabled) color else c.dim))
        if (note.isNotEmpty()) r.addView(ui.text(note, 12.5f, c.dim))
        if (enabled) { r.background = ui.pressable(c.card, 12); r.isClickable = true; r.isFocusable = true; r.setOnClickListener { close(); f() } }
        body.addView(r, LinearLayout.LayoutParams(-1, -2))
        return this
    }

    fun toggle(label: String, note: String, on: Boolean, f: (Boolean) -> Unit): Sheet {
        val r = ui.row()
        r.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
        val t = ui.column()
        t.addView(ui.text(label, 16f))
        if (note.isNotEmpty()) t.addView(ui.text(note, 12.5f, c.dim))
        val s = android.widget.Switch(ui.ctx).apply {
            isChecked = on
            contentDescription = label
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(c.accent, c.dim))
            setOnCheckedChangeListener { _, v -> f(v) }
        }
        r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(s)
        r.setOnClickListener { s.toggle() }
        body.addView(r, LinearLayout.LayoutParams(-1, -2))
        return this
    }

    fun show(): Sheet { dialog.show(); return this }
    fun close() = dialog.dismiss()
}
