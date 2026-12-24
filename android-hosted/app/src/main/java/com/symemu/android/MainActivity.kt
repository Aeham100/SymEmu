// MainActivity.kt: the start screen. It checks the device (Checks.kt), imports the firmware, runs the phone program's
// own start check (--preflight: the probe's steps 1-7) and boots the phone headless (M1), showing every result in
// words a person can act on, the probe lines and the serial log's tail.
package com.symemu.android

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class MainActivity : LookActivity() {
    private lateinit var look: Ui
    private lateinit var fw: Firmware
    private lateinit var checksView: LinearLayout
    private lateinit var preflightView: LinearLayout
    private lateinit var status: TextView
    private lateinit var probeText: TextView
    private lateinit var logText: TextView
    private lateinit var importBtn: View
    private lateinit var preflightBtn: View
    private lateinit var bootBtn: View
    private lateinit var stopBtn: View
    private lateinit var screenBtn: View
    private lateinit var details: View
    private lateinit var screen: FrameLayout       // the phone's screen (SurfaceView) and its status line
    private lateinit var screenStatus: TextView
    private lateinit var keyStrip: KeyStrip
    private lateinit var aaNote: View
    private lateinit var engineView: LinearLayout
    private var keys: List<HwKey> = emptyList()    // the phone's hardware keys (keys.json from the import)
    private var showScreen = true                  // while a boot runs: the screen, unless Details was asked for
    private var screenPid = 0                      // the phone process showScreen belongs to
    private val ui = Handler(Looper.getMainLooper())
    private var checks: List<Check> = emptyList()
    private var engineForce: String? = null      // adb: --es engine native32|xlat64 (this session; over the setting)
    private lateinit var translateBox: Switch
    private lateinit var translateNote: TextView
    private val translateListener = android.widget.CompoundButton.OnCheckedChangeListener { _, on ->
        enginePrefs().edit().putBoolean("translate", on).apply()
        engineForce = null
        recheck()
    }
    private var engine = EngineChoice(Engine.XLAT64, "", emptyList(), 0)
    private var importing: String? = null
    private var preflightPassed = false
    private var autoPreflight = true
    private var shownLines = ""                    // what the start check's list was made from

    companion object {
        fun firmware(ctx: Context) = Firmware(ctx.filesDir, ctx.getExternalFilesDir(null),
            bundle = AssetSource(ctx.assets, "nokia-808-rm807"))     // a bundled build's own pack (-PbundleRom)

        /** a probe step's name for people */
        val STEP_NAMES = mapOf(
            "start" to R.string.ps_start, "host" to R.string.ps_host, "maps" to R.string.ps_maps, "reserve" to R.string.ps_reserve,
            "memfd" to R.string.ps_memfd, "thread" to R.string.ps_thread, "affinity" to R.string.ps_affinity, "futex" to R.string.ps_futex,
            "fault-signal" to R.string.ps_fault, "thread-signal" to R.string.ps_signal, "jit-run" to R.string.ps_jit_run,
            "unit-store" to R.string.ps_store, "jit-chain" to R.string.ps_chain, "image" to R.string.ps_image,
            "preflight" to R.string.ps_preflight, "boot" to R.string.ps_boot, "wserv" to R.string.ps_wserv,
            "probe" to R.string.start_check, "view" to R.string.ps_view, "jit-map" to R.string.ps_jit_map, "layout" to R.string.ps_layout,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        look = Ui(this)
        fw = firmware(this)
        keys = fw.keys()
        val col = look.column()
        fun button(label: Int, primary: Boolean = false, f: () -> Unit) = look.button(tr(label), primary, f = f).also { col.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }) }
        fun mono() = look.text("", 10f, look.c.dim).apply { typeface = Typeface.MONOSPACE; textDirection = View.TEXT_DIRECTION_LTR; setTextIsSelectable(true) }
        status = look.text("", 14f).also { col.addView(it); col.addView(look.gap(12)) }
        bootBtn = button(R.string.start, primary = true) { boot() }
        screenBtn = button(R.string.show_screen, primary = true) { showScreen = true; refresh() }
        stopBtn = button(R.string.stop_phone) { Phone.stop() }
        importBtn = button(R.string.import_fw, primary = true) { importFirmware() }
        preflightBtn = button(R.string.start_check) { startPreflight() }
        col.addView(look.head(tr(R.string.this_device)))
        checksView = look.column().also { col.addView(it) }
        // the user's choice where both engines run: native ARM32 by default; translation uses the fastest (64-bit-only)
        // cores but stores translated code and costs more power (android/hacks.md "Engines")
        col.addView(look.head(tr(R.string.chk_engine)))
        engineView = look.column().also { col.addView(it) }
        val box = look.toggle(tr(R.string.translate), tr(R.string.translate_note), enginePrefs().getBoolean("translate", false)) { } as LinearLayout
        translateBox = box.getChildAt(1) as Switch
        translateNote = (box.getChildAt(0) as LinearLayout).getChildAt(1) as TextView
        translateBox.setOnCheckedChangeListener(translateListener)
        // OpenVG anti-aliasing: the GL server reads it when it starts (once per app process)
        val aa = look.item(tr(R.string.aa), end = "›") {
            val s = Sheet(look, tr(R.string.aa))
            for (n in GlArgs.MSAA_CHOICES) s.choice(if (n == 0) tr(R.string.off) else "${n}x", "", GlArgs.msaa(this) == n) { GlArgs.setMsaa(this, n); refresh() }
            s.show()
        }
        engineView.addView(look.card(box, aa))
        aaNote = look.column(14).apply {
            addView(look.text(tr(R.string.aa_pending), 14f, look.c.warn)); addView(look.gap(8))
            addView(look.button(tr(R.string.restart_app)) { restartApp() })
        }.also { col.addView(it) }
        col.addView(look.head(tr(R.string.start_check)))
        preflightView = look.column().also { col.addView(it) }
        col.addView(look.head(tr(R.string.details)))
        col.addView(look.text(DeviceFacts.describe(), 12f, look.c.dim).apply { setTextIsSelectable(true) })
        col.addView(look.head(tr(R.string.probe_lines)))
        probeText = mono().also { col.addView(it) }
        col.addView(look.head(tr(R.string.phone_log)))
        logText = mono().also { col.addView(it) }
        details = look.pageView("Nokia 808 PureView", "Belle FP2", { finish() }, null, col)
        screen = phoneScreen()
        setContentView(FrameLayout(this).apply {
            addView(details)
            addView(screen)
        })
        look.bars(window)
        if (intent?.getStringExtra("action") in setOf("preflight", "boot")) autoPreflight = false   // adb runs it: not twice
        recheck()
        if (fw.bundleNeedsImport()) importFirmware()        // a bundled build's first start (or a new pack in an update)
        if (savedInstanceState == null) handle(intent)      // not again when the screen is made again (theme, language)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** adb automation (tools/hosted/android/m1.sh): --es action import | preflight | boot | stop */
    private fun handle(i: Intent?) {
        i?.getStringExtra("engine")?.let { engineForce = it; recheck() }
        when (i?.getStringExtra("action")) {
            "import" -> importFirmware()
            "preflight" -> { recheck(); startPreflight() }
            "boot" -> {
                // the boot needs a passed start check: run a fresh one and boot when it ends (Phone.afterCheck), from
                // the check's own end, not this screen's refresh (it never fired on the S23, 2026-12-02)
                autoPreflight = false
                recheck()
                if (Phone.state == Phone.State.RUNNING) { android.util.Log.i(Phone.TAG, "boot action: already running"); return }
                val app = applicationContext
                val e = engine
                Phone.afterCheck = { startForegroundServiceFrom(app, e) }
                startPreflight()
            }
            "stop" -> Phone.stop()
        }
    }

    override fun onResume() {
        super.onResume()
        ui.post(tick)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(tick)
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 500)
        }
    }

    private fun recheck() {
        checks = Checks.evaluate(DeviceFacts.gather(this, fw))
        val k = fw.keys()
        if (k != keys) { keys = k; keyStrip.keys = frontKeys(k); keyStrip.invalidate() }
        val ef = DeviceFacts.engineFacts(this)
        val nativeHere = Engines.choose(ef).engine == Engine.NATIVE32
        // always shown; usable only where both engines run (32-bit-only phone: no translator; 64-bit-only CPU: no native)
        translateBox.isEnabled = nativeHere && ef.has64
        translateNote.text = tr(if (!ef.has64) R.string.translate_off else if (!nativeHere) R.string.translate_on else R.string.translate_note)
        val wantXlat = nativeHere && ef.has64 && enginePrefs().getBoolean("translate", false)
        if (translateBox.isChecked != (wantXlat || (!nativeHere && ef.has64))) {
            translateBox.setOnCheckedChangeListener(null)
            translateBox.isChecked = wantXlat || (!nativeHere && ef.has64)
            translateBox.setOnCheckedChangeListener(translateListener)
        }
        engine = Engines.choose(ef, engineForce ?: if (wantXlat) Engine.XLAT64.id else null)
        checksView.removeAllViews()
        checksView.addView(look.card(*(checks.map { look.finding(it.level, it.title, it.detail, it.fix) } +
            look.finding(Level.OK, tr(R.string.chk_engine), "${engine.engine.title}: ${engine.why}")).toTypedArray()))
        if (autoPreflight && Checks.canBoot(checks) && Phone.state != Phone.State.RUNNING) {
            autoPreflight = false
            startPreflight()
        }
        refresh()
    }

    /** the GL server presents into this surface: the phone's screen fitted on the GPU, aspect kept, centred */
    private fun phoneScreen(): FrameLayout {
        val sv = SurfaceView(this)
        // touch: each finger's point in the surface's pixels (the GL server's window) -> the phone's pointer ring, mapped
        // with the same fit as the picture; finger slots 0-7 (the 808 is multitouch). A finger that lands outside the
        // picture (the black bars) is ignored until it lifts.
        val slotOf = HashMap<Int, Int>()             // Android pointer id -> ring slot
        sv.setOnTouchListener { v, e ->
            fun send(i: Int, down: Boolean) =
                Gl.touch(v.width, v.height, e.getX(i).toInt(), e.getY(i).toInt(), down, slotOf[e.getPointerId(i)] ?: 0)
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                    val i = e.actionIndex
                    val free = (0 until 8).firstOrNull { it !in slotOf.values }
                    if (free != null) {
                        slotOf[e.getPointerId(i)] = free
                        if (send(i, true) != 1) {            // outside the picture: not a press
                            send(i, false)
                            slotOf.remove(e.getPointerId(i))
                        }
                    }
                }
                android.view.MotionEvent.ACTION_MOVE ->
                    for (i in 0 until e.pointerCount) if (e.getPointerId(i) in slotOf) send(i, true)
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_POINTER_UP -> {
                    val i = e.actionIndex
                    if (e.getPointerId(i) in slotOf) { send(i, false); slotOf.remove(e.getPointerId(i)) }
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    for (i in 0 until e.pointerCount) if (e.getPointerId(i) in slotOf) send(i, false)
                    slotOf.clear()
                }
            }
            true
        }
        sv.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) { Gl.setWindow(h.surface) }
            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { Gl.setWindow(h.surface) }
            override fun surfaceDestroyed(h: SurfaceHolder) { Gl.setWindow(null) }   // returns once the server let go
        })
        screenStatus = TextView(this).apply {
            textSize = 10f
            setTextColor(Color.rgb(0x90, 0x90, 0x90))
            setPadding(16, 4, 16, 4)
        }
        // the picture's area and the front keys under it (Call, Menu, End: the device's keymap, from the import)
        keyStrip = KeyStrip(this, frontKeys(keys))
        val pictureArea = FrameLayout(this).apply {
            addView(sv, FrameLayout.LayoutParams(-1, -1))
            addView(screenStatus, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(pictureArea, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(keyStrip, LinearLayout.LayoutParams(-1, (resources.displayMetrics.widthPixels * 0.2f).toInt()))
        }
        return FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutDirection = View.LAYOUT_DIRECTION_LTR         // a phone and its keys are not mirrored
            addView(column, FrameLayout.LayoutParams(-1, -1))
            addView(floatingButton(), FrameLayout.LayoutParams(dp(52), dp(52), Gravity.TOP or Gravity.RIGHT).apply {
                topMargin = dp(72); rightMargin = dp(12)
            })
            visibility = View.GONE
        }
    }

    override val phoneShows get() = ::screen.isInitialized && screen.visibility == View.VISIBLE

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** the floating button (as in the QEMU app): semi-transparent, draggable; a tap opens the menu */
    private fun floatingButton(): View {
        val b = TextView(this).apply {
            text = "≡"
            contentDescription = tr(R.string.emu_menu)
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(0xCCFFFFFF.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0x66303030)
            }
            alpha = 0.75f
        }
        var downX = 0f
        var downY = 0f
        var moved = false
        b.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { downX = e.rawX - v.x; downY = e.rawY - v.y; moved = false }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val nx = e.rawX - downX
                    val ny = e.rawY - downY
                    if (Math.abs(nx - v.x) + Math.abs(ny - v.y) > 6) moved = true
                    v.x = nx
                    v.y = ny
                }
                android.view.MotionEvent.ACTION_UP -> if (!moved) showMenu()
            }
            true
        }
        return b
    }

    /** the menu: the side keys (Lock first: it unlocks the 808), a long Power press (switch-off menu), Details,
     *  Restart, Stop */
    private fun showMenu() {
        val s = Sheet(look, "Nokia 808 PureView")
        for (k in sideKeys(keys).sortedBy { if (it.key == "lock") 0 else 1 }) {
            val name = KeypadLayout.name(k.key) ?: k.label
            s.item(if (k.key == "lock") tr(R.string.lock_note, name) else name) { press(k.scan, 150) }
            if (k.key == "power") s.item(tr(R.string.hold_power), tr(R.string.hold_power_note)) { press(k.scan, 1500) }
        }
        if (keys.isEmpty()) s.item(tr(R.string.no_keys), enabled = false) { }
        s.item(tr(R.string.details)) { showScreen = false; refresh() }
        s.item(tr(R.string.restart)) { restart() }
        s.item(tr(R.string.stop_phone), color = look.c.bad) { Phone.stop() }
        s.show()
    }

    private fun press(scan: Int, ms: Long) {
        Gl.key(scan, true)
        ui.postDelayed({ Gl.key(scan, false) }, ms)
    }

    /** stop, then boot again once the old phone has ended */
    private fun restart() {
        Phone.stop()
        val t0 = System.currentTimeMillis()
        ui.post(object : Runnable {
            override fun run() {
                if (Phone.state == Phone.State.RUNNING && System.currentTimeMillis() - t0 < 8000) { ui.postDelayed(this, 200); return }
                if (Phone.state != Phone.State.RUNNING) boot()
            }
        })
    }

    /** Android's keys while the phone's screen shows: volume -> the 808's volume keys; Back is eaten (a stray edge
     *  swipe must not leave the phone; Details is in the floating menu) */
    override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean {
        if (ballTakes(e)) return true
        if (screen.visibility != View.VISIBLE) return super.dispatchKeyEvent(e)
        if (e.keyCode == android.view.KeyEvent.KEYCODE_BACK) return true
        val name = when (e.keyCode) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP -> "volup"
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> "voldown"
            else -> return super.dispatchKeyEvent(e)
        }
        val k = keys.firstOrNull { it.key == name } ?: return super.dispatchKeyEvent(e)
        if (e.repeatCount == 0 && e.action == android.view.KeyEvent.ACTION_DOWN) Gl.key(k.scan, true)
        if (e.action == android.view.KeyEvent.ACTION_UP) Gl.key(k.scan, false)
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (screen.visibility == View.VISIBLE) return
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    /** one line over the screen: the run, the last milestone, why there is no picture */
    private fun screenLine(): String {
        val s = Phone.summary()
        val parts = mutableListOf(Phone.engine.engine.title)
        if (Phone.restarts > 0) parts += tr(R.string.run_restarts, Phone.restarts)
        s.milestones["wserv"]?.let { parts += "WSERV $it ms" }
        Phone.lines.lastOrNull { it.startsWith("PROBE 7 process") }?.let { l ->
            Probe.parse(l)?.kv?.get("name")?.substringBefore('[')?.let { parts += it }
        }
        Phone.glProblem?.let { parts += tr(R.string.no_screen, it) }
        if (Phone.state == Phone.State.ENDED) parts += Phone.endText
        return parts.joinToString(" · ")
    }

    private fun enginePrefs() = getSharedPreferences("engine", Context.MODE_PRIVATE)

    private fun importFirmware() {
        if (importing?.endsWith("%") == true) return
        importing = "0%"
        Thread({
            try {
                fw.import { p -> importing = p }
                importing = null
            } catch (e: Exception) {
                importing = tr(R.string.import_failed, why(e))
            }
            runOnUiThread { recheck() }
        }, "firmware-import").start()
    }

    /** the GL server reads its settings only at start: a new app process (the phone must not be running) */
    private fun restartApp() {
        if (Phone.state == Phone.State.RUNNING) return
        val i = packageManager.getLaunchIntentForPackage(packageName) ?: return
        startActivity(Intent.makeRestartActivityTask(i.component))
        Runtime.getRuntime().exit(0)
    }

    private fun startPreflight() {
        if (!Checks.canBoot(checks)) return
        preflightPassed = false
        Phone.start(this, fw, Phone.Mode.PREFLIGHT)
    }

    private fun boot() {
        if (!Checks.canBoot(checks) || !preflightPassed) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        startForegroundServiceFrom(this, engine)
    }

    private fun startForegroundServiceFrom(c: Context, e: EngineChoice) =
        c.startForegroundService(Intent(c, PhoneService::class.java).setAction(PhoneService.ACTION_BOOT)
            .putExtra(PhoneService.EXTRA_ENGINE, e.engine.id))

    private fun refresh() {
        val running = Phone.state == Phone.State.RUNNING
        val ok = Checks.canBoot(checks)
        val s = Phone.summary()
        if (Phone.mode == Phone.Mode.PREFLIGHT && Phone.state == Phone.State.ENDED)
            preflightPassed = s.failure == null && "preflight" in s.passed && Phone.endKind == "ok"
        fun offer(b: View, on: Boolean) { b.visibility = if (on) View.VISIBLE else View.GONE }
        offer(importBtn, !running && importing?.endsWith("%") != true && fw.facts().state == "importable")
        val aaPending = Gl.startedMsaa >= 0 && Gl.startedMsaa != GlArgs.msaa(this)
        offer(aaNote, aaPending && !running)
        offer(preflightBtn, ok && !running)
        offer(bootBtn, ok && !running && preflightPassed)
        offer(stopBtn, running)
        val booting = running && Phone.mode == Phone.Mode.BOOT
        // every new phone process (Boot, adb, a restart) shows its screen: Details holds for one run only. Bug
        // 2026-12-02: Details stayed set, and a later Boot showed only the checks and logs
        if (booting && Phone.pid != screenPid) { screenPid = Phone.pid; showScreen = true }
        offer(screenBtn, booting)
        val onScreen = booting && showScreen
        if ((screen.visibility == View.VISIBLE) != onScreen) {
            screen.visibility = if (onScreen) View.VISIBLE else View.GONE
            // the phone's screen gets the whole display: system bars hidden (a swipe shows them for a while)
            if (onScreen) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (onScreen) hideBars(window) else { if (android.os.Build.VERSION.SDK_INT >= 30) window.insetsController?.show(android.view.WindowInsets.Type.systemBars()); look.bars(window) }
            showBall()
        }
        if (onScreen) screenStatus.say(screenLine())

        val listed = Phone.lines.size.toString() + Phone.state + Phone.pid
        if (listed != shownLines) { shownLines = listed; steps(s) }

        val st = StringBuilder()
        importing?.let { st.append(tr(R.string.set_firmware)).append(": ").append(it).append('\n') }
        st.append(when (Phone.state) {
            Phone.State.IDLE -> tr(R.string.run_idle)
            Phone.State.RUNNING -> tr(if (Phone.mode == Phone.Mode.BOOT) R.string.run_phone else R.string.run_check)
            Phone.State.ENDED -> tr(R.string.run_ended, Phone.endText)
        })
        if (Phone.restarts > 0) st.append(' ').append(tr(R.string.run_restarts, Phone.restarts)).append('.')
        Phone.glProblem?.let { st.append('\n').append(tr(R.string.no_screen, it)) }
        Phone.reportFile?.let { st.append('\n').append(tr(R.string.run_report, it.path)) }
        status.say(st)
        probeText.say(Phone.lines.filter { !it.contains(" lowmap ") }.takeLast(40).joinToString("\n"))
        logText.say(Phone.logTail())
    }

    /** the start check's steps, and how the phone program ended when that was no step's failure */
    private fun steps(s: ProbeSummary) {
        val l = ArrayList<View>()
        for (p in Phone.lines.mapNotNull { Probe.parse(it) }) {
            if (p.check == "lowmap" || p.check == "process" || p.status == "info") continue
            val name = STEP_NAMES[p.check]?.let { tr(it) } ?: p.check
            l += if (p.status == "fail") NucleusCodes.explain(p.kv["code"] ?: "?").let { (what, fix) -> look.finding(Level.ERROR, name, what, fix) }
                else look.finding(Level.OK, name, p.kv.entries.joinToString(" ") { "${it.key}=${it.value}" })
        }
        if (Phone.state == Phone.State.ENDED && s.failure == null && Phone.endKind != "ok") {
            val last = Phone.lines.lastOrNull { Probe.parse(it)?.status == "ok" }?.let { Probe.parse(it)?.check }
            l += look.finding(Level.ERROR, tr(R.string.chk_program), Phone.endText + if (last != null) " ($last)" else "", if (Phone.endKind == "signal") tr(R.string.nu_fix_report) else "")
        }
        preflightView.removeAllViews()
        if (l.isEmpty()) preflightView.addView(look.text(tr(R.string.run_idle), 14f, look.c.dim)) else preflightView.addView(look.card(*l.toTypedArray()))
    }
}
