// BallView.kt: the Floating Ball: a round button that can be dragged, and its small menu. Inside SymEmu it is a view above each
// screen (no permission needed). Outside it is a window of its own over other apps, only when the user turned that on and Android
// allows it. Only the ball itself takes touches: everything beside it reaches the screen below, also a running phone's.
package com.symemu.android

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings.canDrawOverlays
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.abs

enum class BallItem(val label: Int, val image: Int) {
    HOME(R.string.home, R.drawable.ic_home), START(R.string.start_emulator, R.drawable.ic_play), BUILDER(R.string.builder, R.drawable.ic_build),
    DEVICES(R.string.my_devices, R.drawable.ic_phones), SETTINGS(R.string.settings, R.drawable.ic_settings), CLOSE(R.string.close_menu, R.drawable.ic_close)
}

/** the ways between SymEmu's screens, from any of them and from outside */
object Go {
    fun processes(c: Context): List<ActivityManager.RunningAppProcessInfo> = c.getSystemService(ActivityManager::class.java).runningAppProcesses ?: emptyList()
    /** a QEMU phone's process is there: it runs, or turns off just now */
    fun engineLives(c: Context) = processes(c).any { it.processName == c.packageName + ":qemu" }

    /** the phone that is on, also behind other screens. EmulatorActivity writes its id when it starts and takes it away at its end */
    fun running(c: Context): PhoneModel? =
        if (Phone.state == Phone.State.RUNNING && Phone.mode == Phone.Mode.BOOT) Phones.find(Phones.N808)
        else mark(c).takeIf { it.exists() && engineLives(c) }?.let { f -> try { Phones.find(f.readText()) } catch (e: java.io.IOException) { null } }
    fun mark(c: Context) = java.io.File(c.filesDir, "running")

    /** brings the running phone back to the front */
    fun toPhone(c: Context, m: PhoneModel, off: Boolean = false) = open(c, (if (m.core == Core.HOSTED) Intent(c, MainActivity::class.java)
        else Intent(c, EmulatorActivity::class.java).putExtra(EmulatorActivity.PHONE, m.id).putExtra(EmulatorActivity.OFF, off)).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))

    fun to(c: Context, what: BallItem) {
        val front = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        when (what) {
            // a phone that runs stays below: ending its screen would turn it off
            BallItem.HOME -> home(c, null)
            BallItem.START -> if (c !is EmulatorActivity) running(c).let { if (it != null) toPhone(c, it) else home(c, HomeActivity.START) }
            BallItem.BUILDER -> open(c, Intent(c, BuilderActivity::class.java).addFlags(front))
            BallItem.DEVICES -> open(c, Intent(c, DevicesActivity::class.java).addFlags(front))
            BallItem.SETTINGS -> open(c, Intent(c, SettingsActivity::class.java).addFlags(front))
            BallItem.CLOSE -> Unit
        }
    }

    private fun home(c: Context, extra: String?) {
        val i = Intent(c, HomeActivity::class.java)
        if (extra != null) i.putExtra(extra, true)
        open(c, i.addFlags(if (c is EmulatorActivity || running(c) != null) Intent.FLAG_ACTIVITY_REORDER_TO_FRONT else Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }

    private fun open(c: Context, i: Intent) = try { c.startActivity(if (c is Activity) i else i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { android.util.Log.w(Phone.TAG, "ball", e) }
}

/** where a ball lives: a screen's own views, or windows of its own */
internal interface BallPlace {
    /** where it may be, and whether the screen lies */
    val room: Box
    val wide: Boolean
    fun put(v: View, x: Int, y: Int)
    fun menu(show: Boolean)
}

@SuppressLint("ViewConstructor")
internal class BallButton(private val ui: Ui, private val file: BallFile, private val place: BallPlace) : ImageView(ui.ctx) {
    private var ball = Ball()
    private val slop = ViewConfiguration.get(ui.ctx).scaledTouchSlop
    private var downX = 0f; private var downY = 0f; private var fromX = 0; private var fromY = 0
    private var dragged = false
    private var glide: ValueAnimator? = null
    var atX = 0; private set
    var atY = 0; private set
    val across get() = ui.dp(ball.size)

    init {
        contentDescription = tr(R.string.ball)
        isClickable = true; isFocusable = true
        scaleType = ScaleType.FIT_CENTER
        setOnClickListener { place.menu(true) }
    }

    fun look(b: Ball) {
        ball = b
        setImageResource(b.icon.image)
        imageTintList = android.content.res.ColorStateList.valueOf(0xFF4CC9B0.toInt())
        val p = across / 4
        setPadding(p, p, p, p)
        // the same dark blue and teal on every screen: it has to be seen on a white page and on a black one
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF1F4468.toInt(), 0xFF0B1119.toInt())).apply { shape = GradientDrawable.OVAL; setStroke(ui.dp(2), 0xFF4CC9B0.toInt()) }
        elevation = ui.dp(6).toFloat()
        faint()
    }

    fun faint() { animate().alpha(ball.opacity / 100f).scaleX(1f).scaleY(1f).setDuration(160).start() }
    private fun clear() { animate().alpha(1f).scaleX(1.08f).scaleY(1.08f).setDuration(90).start() }

    /** to its place, at once or gliding there */
    fun settle(slow: Boolean = false) {
        glide?.cancel()
        val s = ball.spot(place.wide, ui.rtl)
        val x = s.left(place.room, across); val y = s.top(place.room, across)
        if (!slow || x == atX && y == atY) return put(x, y)
        val x0 = atX; val y0 = atY
        glide = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 200; interpolator = DecelerateInterpolator()
            addUpdateListener { val f = it.animatedValue as Float; put(x0 + ((x - x0) * f).toInt(), y0 + ((y - y0) * f).toInt()) }
            start()
        }
    }

    private fun put(x: Int, y: Int) { atX = x; atY = y; place.put(this, x, y) }

    override fun onDetachedFromWindow() { glide?.cancel(); super.onDetachedFromWindow() }
    fun tick() { if (ball.vibrate) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }

    @SuppressLint("ClickableViewAccessibility")     // a tap still goes through performClick
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { glide?.cancel(); downX = e.rawX; downY = e.rawY; fromX = atX; fromY = atY; dragged = false; isPressed = true; clear() }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX; val dy = e.rawY - downY
                if (!dragged && (abs(dx) > slop || abs(dy) > slop)) { dragged = true; tick() }
                if (dragged) { val r = place.room; put((fromX + dx.toInt()).coerceIn(r.left, maxOf(r.left, r.right - across)), (fromY + dy.toInt()).coerceIn(r.top, maxOf(r.top, r.bottom - across))) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isPressed = false; faint()
                if (dragged) { val s = Spot.of(atX, atY, place.room, across); ball = file.change { it.moved(place.wide, s) }; settle(slow = true) }
                else if (e.actionMasked == MotionEvent.ACTION_UP) { tick(); performClick() }
            }
        }
        return true
    }
}

/** the menu beside the ball, on a layer that takes every other touch and closes it */
@SuppressLint("ViewConstructor")
internal class BallMenu(ui: Ui, room: Box, ball: Box, close: () -> Unit, pick: (BallItem) -> Unit) : FrameLayout(ui.ctx) {
    private val leave = close
    init {
        layoutDirection = View.LAYOUT_DIRECTION_LTR             // places are counted from the left; the menu itself follows the language
        setBackgroundColor(0x66000000)
        isClickable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setOnClickListener { close() }
        val list = ui.column()
        list.addView(ui.text(tr(R.string.ball), 13f, ui.c.accent, bold = true).apply { setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(4)) })
        for (i in BallItem.entries) list.addView(ui.row().apply {
            setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4))
            minimumHeight = ui.dp(48)
            background = ui.pressable(Color.TRANSPARENT, 12)
            isFocusable = true
            val dim = i == BallItem.CLOSE
            addView(ui.icon(i.image, if (dim) ui.c.dim else ui.c.accent), LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))
            addView(ui.text(tr(i.label), 15.5f, if (dim) ui.c.dim else ui.c.text), LinearLayout.LayoutParams(-1, -2).apply { marginStart = ui.dp(14) })
            setOnClickListener { close(); pick(i) }
        }, LinearLayout.LayoutParams(-1, -2))
        val loc = resources.configuration.layoutDirection
        val panel = ScrollView(ui.ctx).apply {
            layoutDirection = loc
            background = ui.shape(ui.c.card, 18, ui.c.line)
            clipToOutline = true
            elevation = ui.dp(10).toFloat()
            isClickable = true
            addView(list)
        }
        val gap = ui.dp(8)
        val atRight = (ball.left + ball.right) / 2 > (room.left + room.right) / 2
        val w = minOf(ui.dp(250), maxOf(ui.dp(160), (if (atRight) ball.left - room.left else room.right - ball.right) - 2 * gap))
        panel.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(maxOf(0, room.height - 2 * gap), MeasureSpec.AT_MOST))
        val h = panel.measuredHeight
        val x = if (atRight) ball.left - gap - w else ball.right + gap
        val y = (ball.top + ball.bottom) / 2 - h / 2
        addView(panel, LayoutParams(w, h).apply { leftMargin = x.coerceIn(room.left, maxOf(room.left, room.right - w)); topMargin = y.coerceIn(room.top + gap, maxOf(room.top + gap, room.bottom - gap - h)) })
        panel.pivotX = if (atRight) w.toFloat() else 0f; panel.pivotY = h / 2f
        panel.scaleX = 0.85f; panel.scaleY = 0.85f; panel.alpha = 0f
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(150).setInterpolator(DecelerateInterpolator()).start()
    }

    /** the Back key, where the menu is a window of its own */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_UP) leave()
        return true
    }
}

/** the ball above one of SymEmu's screens */
internal class BallInside(private val a: Activity) : BallPlace {
    private val ui = Ui(a)
    private val file = BallFile(a.filesDir)
    private val layer = FrameLayout(a).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; elevation = ui.dp(8).toFloat() }
    private val button = BallButton(ui, file, this)
    private var menu: BallMenu? = null

    init {
        layer.addView(button)
        layer.visibility = View.GONE
        // above the screen's own views and not one of them: a screen may put in others
        (a.window.decorView as ViewGroup).addView(layer, ViewGroup.LayoutParams(-1, -1))
        layer.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob -> if (r - l != or - ol || b - t != ob - ot) layer.post { close(); button.settle() } }
        layer.setOnApplyWindowInsetsListener { _, i -> layer.post { if (menu == null) button.settle() }; i }
    }

    /** after a change of the settings, or of what the screen shows */
    fun refresh(overPhone: Boolean) {
        val b = file.read()
        val gone = !b.on || overPhone && !b.inPhone
        layer.visibility = if (gone) View.GONE else View.VISIBLE
        if (gone) { close(); return }
        button.look(b)
        button.layoutParams = FrameLayout.LayoutParams(button.across, button.across)
        layer.post { button.settle() }
    }

    override val wide get() = layer.width > layer.height
    override val room: Box get() {
        val i = layer.rootWindowInsets ?: return Box(0, 0, layer.width, layer.height)
        if (Build.VERSION.SDK_INT >= 30) return i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { Box(it.left, it.top, layer.width - it.right, layer.height - it.bottom) }
        @Suppress("DEPRECATION")
        return Box(i.systemWindowInsetLeft, i.systemWindowInsetTop, layer.width - i.systemWindowInsetRight, layer.height - i.systemWindowInsetBottom)
    }
    override fun put(v: View, x: Int, y: Int) { v.translationX = x.toFloat(); v.translationY = y.toFloat() }

    override fun menu(show: Boolean) {
        if (!show || menu != null) return
        val m = BallMenu(ui, room, Box(button.atX, button.atY, button.atX + button.across, button.atY + button.across), { close() }) { Go.to(a, it) }
        menu = m
        layer.addView(m, 0, FrameLayout.LayoutParams(-1, -1))
    }

    val open get() = menu != null
    fun close() { menu?.let { menu = null; layer.removeView(it) } }
}

/** the ball over other apps. Each of SymEmu's two processes (the app's and the running phone's) shows it after its own screen was
 *  the last one in front, and takes it away when either has a screen in front again */
internal class BallOutside(private val app: Application) : BallPlace, Application.ActivityLifecycleCallbacks {
    private val main = Handler(Looper.getMainLooper())
    private val file = BallFile(app.filesDir)
    private var screens = 0                     // of this process, that can be seen
    private var ctx: Context = app
    private var wm: WindowManager? = null
    private var button: BallButton? = null
    private var menu: BallMenu? = null
    private val shown get() = button != null
    private val check = Runnable { if (screens == 0 && !otherInFront()) show() }

    fun start() {
        app.registerActivityLifecycleCallbacks(this)
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (i.getIntExtra(FROM, 0) != android.os.Process.myPid()) hide() } }
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, IntentFilter(FRONT), Context.RECEIVER_NOT_EXPORTED) else @Suppress("UnspecifiedRegisterReceiverFlag") app.registerReceiver(r, IntentFilter(FRONT))
    }

    private fun otherInFront() = Go.processes(app).any { it.pid != android.os.Process.myPid() && it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND }

    override fun onActivityStarted(a: Activity) {
        if (screens++ > 0) return
        hide()
        if (file.read().let { it.on && it.outside }) app.sendBroadcast(Intent(FRONT).setPackage(app.packageName).putExtra(FROM, android.os.Process.myPid()))
    }
    override fun onActivityStopped(a: Activity) {
        if (--screens > 0) return
        // a turned screen is made again at once, and another of our screens needs a moment to be in front
        main.removeCallbacks(check); main.postDelayed(check, 700)
    }
    override fun onActivityCreated(a: Activity, s: Bundle?) {}
    override fun onActivityResumed(a: Activity) {}
    override fun onActivityPaused(a: Activity) {}
    override fun onActivitySaveInstanceState(a: Activity, s: Bundle) {}
    override fun onActivityDestroyed(a: Activity) {}

    private fun show() {
        val b = file.read()
        if (shown || !b.on || !b.outside || !canDrawOverlays(app)) return
        try {
            val window = if (Build.VERSION.SDK_INT >= 30) app.createDisplayContext(app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null) else app
            wm = window.getSystemService(WindowManager::class.java)
            ctx = app.createConfigurationContext(Look.chosen(app))      // Android gives the chosen theme and language to screens only
            val v = BallButton(Ui(ctx), file, this)
            v.look(b)
            wm!!.addView(v, params(v.across, v.across, touchOnly = true))
            button = v
            v.settle()
        } catch (e: Exception) { android.util.Log.w(Phone.TAG, "the ball outside: $e"); button = null }        // the permission went away just now
    }

    private fun hide() {
        main.removeCallbacks(check)
        menu(false)
        button?.let { try { wm?.removeViewImmediate(it) } catch (e: IllegalArgumentException) { } }
        button = null
    }

    /** the screen was turned */
    fun turned() { if (shown) main.postDelayed({ menu(false); button?.settle() }, 300) }

    /** without other flags Android keeps such a window between the system bars, and counts its place from there */
    private fun params(w: Int, h: Int, touchOnly: Boolean) = WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        if (touchOnly) WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL else 0, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.LEFT; title = "SymEmu" }

    override val room: Box get() {
        if (Build.VERSION.SDK_INT >= 30) {
            val m = wm!!.maximumWindowMetrics
            val i = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            return Box(0, 0, m.bounds.width() - i.left - i.right, m.bounds.height() - i.top - i.bottom)
        }
        @Suppress("DEPRECATION")
        val p = android.graphics.Point().also { wm!!.defaultDisplay.getSize(it) }       // without the navigation bar, with the status bar
        val bar = app.resources.getIdentifier("status_bar_height", "dimen", "android").let { if (it == 0) 0 else app.resources.getDimensionPixelSize(it) }
        return Box(0, 0, p.x, p.y - bar)
    }
    override val wide get() = room.let { it.width > it.height }

    override fun put(v: View, x: Int, y: Int) {
        val p = v.layoutParams as? WindowManager.LayoutParams ?: return
        p.x = x; p.y = y
        if (v.isAttachedToWindow || v === button) try { wm?.updateViewLayout(v, p) } catch (e: IllegalArgumentException) { }
    }

    override fun menu(show: Boolean) {
        val open = menu
        if (!show) { menu = null; if (open != null) try { wm?.removeViewImmediate(open) } catch (e: IllegalArgumentException) { }; return }
        val b = button ?: return
        if (open != null) return
        val m = BallMenu(Ui(ctx), room, Box(b.atX, b.atY, b.atX + b.across, b.atY + b.across), { menu(false) }) { Go.to(app, it) }
        try { wm!!.addView(m, params(-1, -1, touchOnly = false)); menu = m } catch (e: Exception) { android.util.Log.w(Phone.TAG, "the ball's menu: $e") }
    }

    private companion object { const val FRONT = "com.symemu.android.FRONT"; const val FROM = "pid" }
}
