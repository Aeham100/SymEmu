// EmulatorActivity.kt: a QEMU phone's screen, keys and menu. It lives in the ":qemu" process, one process per run: QEMU can
// start only once in a process, so the process ends with the phone, and HomeActivity starts a new one (also to load a state).
package com.symemu.android

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.MediaStore
import android.text.format.DateUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.min

/** the phone this process runs (an activity can come and go while it runs) */
private object Session {
    var phone: String? = null
    var qmp: Qmp? = null
    var quitting = false
    /** the moving parts' positions (Switch.property); all start as "off" */
    val switches = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    /** everything that talks to QEMU's control channel or its files, in order */
    val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "phone-control") }
}

class EmulatorActivity : LookActivity() {
    private lateinit var ui: Ui
    private lateinit var settings: Settings
    private lateinit var store: PhoneStore
    private lateinit var model: PhoneModel
    private var pkg: PhonePackage? = null
    private val main = Handler(Looper.getMainLooper())

    private lateinit var root: FrameLayout
    private lateinit var picture: SurfaceView
    private lateinit var message: TextView
    private lateinit var speed: TextView
    private lateinit var menuButton: TextView
    private var pad: KeypadView? = null
    private var surface: Surface? = null
    private var started = false                 // QEMU has the window from here on
    private var visible = false
    private var sheetOpen = false
    private var ended = false
    private val fingers = HashMap<Int, Int>()   // Android pointer -> phone finger
    private var lastFrames = 0L
    private var lastTime = 0L
    private var shape = 0                       // Qemu.pictureSize() the layout was made for
    private var reload: String? = null          // the save state to start with once this run has ended

    override val phoneShows get() = true

    companion object {
        const val PHONE = "phone"
        const val SLOT = "slot"
        const val OFF = "off"               // turn the phone off (from another screen)
        private val HARDWARE = mapOf(KeyEvent.KEYCODE_DPAD_UP to "up", KeyEvent.KEYCODE_DPAD_DOWN to "down", KeyEvent.KEYCODE_DPAD_LEFT to "left",
            KeyEvent.KEYCODE_DPAD_RIGHT to "right", KeyEvent.KEYCODE_DPAD_CENTER to "ok", KeyEvent.KEYCODE_BUTTON_A to "ok",
            KeyEvent.KEYCODE_BUTTON_L1 to "lsk", KeyEvent.KEYCODE_BUTTON_R1 to "rsk", KeyEvent.KEYCODE_F1 to "lsk", KeyEvent.KEYCODE_F2 to "rsk",
            KeyEvent.KEYCODE_DEL to "clear", KeyEvent.KEYCODE_SPACE to "space", KeyEvent.KEYCODE_COMMA to "comma", KeyEvent.KEYCODE_PERIOD to "dot",
            KeyEvent.KEYCODE_SHIFT_LEFT to "shift", KeyEvent.KEYCODE_CTRL_LEFT to "ctrl", KeyEvent.KEYCODE_ESCAPE to "esc", KeyEvent.KEYCODE_TAB to "tab",
            KeyEvent.KEYCODE_STAR to "star", KeyEvent.KEYCODE_NUMPAD_MULTIPLY to "star", KeyEvent.KEYCODE_POUND to "hash",
            KeyEvent.KEYCODE_VOLUME_UP to "volup", KeyEvent.KEYCODE_VOLUME_DOWN to "voldown", KeyEvent.KEYCODE_CAMERA to "camera",
            KeyEvent.KEYCODE_CALL to "call", KeyEvent.KEYCODE_ENDCALL to "end")
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        ui = Ui(this)
        settings = Settings(this)
        store = PhoneStore(filesDir)
        val id = intent.getStringExtra(PHONE)
        val m = Phones.find(id)
        if (m == null || m.core == Core.HOSTED || (Session.phone != null && Session.phone != id)) { finish(); return }
        model = m
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        build()
        if (Session.phone == null) { Session.phone = m.id; try { Go.mark(this).writeText(m.id) } catch (e: java.io.IOException) { }; boot(intent.getStringExtra(SLOT)) }
        else Session.worker.execute { pkg = load(); main.post { if (pkg != null) { started = true; attach(); arrange() } } }
        main.post(tick)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (i.getBooleanExtra(OFF, false) && ::model.isInitialized) quit() }

    /** the phone is off: a new run (to load a state) begins at the home screen, which waits for this process to end. Other screens
     *  may lie below this one, or none */
    override fun finish() {
        if (::model.isInitialized && Session.phone == model.id) {
            Go.mark(this).delete()
            val slot = reload
            if (slot != null || isTaskRoot) startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).apply { if (slot != null) putExtra(PHONE, model.id).putExtra(SLOT, slot) })
            reload = null
        }
        super.finish()
    }

    private fun load(): PhonePackage? = if (model.id == Phones.OPEN) OpenSymbian.ensure(this, store) else store.installed(model.id)

    // ---- start and end

    private fun boot(slot: String?) {
        say(tr(R.string.emu_starting, model.name))
        startForegroundService(Intent(this, QemuService::class.java).putExtra(PHONE, model.id))
        Session.worker.execute {
            try {
                val p = load() ?: throw BadPack(tr(R.string.emu_no_pack))
                pkg = p
                val firstStart = !store.dataDir(p.id).exists()
                val data = store.prepareDrives(p)
                val states = SaveStates(data)
                val restore = slot?.let { s ->
                    val st = states.find(s) ?: throw BadPack(tr(R.string.emu_state_gone))
                    states.problem(st, p, engineVersion())?.let { throw BadPack(it) }
                    states.restore(st, p).path
                }
                val sock = File(filesDir, "qmp.sock")
                sock.delete()
                Qemu.load()
                val host = QemuArgs.Host(store.bundleDir(p.id).path, data.path, sock.path, settings.sound, settings.codeCache, restore)
                if (!Qemu.start(QemuArgs.build(p, model, host).toTypedArray(), File(data, "engine.log").path)) throw BadPack(tr(R.string.emu_engine_failed))
                main.post {
                    started = true
                    model.switches.firstOrNull { it.outerAt == false }?.let { Qemu.outerScreen(true) }     // off at power-on
                    attach()
                    arrange()
                    if (firstStart && model.core == Core.EKA1)
                        say(tr(R.string.emu_first), 20_000)
                    else say(null)
                }
                Session.qmp = Qmp.connect(sock.path, 15_000)
                if (!visible && settings.pauseInBackground) Session.qmp?.run("stop")
            } catch (e: Throwable) {        // also UnsatisfiedLinkError
                if (Qemu.runCatching { state() }.getOrDefault(0) == Qemu.ENDED) return@execute     // the tick tells it, with the log
                main.post { if (started) say(tr(R.string.emu_no_control, why(e)), 6000) else fail(why(e)) }
            }
        }
    }

    private fun engineVersion(): Int = packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()

    private val tick = object : Runnable {
        override fun run() {
            if (started && !ended && Qemu.state() == Qemu.ENDED) onEnded()
            if (started && !model.gl && model.switches.any { it.outerAt != null }) {
                val s = Qemu.pictureSize()
                if (s != 0 && s != shape) { shape = s; arrange() }
            }
            if (started && settings.showSpeed && !model.gl) {
                val now = System.nanoTime()
                val f = Qemu.frames()
                if (now - lastTime > 1_000_000_000L) {
                    if (lastTime != 0L) speed.text = tr(R.string.emu_fps, Math.round((f - lastFrames) * 1e9 / (now - lastTime)))
                    lastTime = now; lastFrames = f
                }
            }
            main.postDelayed(this, 200)
        }
    }

    private fun onEnded() {
        ended = true
        if (Session.quitting || Qemu.status() == 0) { finish(); return }
        val log = try { File(store.dataDir(model.id), "engine.log").readLines().filter { it.isNotBlank() }.takeLast(4).joinToString("\n") } catch (e: Exception) { "" }
        fail(tr(R.string.emu_ended) + "\n\n$log")
    }

    private fun fail(why: String) {
        ended = true
        val s = Sheet(ui, tr(R.string.emu_failed, model.name))
        s.body.addView(ui.text(why, 14f).apply { setTextIsSelectable(true) })
        s.body.addView(ui.gap(16))
        s.body.addView(ui.button(tr(R.string.close), primary = true) { s.close() })
        s.onClosed = { finish() }
        if (!isFinishing) s.show()
    }

    private fun quit() {
        Session.quitting = true
        say(tr(R.string.emu_quitting))
        if (started) Qemu.quit() else finish()
        main.postDelayed({ if (!ended) finish() }, 15_000)     // an engine that does not answer
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
        if (isFinishing && Session.phone != null && ::model.isInitialized && Session.phone == model.id) {
            stopService(Intent(this, QemuService::class.java))
            Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 300)
        }
    }

    // ---- away and back: the phone waits, so it uses no battery

    override fun onStart() {
        super.onStart()
        visible = true
        if (::ui.isInitialized) settings = Settings(this)           // changed on another screen meanwhile
        Session.worker.execute { try { Session.qmp?.run("cont") } catch (e: Exception) { } }
        hideBars(window)
    }

    override fun onStop() {
        super.onStop()
        visible = false
        pad?.releaseAll()
        if (isFinishing || ended || !settings.pauseInBackground) return
        Session.worker.execute {
            val q = Session.qmp ?: return@execute
            try {
                q.run("stop")
                val p = pkg
                if (model.saveStates && settings.autoSave && p != null) SaveStates(store.dataDir(p.id)).save(q, p, SaveStates.AUTO, engineVersion(), System.currentTimeMillis(), ::writePicture)
            } catch (e: Exception) { android.util.Log.w(Phone.TAG, "leaving: $e") }
            // back before the state was written: onStart's "cont" is queued behind this
        }
    }

    // ---- the screen

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    private fun build() {
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); layoutDirection = View.LAYOUT_DIRECTION_LTR }    // a phone and its keys are not mirrored
        picture = SurfaceView(this).apply {
            contentDescription = tr(R.string.emu_screen, model.name)
            holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(h: SurfaceHolder) { surface = h.surface; attach() }
                override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { surface = h.surface; attach() }
                override fun surfaceDestroyed(h: SurfaceHolder) { surface = null; if (started) Qemu.setWindow(null, 1) }
            })
            setOnTouchListener { v, e -> touch(v, e) }
        }
        message = ui.text("", 14f, Color.WHITE).centred().apply {
            background = ui.shape(0xE0202A30.toInt(), 12)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10))
            visibility = View.GONE
        }
        speed = ui.text("", 11f, 0xFFB0FFE8.toInt()).apply { setShadowLayer(3f, 0f, 0f, Color.BLACK) }
        menuButton = ui.text("≡", 22f, 0xE6FFFFFF.toInt()).centred().apply {
            background = ui.pressable(0x99303A40.toInt(), 24)
            contentDescription = tr(R.string.emu_menu)
            setOnClickListener { menu() }
        }
        root.addView(picture)
        root.addView(speed, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(ui.dp(6), ui.dp(4), 0, 0) })
        root.addView(message, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { setMargins(ui.dp(24), ui.dp(48), ui.dp(24), 0) })
        root.addView(menuButton, FrameLayout.LayoutParams(ui.dp(48), ui.dp(48), Gravity.TOP or Gravity.END).apply { setMargins(0, ui.dp(8), ui.dp(8), 0) })
        root.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob -> if (r - l != or - ol || b - t != ob - ot) root.post { arrange() } }
        setContentView(root)
        ui.insets(root)
        hideBars(window)
    }

    private fun size(): Pair<Int, Int> = if (shape != 0) (shape shr 16) to (shape and 0xffff) else pkg?.let { it.width to it.height } ?: (model.width to model.height)

    /** the picture as large as it fits with its proportions, the keys below it, or beside it in landscape */
    private fun arrange() {
        val w = root.width - root.paddingLeft - root.paddingRight
        val h = root.height - root.paddingTop - root.paddingBottom
        if (w <= 0 || h <= 0) return
        val (pw, ph) = size()
        val wide = w > h
        pad?.let { root.removeView(it) }
        pad = null
        val has = pkg?.keys?.keys ?: emptySet()
        var rows = if (settings.showKeys) KeypadLayout.rows(model.pad, has) else emptyList()
        val front = model.pad == Pad.FRONT
        if (wide && front) rows = rows.flatten().map { listOf(it) }
        val fitW = min(w.toFloat(), h * pw.toFloat() / ph)
        val keysW = if (rows.isEmpty() || !wide) 0 else if (front) ui.dp(84) else maxOf(w - fitW.toInt(), (w * 0.34f).toInt()).coerceAtMost((w * 0.55f).toInt())
        val keysH = if (rows.isEmpty() || wide) 0 else if (front) ui.dp(72) else (h * settings.keypadSize / 100f).toInt()
        val aw = w - keysW
        val ah = h - keysH
        val k = min(aw.toFloat() / pw, ah.toFloat() / ph)
        val sw = (pw * k).toInt()
        val sh = (ph * k).toInt()
        picture.layoutParams = FrameLayout.LayoutParams(sw, sh, Gravity.TOP or Gravity.START).apply { leftMargin = (aw - sw) / 2; topMargin = (ah - sh) / 2 }
        if (rows.isNotEmpty()) pad = KeypadView(this, rows, settings.haptics, ::key).also {
            root.addView(it, 1, FrameLayout.LayoutParams(if (wide) keysW else w, if (wide) h else keysH, Gravity.BOTTOM or Gravity.END))
        }
        attach()
        speed.visibility = if (settings.showSpeed && !model.gl) View.VISIBLE else View.GONE
    }

    /** whole-number enlargement in the engine keeps the edges of old, small screens sharp */
    private fun attach() {
        val s = surface ?: return
        if (!started || !s.isValid) return
        val f = picture.width.toFloat() / size().first
        Qemu.setWindow(s, if (settings.sharpPixels && f > 1f) ceil(f).toInt().coerceAtMost(8) else 1)
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); hideBars(window) }
    override fun onWindowFocusChanged(f: Boolean) { super.onWindowFocusChanged(f); if (f) hideBars(window) }

    private fun say(s: String?, ms: Long = 0) {
        message.text = s ?: ""
        message.visibility = if (s == null) View.GONE else View.VISIBLE
        if (s != null && ms > 0) main.postDelayed({ if (message.text == s) message.visibility = View.GONE }, ms)
    }

    // ---- input

    private fun key(name: String, down: Boolean) {
        val q = pkg?.keys?.get(name) ?: return
        if (started && !ended) Qemu.key(q, down)
    }

    private fun touch(v: View, e: MotionEvent): Boolean {
        if (model.touch == Touch.NONE || !started || ended) return true
        val multi = model.core == Core.SYBORG
        fun send(i: Int, state: Int) {
            val f = fingers[e.getPointerId(i)] ?: return
            val x = (e.getX(i) * 0x7fff / v.width).toInt().coerceIn(0, 0x7fff)
            val y = (e.getY(i) * 0x7fff / v.height).toInt().coerceIn(0, 0x7fff)
            Qemu.touch(f, x, y, state, multi)
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val most = if (model.touch == Touch.FINGERS) 8 else 1
                (0 until most).firstOrNull { it !in fingers.values }?.let { fingers[e.getPointerId(e.actionIndex)] = it; send(e.actionIndex, 1) }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) send(i, 1)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { send(e.actionIndex, 0); fingers.remove(e.getPointerId(e.actionIndex)) }
            MotionEvent.ACTION_CANCEL -> { for (i in 0 until e.pointerCount) send(i, if (multi) 2 else 0); fingers.clear() }
        }
        return true
    }

    /** a connected keyboard or gamepad, and this phone's volume keys where the Symbian phone has them */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (ballTakes(e)) return true
        if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) menu(); return true }
        val has = pkg?.keys ?: return super.dispatchKeyEvent(e)
        val name = when (e.keyCode) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('a' + (e.keyCode - KeyEvent.KEYCODE_A)).toString()
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> "${e.keyCode - KeyEvent.KEYCODE_0}"
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> "${e.keyCode - KeyEvent.KEYCODE_NUMPAD_0}"
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> if ("enter" in has) "enter" else "ok"
            else -> HARDWARE[e.keyCode]
        }
        if (name == null || name !in has) return super.dispatchKeyEvent(e)
        if (e.repeatCount == 0 && e.action != KeyEvent.ACTION_MULTIPLE) key(name, e.action == KeyEvent.ACTION_DOWN)
        return true
    }

    private fun tap(name: String, ms: Long = 150) { key(name, true); main.postDelayed({ key(name, false) }, ms) }

    // ---- the menu

    private fun menu() {
        if (sheetOpen || ended) return
        sheetOpen = true
        val s = Sheet(ui, model.name, model.os)
        s.onClosed = { sheetOpen = false }
        if (model.saveStates) {
            s.item(tr(R.string.save_state)) { save(null) }
            s.item(tr(R.string.load_state)) { states() }
        }
        val extra = KeypadLayout.extras(pkg?.keys?.keys ?: emptySet())
        if (extra.isNotEmpty()) s.item(tr(R.string.more_keys), extra.take(4).joinToString { it.second }) { moreKeys(extra) }
        for (w in model.switches) {
            val on = Session.switches[w.property] == true
            s.item(if (on) w.turnOff else w.turnOn) { move(w, !on) }
        }
        s.item(tr(R.string.screenshot)) { screenshot() }
        s.item(tr(if (settings.showKeys) R.string.hide_keys else R.string.show_keys)) { settings.showKeys = !settings.showKeys; arrange() }
        s.item(tr(R.string.screen_sound)) { options() }
        s.item(tr(R.string.restart), tr(R.string.restart_note)) { restart() }
        s.item(tr(R.string.quit), if (model.core == Core.EKA1) tr(R.string.quit_note) else "", ui.c.bad) { quit() }
        s.show()
    }

    private fun restart() {
        if (!started) return
        Qemu.reset()
        if (model.switches.isNotEmpty()) Session.worker.execute {       // the 9500's lid shuts, the others stay as they are
            try {
                Thread.sleep(300)
                for (w in model.switches) {
                    val on = Session.qmp?.value("qom-get", org.json.JSONObject().put("path", "/machine").put("property", w.property)) == true
                    Session.switches[w.property] = on
                    if (w.outerAt != null) Qemu.outerScreen(on == w.outerAt)
                }
            } catch (e: Exception) { android.util.Log.w(Phone.TAG, "restart: $e") }
        }
    }

    /** the lid, fold, slide or flip */
    private fun move(w: Switch, on: Boolean) = Session.worker.execute {
        try {
            val q = Session.qmp ?: throw BadPack(tr(R.string.still_starting))
            q.run("qom-set", org.json.JSONObject().put("path", "/machine").put("property", w.property).put("value", on))
            Session.switches[w.property] = on
            if (w.outerAt != null) Qemu.outerScreen(on == w.outerAt)
        } catch (e: Exception) { main.post { say(tr(R.string.did_not_work, why(e)), 3000) } }
    }

    private fun moreKeys(k: List<Pair<String, String>>) {
        val s = Sheet(ui, tr(R.string.more_keys))
        for ((n, label) in k) {
            s.item(label) { tap(n) }
            if (n == "power") s.item(tr(R.string.hold_power), tr(R.string.hold_power_note)) { tap(n, 2500) }
        }
        s.show()
    }

    private fun options() {
        val s = Sheet(ui, tr(R.string.screen_sound))
        s.toggle(tr(R.string.sharp), tr(R.string.sharp_note), settings.sharpPixels) { settings.sharpPixels = it; attach() }
        s.toggle(tr(R.string.haptics), "", settings.haptics) { settings.haptics = it; arrange() }
        if (!model.gl) s.toggle(tr(R.string.show_fps), "", settings.showSpeed) { settings.showSpeed = it; arrange() }
        if (model.sound) s.toggle(tr(R.string.sound), tr(R.string.next_start), settings.sound) { settings.sound = it }
        if (model.pad != Pad.FRONT) for ((v, n) in Settings.KEYPAD_SIZES)
            s.choice(tr(R.string.key_size) + ": " + tr(n), "", settings.keypadSize == v) { settings.keypadSize = v; arrange() }
        s.show()
    }

    // ---- save states

    private fun writePicture(f: File) {
        val wh = IntArray(2)
        val px = Qemu.screenshot(wh) ?: return
        val b = Bitmap.createBitmap(px, wh[0], wh[1], Bitmap.Config.ARGB_8888)
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
    }

    private fun save(slot: String?) {
        say(tr(R.string.saving))
        Session.worker.execute {
            val r = try {
                val p = pkg ?: throw BadPack(tr(R.string.still_starting))
                val q = Session.qmp ?: throw BadPack(tr(R.string.still_starting))
                val st = SaveStates(store.dataDir(p.id))
                val s = st.save(q, p, slot ?: st.nextSlot(), engineVersion(), System.currentTimeMillis(), ::writePicture)
                tr(R.string.saved_as, s.slot)
            } catch (e: Exception) { tr(R.string.not_saved, why(e)) }
            main.post { say(r, 3000) }
        }
    }

    private fun states() {
        val p = pkg ?: return
        val st = SaveStates(store.dataDir(p.id))
        val list = st.list()
        val s = Sheet(ui, tr(R.string.states), tr(if (list.isEmpty()) R.string.states_none else R.string.states_hint))
        for (x in list) s.body.addView(stateRow(x) { s.close(); stateActions(st, x, p) })
        s.show()
    }

    private fun name(x: SaveState) = if (x.slot == SaveStates.AUTO) tr(R.string.state_auto) else tr(R.string.state_n, x.slot)

    private fun stateRow(x: SaveState, f: () -> Unit): View = ui.row().apply {
        setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))
        background = ui.pressable(ui.c.card, 12)
        val iv = ImageView(context).apply { android.graphics.BitmapFactory.decodeFile(x.picture.path)?.let { setImageBitmap(it) }; setBackgroundColor(Color.BLACK) }
        addView(iv, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)))
        val t = ui.column(12)
        t.addView(ui.text(name(x), 16f, bold = true))
        t.addView(ui.text(DateUtils.getRelativeTimeSpanString(x.savedAt), 13f, ui.c.dim))
        addView(t)
        setOnClickListener { f() }
    }

    private fun stateActions(st: SaveStates, x: SaveState, p: PhonePackage) {
        val why = st.problem(x, p, engineVersion())
        val s = Sheet(ui, name(x), why ?: "")
        s.item(tr(R.string.state_load), tr(R.string.state_load_note), enabled = why == null) {
            Session.quitting = true
            reload = x.slot
            say(tr(R.string.loading))
            Qemu.quit()
        }
        if (x.slot != SaveStates.AUTO) s.item(tr(R.string.state_over)) { save(x.slot) }
        s.item(tr(R.string.delete), color = ui.c.bad) { Session.worker.execute { st.delete(x.slot) } }
        s.show()
    }

    // ---- screenshots

    private fun screenshot() {
        val done = { b: Bitmap? -> Session.worker.execute { val ok = b != null && store(b); main.post { say(tr(if (ok) R.string.shot_saved else R.string.shot_none), 2500) } } }
        if (!model.gl) {
            val wh = IntArray(2)
            val px = if (started) Qemu.screenshot(wh) else null
            done(px?.let { Bitmap.createBitmap(it, wh[0], wh[1], Bitmap.Config.ARGB_8888) })
            return
        }
        val b = Bitmap.createBitmap(maxOf(1, picture.width), maxOf(1, picture.height), Bitmap.Config.ARGB_8888)
        try { PixelCopy.request(picture, b, { r -> done(if (r == PixelCopy.SUCCESS) b else null) }, main) } catch (e: IllegalArgumentException) { done(null) }
    }

    private fun store(b: Bitmap): Boolean = try {
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${model.id}-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SymEmu")
        }
        val u = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
        u != null && contentResolver.openOutputStream(u)?.use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
    } catch (e: Exception) { false }
}
