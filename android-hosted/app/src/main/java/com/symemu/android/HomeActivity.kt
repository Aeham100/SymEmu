// HomeActivity.kt: the first screen: the phones on this device, the ones that can be added, and adding a package.
// QEMU phones open in EmulatorActivity (its own process), the 808 in MainActivity.
package com.symemu.android

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.system.Os
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** the 808's pack inside a .symphone file; its files come in the order of the manifest, so one pass is enough */
class ZipSource(private val opener: () -> InputStream) : PackSource {
    override val where = "a phone package"
    override val removable = false
    private var z: ZipInputStream? = null

    private fun fresh() = ZipInputStream(opener().buffered(1 shl 16)).also { z?.close(); z = it }

    override fun manifest(): String? {
        val s = fresh()
        val e = s.nextEntry ?: return null
        return if (e.name == "manifest.json") String(s.readBytes(), Charsets.UTF_8) else null
    }

    override fun open(pack: String): InputStream {
        for (turn in 0..1) {
            val s = if (turn == 0) z ?: fresh() else fresh()
            while (true) {
                val e = s.nextEntry ?: break
                if (e.name == pack) return object : FilterInputStream(s) { override fun close() {} }
            }
        }
        throw BadPack("$pack is missing from it. Copy the package again")
    }

    fun close() { z?.close() }
}

class HomeActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var settings: Settings
    private lateinit var store: PhoneStore
    private lateinit var list: LinearLayout
    private lateinit var progress: LinearLayout
    private lateinit var progressText: TextView
    private lateinit var progressBar: ProgressBar
    private val main = Handler(Looper.getMainLooper())
    private val open = HashSet<String>()        // the expanded groups
    private var adding = false

    private companion object {
        const val PICK = 1
        const val RUN = 2
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        Sparse.stored = { f -> try { Os.stat(f.path).st_blocks * 512 } catch (e: Exception) { f.length() } }
        ui = Ui(this)
        settings = Settings(this)
        store = PhoneStore(filesDir)
        saved?.getStringArrayList("open")?.let { open += it }
        val c = ui.c
        val col = ui.column()
        val head = ui.row()
        val title = ui.column()
        title.addView(ui.text("SymEmu", 30f, bold = true))
        title.addView(ui.text("Symbian phones, from the Nokia 9210 to the 808 PureView", 13.5f, c.dim))
        head.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(ui.text("⋮", 26f, c.dim).apply {
            gravity = Gravity.CENTER
            background = ui.pressable(c.background, 24)
            contentDescription = "Settings"
            setOnClickListener { settingsSheet() }
        }, LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)))
        col.addView(head)
        col.addView(ui.gap(14))
        progress = ui.column(14).apply { background = ui.shape(c.card, 14, c.line); visibility = View.GONE }
        progressText = ui.text("", 14f)
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        progress.addView(progressText)
        progress.addView(progressBar, LinearLayout.LayoutParams(-1, -2))
        col.addView(progress, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(12) })
        list = ui.column()
        col.addView(list)
        val inner = FrameLayout(this)
        inner.addView(col, FrameLayout.LayoutParams(minOf(resources.displayMetrics.widthPixels - ui.dp(32), ui.dp(640)), -2, Gravity.CENTER_HORIZONTAL))
        setContentView(ScrollView(this).apply { setBackgroundColor(c.background); addView(inner); clipToPadding = false; isFillViewport = true; ui.insets(this, 16) })
        ui.bars(window)
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putStringArrayList("open", ArrayList(open)) }
    override fun onResume() { super.onResume(); refresh() }

    // ---- the list

    private fun here(m: PhoneModel) = when {
        m.id == Phones.OPEN -> OpenSymbian.available(this)
        m.core == Core.HOSTED -> MainActivity.firmware(this).facts().state == "installed"
        else -> store.isInstalled(m.id)
    }

    private fun refresh() {
        list.removeAllViews()
        val c = ui.c
        val mine = Phones.all.filter { here(it) }.sortedByDescending { it.id == settings.lastPhone }
        section("On this device")
        for (m in mine) list.addView(card(m))
        if (mine.none { it.needsFirmware }) list.addView(ui.text(
            "To run a real Symbian phone, add a phone package made from your own firmware.", 14f, c.dim).apply { setPadding(ui.dp(4), ui.dp(4), 0, ui.dp(8)) })
        list.addView(ui.button("Add a phone package", primary = true) { pick() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        section("Phones you can add")
        for (g in Phones.groups) {
            val l = Phones.all.filter { it.group == g && it.needsFirmware && it !in mine }
            if (l.isEmpty()) continue
            list.addView(groupRow(g, l))
            if (g in open) for (m in l) list.addView(card(m))
        }
    }

    private fun section(s: String) = list.addView(ui.text(s, 15f, ui.c.dim, bold = true).apply { setPadding(ui.dp(4), ui.dp(18), 0, ui.dp(8)) })

    private fun groupRow(g: String, l: List<PhoneModel>): View = ui.row().apply {
        val t = ui.column()
        t.addView(ui.text(g, 16f, bold = true))
        t.addView(ui.text(l.joinToString { it.name.removePrefix(it.maker + " ") }, 12.5f, ui.c.dim).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        addView(ui.text(if (g in open) "▴" else "▾", 18f, ui.c.dim))
        setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        background = ui.pressable(ui.c.background, 14, ui.c.line)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }
        contentDescription = "$g, ${l.size} phones, ${if (g in open) "open" else "closed"}"
        setOnClickListener { if (!open.remove(g)) open += g; refresh() }
    }

    private fun card(m: PhoneModel): View = ui.row().apply {
        setPadding(ui.dp(10), ui.dp(10), ui.dp(14), ui.dp(10))
        background = ui.pressable(ui.c.card, 14, ui.c.line)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }
        addView(ImageView(context).apply { setImageDrawable(PhoneArt(m, ui.c)) }, LinearLayout.LayoutParams(ui.dp(52), ui.dp(64)))
        val t = ui.column()
        t.setPadding(ui.dp(12), 0, 0, 0)
        t.addView(ui.text(m.name, 17f, bold = true))
        t.addView(ui.text(m.os, 13f, ui.c.dim))
        t.addView(ui.text(m.proof.short, 12.5f, ui.c.proof(m.proof), bold = true))
        addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        setOnClickListener { details(m) }
    }

    // ---- one phone

    private fun details(m: PhoneModel) {
        val installed = here(m)
        val s = Sheet(ui, m.name, "${m.os} · ${m.width}×${m.height}")
        val b = s.body
        b.addView(ui.text(m.proof.text, 14f, ui.c.proof(m.proof)))
        if (m.note.isNotEmpty()) { b.addView(ui.gap(6)); b.addView(ui.text(m.note, 14f, ui.c.dim)) }
        val limits = listOfNotNull("no sound".takeIf { m.core == Core.EKA1 || m.id == Phones.OPEN }, "no MP3 or AAC sound".takeIf { m.core != Core.EKA1 && m.id != Phones.OPEN },
            "no save states".takeIf { !m.saveStates })
        if (limits.isNotEmpty()) { b.addView(ui.gap(6)); b.addView(ui.text("In SymEmu: ${limits.joinToString()}.", 13f, ui.c.dim)) }
        b.addView(ui.gap(16))
        val stop = if (m.core == Core.HOSTED) null else Qemu.missing(this)
        if (!installed) {
            b.addView(ui.text("Make its package on a PC from your own firmware, then add it here. docs/symemu/FIRMWARE.md in the SymEmu repository has the steps.", 14f))
            b.addView(ui.gap(12))
            b.addView(ui.button("Add its package", primary = true) { s.close(); pick() })
        } else if (stop != null) b.addView(ui.text(stop, 14f, ui.c.bad))
        else {
            val auto = if (m.saveStates) store.installed(m.id)?.let { p -> SaveStates(store.dataDir(m.id)).let { st -> st.find(SaveStates.AUTO)?.takeIf { x -> st.problem(x, p, version()) == null } } } else null
            if (auto != null) {
                b.addView(ui.button("Continue, ${DateUtils.getRelativeTimeSpanString(auto.savedAt)}", primary = true) { s.close(); start(m, SaveStates.AUTO) })
                b.addView(ui.gap(10))
            }
            b.addView(ui.button(if (auto != null) "Start it fresh" else "Start", primary = auto == null) { s.close(); start(m, null) })
            if (m.core != Core.HOSTED) {
                b.addView(ui.gap(10))
                b.addView(ui.text("Uses ${Formatter.formatShortFileSize(this, store.usedBytes(m.id))}", 13f, ui.c.dim))
                s.item("Erase the phone", "Its settings, messages, installed apps and save states. The package stays", ui.c.bad) { confirm("Erase the ${m.name}?", "Everything saved in it will be gone.", "Erase") { store.erase(m.id); refresh() } }
                if (m.needsFirmware) s.item("Remove from this device", "The package and everything saved in it", ui.c.bad) { confirm("Remove the ${m.name}?", "To use it again you need its package.", "Remove") { store.remove(m.id); refresh() } }
            }
        }
        s.show()
    }

    private fun confirm(title: String, what: String, yes: String, f: () -> Unit) {
        val s = Sheet(ui, title, what)
        s.body.addView(ui.button(yes, color = ui.c.bad) { s.close(); f() })
        s.body.addView(ui.gap(10))
        s.body.addView(ui.button("Keep it", primary = true) { s.close() })
        s.show()
    }

    private fun version(): Int = packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()

    private fun start(m: PhoneModel, slot: String?) {
        settings.lastPhone = m.id
        if (m.core == Core.HOSTED) { startActivity(Intent(this, MainActivity::class.java)); return }
        whenEngineFree { startActivityForResult(Intent(this, EmulatorActivity::class.java).putExtra(EmulatorActivity.PHONE, m.id).putExtra(EmulatorActivity.SLOT, slot), RUN) }
    }

    /** the last phone's process ends a moment after its screen; a new phone needs a new one */
    private fun whenEngineFree(tries: Int = 50, f: () -> Unit) {
        val busy = getSystemService(ActivityManager::class.java).runningAppProcesses?.any { it.processName == "$packageName:qemu" } == true
        if (!busy) f()
        else if (tries > 0) main.postDelayed({ whenEngineFree(tries - 1, f) }, 100)
        else { val s = Sheet(ui, "Another phone is still turning off", "Try again in a moment."); s.show() }
    }

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (code == PICK && result == RESULT_OK) data?.data?.let { add(it) }
        if (code == RUN && result == EmulatorActivity.RESULT_RELOAD) Phones.find(data?.getStringExtra(EmulatorActivity.PHONE))?.let { start(it, data?.getStringExtra(EmulatorActivity.SLOT)) }
    }

    // ---- adding a package

    private fun pick() {
        if (adding) return
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK)
    }

    private fun add(uri: Uri) {
        adding = true
        progress.visibility = View.VISIBLE
        note("Reading the package…", 0)
        Thread({
            val r = try {
                val opener = { contentResolver.openInputStream(uri) ?: throw BadPack("it cannot be opened") }
                val zip = ZipSource(opener)
                val hosted = zip.manifest() != null
                val name = if (hosted) {
                    MainActivity.firmware(this).import(zip) { p -> note("Adding the Nokia 808: $p", -1) }
                    Phones.find(Phones.N808)!!.name
                } else opener().use { i ->
                    var last = -1
                    val p = store.install(i, { id -> Phones.find(id)?.core.let { it == Core.SYBORG || it == Core.EKA1 } && id != Phones.OPEN }) { n -> if (n != last) { last = n; note("Adding the phone: $n%", n) } }
                    Phones.find(p.id)!!.name
                }
                zip.close()
                null to name
            } catch (e: BadPack) { "This package was not added: ${e.message}." to ""
            } catch (e: Exception) { "This package was not added. ${e.message ?: e}" to "" }
            main.post {
                adding = false
                progress.visibility = View.GONE
                if (isDestroyed) return@post
                refresh()
                Sheet(ui, if (r.first == null) "${r.second} is ready" else "Not added", r.first ?: "You find it under \"On this device\".").show()
            }
        }, "add-package").start()
    }

    private fun note(s: String, n: Int) = main.post { progressText.text = s; progressBar.isIndeterminate = n < 0; if (n >= 0) progressBar.progress = n }

    // ---- settings

    private fun settingsSheet() {
        val s = Sheet(ui, "Settings")
        s.toggle("Sound", "Phones from S60 3rd Edition on", settings.sound) { settings.sound = it }
        s.toggle("Pause when you leave", "A phone waits while you use another app", settings.pauseInBackground) { settings.pauseInBackground = it }
        s.toggle("Remember where you left", "Saves the phone's state when you leave, where it can (about 100 MB each)", settings.autoSave) { settings.autoSave = it }
        s.toggle("Sharp pixels", "Off: smoother picture", settings.sharpPixels) { settings.sharpPixels = it }
        s.toggle("Key vibration", "", settings.haptics) { settings.haptics = it }
        s.item("Nokia 808 start check", "Whether this phone can run the 808 without an emulator, and its logs") { startActivity(Intent(this, MainActivity::class.java)) }
        s.item("About SymEmu", "") { about() }
        s.show()
    }

    private fun about() {
        val v = packageManager.getPackageInfo(packageName, 0).versionName
        val s = Sheet(ui, "SymEmu $v")
        s.body.addView(ui.text("SymEmu is based on qembian by emgfc: the open-source EKA2 kernel, the emulated boards and the Nokia 808 without an emulator are its work. " +
            "The other phones run on QEMU. The built-in ROM is made from the Symbian Foundation's sources (Eclipse Public License 1.0).\n\n" +
            "SymEmu contains no phone firmware. Nokia, Sony Ericsson and Symbian are trademarks of their owners, who have nothing to do with this app.\n\n" +
            "Licence: GNU GPL version 2 or later for the emulator, and the licences listed in the source for its parts. Source: github.com/Aeham100/SymEmu", 14f))
        s.show()
    }
}
