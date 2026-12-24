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
    // the dark one is the deep blue of Symbian's own dark themes; `pane` is the title pane's upper edge, which fades into it
    val background = if (dark) 0xFF0B1119.toInt() else 0xFFF3F6F8.toInt()
    val pane = if (dark) 0xFF1B3A5C.toInt() else 0xFFCFE3EE.toInt()
    val card = if (dark) 0xFF151F2B.toInt() else 0xFFFFFFFF.toInt()
    val line = if (dark) 0xFF2A3848.toInt() else 0xFFDCE3E8.toInt()
    val text = if (dark) 0xFFE9EFF5.toInt() else 0xFF14202A.toInt()
    val dim = if (dark) 0xFFA3B1BF.toInt() else 0xFF52616B.toInt()
    val accent = if (dark) 0xFF4CC9B0.toInt() else 0xFF00796B.toInt()
    val onAccent = if (dark) 0xFF06231E.toInt() else 0xFFFFFFFF.toInt()
    val good = if (dark) 0xFF6FD08C.toInt() else 0xFF1E7D3C.toInt()
    val warn = if (dark) 0xFFE9B44C.toInt() else 0xFF8A5A00.toInt()
    val bad = if (dark) 0xFFF28B82.toInt() else 0xFFB3261E.toInt()

    fun proof(p: Proof) = when (p) { Proof.INCLUDED, Proof.ANDROID -> good; Proof.DESKTOP -> dim; Proof.DRAFT -> warn }
}

class Ui(val ctx: Context) {
    val rtl get() = ctx.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    val c = Palette((ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    private val d = ctx.resources.displayMetrics.density
    fun dp(v: Int) = (v * d + 0.5f).toInt()

    fun column(pad: Int = 0) = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; dp(pad).let { setPadding(it, it, it, it) } }
    fun row() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun text(s: CharSequence, size: Float = 14f, color: Int = c.text, bold: Boolean = false) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color)
        // from right to left when any of it is Arabic or Persian; a Latin name keeps its own direction, on the reading side
        textDirection = View.TEXT_DIRECTION_ANY_RTL; textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun shape(fill: Int, radius: Int = 14, stroke: Int = 0) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }

    fun pressable(fill: Int, radius: Int = 14, stroke: Int = 0): Drawable =
        RippleDrawable(ColorStateList.valueOf(if (c.dark) 0x33FFFFFF else 0x22000000), shape(fill, radius, stroke), shape(Color.WHITE, radius))

    fun button(label: String, primary: Boolean = false, color: Int? = null, f: () -> Unit) = text(label, 15f,
        if (primary) c.onAccent else (color ?: c.accent), bold = true).centred().apply {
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

    /** a line with a note below, a value or arrow at its end */
    fun item(label: String, note: String = "", color: Int = c.text, enabled: Boolean = true, end: String = "", f: () -> Unit): View {
        val t = column()
        t.addView(text(label, 16f, if (enabled) color else c.dim))
        if (note.isNotEmpty()) t.addView(text(note, 12.5f, c.dim))
        val r = row()
        r.setPadding(dp(14), dp(11), dp(14), dp(11))
        r.minimumHeight = dp(52)
        r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        if (end.isNotEmpty()) r.addView(text(end, 14f, c.accent).apply { setPaddingRelative(dp(12), 0, 0, 0); maxWidth = dp(170) })
        if (enabled) { r.background = pressable(Color.TRANSPARENT, 12); r.isClickable = true; r.isFocusable = true; r.setOnClickListener { f() } }
        return r
    }

    fun toggle(label: String, note: String, on: Boolean, f: (Boolean) -> Unit): View {
        val r = row()
        r.setPadding(dp(14), dp(8), dp(14), dp(8))
        r.minimumHeight = dp(52)
        val t = column()
        t.addView(text(label, 16f))
        if (note.isNotEmpty()) t.addView(text(note, 12.5f, c.dim))
        val s = android.widget.Switch(ctx).apply {
            isChecked = on
            contentDescription = label
            val on_ = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(on_, intArrayOf(c.accent, c.dim))
            trackTintList = ColorStateList(on_, intArrayOf(c.accent and 0x00FFFFFF or 0x66000000, c.dim and 0x00FFFFFF or 0x55000000))
            setOnCheckedChangeListener { _, v -> f(v) }
        }
        r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(s, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(12) })
        r.background = pressable(Color.TRANSPARENT, 12)
        r.setOnClickListener { s.toggle() }
        return r
    }

    /** one of several values: a round mark says which */
    fun choice(label: String, note: String, on: Boolean, f: () -> Unit): View = (item(label, note, f = f) as LinearLayout).apply {
        addView(text(if (on) "●" else "○", 18f, if (on) c.accent else c.dim).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, 0,
            LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(12) })
        isSelected = on
        contentDescription = if (on) "$label, " + tr(R.string.chosen) else label
    }

    fun head(s: String) = text(s, 15f, c.accent, bold = true).apply {
        setPaddingRelative(dp(6), dp(20), dp(6), dp(8))
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }

    /** a check's result: its mark says in form and colour how it went */
    fun finding(l: Level, title: String, detail: String, fix: String = ""): View {
        val (mark, col) = when (l) { Level.OK -> "✓" to c.good; Level.INFO -> "i" to c.dim; Level.WARN -> "!" to c.warn; Level.ERROR -> "✕" to c.bad }
        val r = row()
        r.gravity = Gravity.TOP
        r.setPadding(dp(14), dp(10), dp(14), dp(10))
        r.addView(text(mark, 15f, col, bold = true).centred(Gravity.CENTER_HORIZONTAL), LinearLayout.LayoutParams(dp(18), -2).apply { marginEnd = dp(10) })
        val t = column()
        t.addView(text(title, 14.5f, bold = true))
        t.addView(text(detail, 13f, if (l == Level.WARN || l == Level.ERROR) col else c.dim))
        if (fix.isNotEmpty()) t.addView(text(fix, 13f, c.text))
        r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        return r
    }

    /** lines in one card */
    fun card(vararg v: View) = column().apply {
        background = shape(c.card, 14, c.line)
        clipToOutline = true
        v.forEachIndexed { i, x ->
            if (i > 0) addView(View(ctx).apply { setBackgroundColor(c.line) }, LinearLayout.LayoutParams(-1, maxOf(1, dp(1) / 2)).apply { marginStart = dp(14); marginEnd = dp(14) })
            addView(x, LinearLayout.LayoutParams(-1, -2))
        }
    }

    /** a whole screen: the title pane (with a way back, and one button at its end), then `body`, scrolling */
    fun page(a: android.app.Activity, title: String, sub: String = "", back: (() -> Unit)? = null, end: View? = null, logo: View? = null, body: LinearLayout) {
        a.setContentView(pageView(title, sub, back, end, body, logo))
        bars(a.window)
    }

    fun pageView(title: String, sub: String = "", back: (() -> Unit)? = null, end: View? = null, body: LinearLayout, logo: View? = null): View {
        val h = row()
        if (logo != null) h.addView(logo, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) })
        if (back != null) h.addView(text("‹", 32f, c.accent).centred().apply {
            if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) scaleX = -1f
            background = pressable(Color.TRANSPARENT, 24)
            contentDescription = tr(R.string.back)
            isFocusable = true
            setOnClickListener { back() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = -dp(10) })
        val t = column()
        val width = minOf(ctx.resources.displayMetrics.widthPixels - dp(32), dp(640))
        t.addView(text(title, if (back == null) 27f else 23f, bold = true).apply {
            id = android.R.id.title
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            // a long word that would break in two is a little smaller
            val room = width - dp((if (back != null) 38 else 0) + if (end != null) 48 else 0)
            var size = 23f
            while (back != null && size > 18f && paint.measureText(title) > room) { size -= 0.5f; textSize = size }
        })
        if (sub.isNotEmpty()) t.addView(text(sub, 13.5f, c.dim))
        h.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        if (end != null) h.addView(end, LinearLayout.LayoutParams(dp(48), dp(48)))
        val col = column()
        col.addView(h)
        col.addView(gap(12))
        col.addView(body)
        val inner = android.widget.FrameLayout(ctx)
        inner.addView(col, android.widget.FrameLayout.LayoutParams(width, -2, Gravity.CENTER_HORIZONTAL))
        val scroll = android.widget.ScrollView(ctx).apply {
            id = android.R.id.list              // keeps its place when the screen is made again
            addView(inner); clipToPadding = false; isFillViewport = true
        }
        return android.widget.FrameLayout(ctx).apply {
            background = android.graphics.drawable.LayerDrawable(arrayOf(android.graphics.drawable.ColorDrawable(c.background),
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(c.pane, c.background)))).apply { setLayerHeight(1, dp(150)); setLayerGravity(1, Gravity.TOP) }
            addView(scroll)
            insets(scroll, 16, above = this)
        }
    }

    /** a text field in the app's colours */
    fun field(value: String, hint: String) = android.widget.EditText(ctx).apply {
        setText(value); setSelection(value.length)
        this.hint = hint
        setTextColor(c.text); setHintTextColor(c.dim); textSize = 16f
        isSingleLine = true
        background = shape(c.background, 12, c.line)
        setPadding(dp(14), dp(12), dp(14), dp(12))
    }

    /** one of the app's line drawings in a colour */
    fun icon(id: Int, color: Int = c.accent) = android.widget.ImageView(ctx).apply { setImageResource(id); imageTintList = ColorStateList.valueOf(color); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** a drawing on a round, tinted ground */
    fun badge(id: Int, color: Int = c.accent) = icon(id, color).apply { background = shape(color and 0x00FFFFFF or 0x26000000, 40); dp(9).let { setPadding(it, it, it, it) } }

    /** a word on a small coloured ground: a state */
    fun chip(s: String, color: Int) = text(s, 11.5f, color, bold = true).apply { background = shape(color and 0x00FFFFFF or 0x22000000, 8); setPadding(dp(8), dp(3), dp(8), dp(3)) }

    /** a little smaller while a finger is on it */
    fun press(v: View) = v.apply {
        fun to(s: Float) = android.animation.ObjectAnimator.ofPropertyValuesHolder(this, android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, s), android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, s)).setDuration(110)
        stateListAnimator = android.animation.StateListAnimator().apply { addState(intArrayOf(android.R.attr.state_pressed), to(0.96f)); addState(intArrayOf(), to(1f)) }
    }

    /** the parts of a screen come in one after the other, once */
    fun enter(l: LinearLayout) { for (i in 0 until l.childCount) l.getChildAt(i).apply { alpha = 0f; translationY = dp(14).toFloat()
        animate().alpha(1f).translationY(0f).setStartDelay(minOf(i, 8) * 35L).setDuration(240).setInterpolator(android.view.animation.DecelerateInterpolator()).start() } }

    fun gap(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    /** a view's padding follows the system bars and the camera cut-out (edge to edge since targetSdk 35); at the top it is the
     *  padding of `above` around it, so that nothing scrolls through the clock */
    fun insets(v: View, extra: Int = 0, above: View? = null) = v.setOnApplyWindowInsetsListener { w, ins ->
        val e = dp(extra)
        if (Build.VERSION.SDK_INT >= 30) {
            val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            w.setPadding(b.left + e, b.top + e, b.right + e, b.bottom + e)
        } else {
            @Suppress("DEPRECATION")
            w.setPadding(ins.systemWindowInsetLeft + e, ins.systemWindowInsetTop + e, ins.systemWindowInsetRight + e, ins.systemWindowInsetBottom + e)
        }
        if (above != null) { above.setPadding(0, w.paddingTop - e, 0, 0); w.setPadding(w.paddingLeft, e, w.paddingRight, w.paddingBottom) }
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

fun TextView.centred(g: Int = Gravity.CENTER) = apply { gravity = g; textAlignment = View.TEXT_ALIGNMENT_GRAVITY }

/** a text that is asked for again and again: only a change is drawn (and told to a screen reader) */
fun TextView.say(s: CharSequence) { if (text.toString() != s.toString()) text = s }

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
        Group.INCLUDED -> 0xFF26A69A.toInt()
        Group.S60_1 -> 0xFF7E57C2.toInt()
        Group.S60_2 -> 0xFF5C6BC0.toInt()
        Group.S60_3 -> 0xFF1E88E5.toInt()
        Group.S60_5 -> 0xFF039BE5.toInt()
        Group.SYMBIAN3 -> 0xFF00897B.toInt()
        Group.UIQ -> 0xFF43A047.toInt()
        Group.COMMUNICATORS -> 0xFFEF6C00.toInt()
    }

    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** the settings sign */
class Gear(color: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    override fun draw(cv: Canvas) {
        val x = bounds.exactCenterX(); val y = bounds.exactCenterY(); val r = minOf(bounds.width(), bounds.height()) / 2f
        p.strokeWidth = r * 0.2f
        cv.drawCircle(x, y, r * 0.58f, p)
        cv.drawCircle(x, y, r * 0.16f, p)
        for (i in 0 until 8) { cv.save(); cv.rotate(i * 45f, x, y); cv.drawLine(x, y - r * 0.68f, x, y - r * 0.88f, p); cv.restore() }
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
        body.addView(ui.item(label, note, color, enabled) { close(); f() }, LinearLayout.LayoutParams(-1, -2))
        return this
    }

    fun toggle(label: String, note: String, on: Boolean, f: (Boolean) -> Unit): Sheet {
        body.addView(ui.toggle(label, note, on, f), LinearLayout.LayoutParams(-1, -2))
        return this
    }

    fun choice(label: String, note: String, on: Boolean, f: () -> Unit): Sheet {
        body.addView(ui.choice(label, note, on) { close(); f() }, LinearLayout.LayoutParams(-1, -2))
        return this
    }

    fun show(): Sheet { dialog.show(); return this }
    fun close() = dialog.dismiss()
}

/** asks before something is lost */
fun ask(ui: Ui, title: String, what: String, yes: String, f: () -> Unit) {
    val s = Sheet(ui, title, what)
    s.body.addView(ui.button(yes, color = ui.c.bad) { s.close(); f() })
    s.body.addView(ui.gap(10))
    s.body.addView(ui.button(tr(R.string.keep_it), primary = true) { s.close() })
    s.show()
}
