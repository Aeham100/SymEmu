// Screen.kt: what the app's own screens share: the look, a card that shows long work, and adding a phone package.
package com.symemu.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.system.Os
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** one long piece of work at a time (adding, checking, exporting, building). It belongs to no screen: turning the device or
 *  going back does not stop it, and the next screen shows its end */
object Work {
    class Result(val title: String, val text: String = "")
    @Volatile var running = false; private set
    @Volatile var text = ""; private set
    @Volatile var percent = -1; private set
    /** work that can be stopped looks at this */
    @Volatile var stop = false
    var canStop = false; private set
    var result: Result? = null
    var screen: (() -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())

    fun note(s: String, n: Int = -1) { if (s != text || n != percent) { text = s; percent = n; main.post { screen?.invoke() } } }

    /** f's result is shown when it is done; null: the screen shows it itself. Its errors become `failed` with their reason */
    fun start(first: String, failed: String, canStop: Boolean = false, f: () -> Result?): Boolean {
        if (running) return false
        running = true; stop = false; this.canStop = canStop; text = first; percent = -1
        Thread({
            val r = try { f() } catch (e: Stopped) { null
            } catch (e: Throwable) { if (e !is BadPack) android.util.Log.w(Phone.TAG, "work", e); Result(failed, why(e)) }       // also OutOfMemoryError
            main.post { running = false; result = r; screen?.invoke() }
        }, "work").start()
        screen?.invoke()
        return true
    }
}

/** the 808's pack inside a .symphone file; its files come in the order of the manifest, so one pass is enough */
class ZipSource(private val opener: () -> InputStream) : PackSource {
    override val where = "ZIP"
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
        throw BadPack(tr(R.string.pack_damaged, pack))
    }

    fun close() { z?.close() }
}

abstract class Screen : LookActivity() {
    protected lateinit var ui: Ui
    protected lateinit var settings: Settings
    protected lateinit var store: PhoneStore
    private lateinit var workCard: LinearLayout
    private lateinit var workText: TextView
    private lateinit var workBar: ProgressBar
    private lateinit var workStop: View
    private var working = false

    protected companion object { const val PICK = 1; const val EXPORT = 7 }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        Sparse.stored = { f -> try { Os.stat(f.path).st_blocks * 512 } catch (e: Exception) { f.length() } }
        ui = Ui(this)
        settings = Settings(this)
        store = PhoneStore(filesDir)
    }

    /** the whole screen: its title, the card for long work, then `body` */
    protected fun show(title: String, sub: String = "", back: Boolean = true, end: View? = null, logo: View? = null, body: LinearLayout) {
        workText = ui.text("", 14f)
        workBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progressTintList = android.content.res.ColorStateList.valueOf(ui.c.accent); indeterminateTintList = progressTintList }
        workStop = ui.button(tr(R.string.cancel)) { Work.stop = true }
        workCard = ui.column(14).apply {
            background = ui.shape(ui.c.card, 14, ui.c.line); visibility = View.GONE
            addView(workText); addView(workBar, LinearLayout.LayoutParams(-1, -2)); addView(workStop)
        }
        val all = ui.column()
        all.addView(workCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(12) })
        all.addView(body)
        ui.page(this, title, sub, if (back) ({ finish() }) else null, end, logo, all)
    }

    override fun onResume() { super.onResume(); settings = Settings(this); Work.screen = ::work; refresh(); work() }
    override fun onPause() { super.onPause(); Work.screen = null }

    /** what the screen lists may have changed */
    protected abstract fun refresh()

    private fun work() {
        val on = Work.running
        workCard.visibility = if (on) View.VISIBLE else View.GONE
        if (on) {
            workText.text = Work.text
            workBar.isIndeterminate = Work.percent < 0
            if (Work.percent >= 0) workBar.progress = Work.percent
            workStop.visibility = if (Work.canStop) View.VISIBLE else View.GONE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (working && !on) refresh()
        working = on
        if (!on) Work.result?.let { Work.result = null; if (it.title.isNotEmpty()) Sheet(ui, it.title, it.text).show() }
    }

    protected fun version(): Int = packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()

    // ---- adding and exporting packages

    protected fun pick(code: Int = PICK, many: Boolean = false) {
        if (!Work.running) startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many), code)
    }

    protected fun name(u: Uri): String = try {
        contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: Exception) { null } ?: u.lastPathSegment?.substringAfterLast('/') ?: "?"

    protected fun open(u: Uri): InputStream = try { contentResolver.openInputStream(u) } catch (e: Exception) { null } ?: throw BadPack(tr(R.string.err_read, name(u)))

    protected fun add(opener: () -> InputStream) = Work.start(tr(R.string.reading_package), tr(R.string.not_added)) {
        val zip = ZipSource(opener)
        val model = try {
            if (zip.manifest() != null) {
                val m = Phones.find(Phones.N808)!!
                MainActivity.firmware(this).import(zip) { p -> Work.note(tr(R.string.adding, m.name, p)) }
                m
            } else opener().use { i ->
                var m: PhoneModel? = null
                val on = Go.running(this)?.id
                store.install(i, { id -> m = Phones.find(id); if (id == on) throw BadPack(tr(R.string.already_running)); m != null && m!!.core != Core.HOSTED && id != Phones.OPEN }) { n -> Work.note(tr(R.string.adding, m!!.name, "$n%"), n) }
                m!!
            }
        } finally { zip.close() }
        Work.Result(tr(R.string.is_ready, model.name), tr(R.string.is_ready_note))
    }

    private var toExport: String? = null
    protected fun askWhere(id: String) {
        toExport = id
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, "$id.symphone"), EXPORT)
    }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("export", toExport) }
    override fun onRestoreInstanceState(s: Bundle) { super.onRestoreInstanceState(s); if (toExport == null) toExport = s.getString("export") }

    /** writes the package of the phone (or of the project) that was asked for */
    protected open fun export(id: String, out: java.io.OutputStream) = store.export(id, out) { n -> Work.note(tr(R.string.exporting, "$n%"), n) }

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        val u = data?.data
        if (code == PICK && result == RESULT_OK && u != null) add { open(u) }
        val id = toExport
        if (code == EXPORT && result == RESULT_OK && u != null && id != null) Work.start(tr(R.string.exporting, ""), tr(R.string.not_exported)) {
            try { (contentResolver.openOutputStream(u, "wt") ?: throw BadPack(tr(R.string.err_storage))).use { export(id, it) }
            } catch (e: Exception) { try { android.provider.DocumentsContract.deleteDocument(contentResolver, u) } catch (x: Exception) { }; throw e }
            Work.Result(tr(R.string.exported), name(u))
        }
    }
}
