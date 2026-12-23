// HomeActivity.kt: the first screen: the phones on this device, the ones that can be added, and the way to add them.
// QEMU phones open in EmulatorActivity (its own process), the 808 in MainActivity.
package com.symemu.android

import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout

class HomeActivity : Screen() {
    private lateinit var list: LinearLayout
    private val main = Handler(Looper.getMainLooper())
    private val open = HashSet<String>()        // the expanded groups

    private companion object { const val RUN = 2 }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        saved?.getStringArrayList("open")?.let { open += it }
        list = ui.column()
        val gear = ImageView(this).apply {
            setImageDrawable(Gear(ui.c.dim)); setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
            background = ui.pressable(0, 24); contentDescription = tr(R.string.settings)
            setOnClickListener { startActivity(Intent(context, SettingsActivity::class.java)) }
        }
        show("SymEmu", tr(R.string.home_sub), back = false, end = gear, body = list)
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putStringArrayList("open", ArrayList(open)) }
    override fun onDestroy() { main.removeCallbacksAndMessages(null); super.onDestroy() }

    // ---- the list

    private fun here(m: PhoneModel) = when {
        m.id == Phones.OPEN -> OpenSymbian.available(this)
        m.core == Core.HOSTED -> MainActivity.firmware(this).facts().state == "installed"
        else -> store.isInstalled(m.id)
    }

    override fun refresh() {
        list.removeAllViews()
        val mine = Phones.all.filter { here(it) }.sortedByDescending { it.id == settings.lastPhone }
        list.addView(ui.head(tr(R.string.on_device)))
        for (m in mine) list.addView(card(m))
        if (mine.none { it.needsFirmware }) list.addView(ui.text(tr(R.string.home_empty), 14f, ui.c.dim).apply { setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(8)) })
        list.addView(ui.button(tr(R.string.add_package), primary = true) { pick() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        list.addView(ui.button(tr(R.string.builder)) { startActivity(Intent(this, BuilderActivity::class.java)) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
        list.addView(ui.head(tr(R.string.can_add)))
        for (g in Phones.groups) {
            val l = Phones.all.filter { it.group == g && it.needsFirmware && it !in mine }
            if (l.isEmpty()) continue
            list.addView(groupRow(g, l))
            if (g.name in open) for (m in l) list.addView(card(m))
        }
    }

    private fun groupRow(g: Group, l: List<PhoneModel>): View = ui.row().apply {
        val on = g.name in open
        val t = ui.column()
        t.addView(ui.text(g.label, 16f, bold = true))
        t.addView(ui.text(l.joinToString { it.name.removePrefix(it.maker + " ") }, 12.5f, ui.c.dim).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        addView(ui.text(if (on) "▴" else "▾", 18f, ui.c.dim), LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(12) })
        setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        background = ui.pressable(ui.c.card, 14, ui.c.line)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }
        contentDescription = "${g.label}, ${l.size}, " + tr(if (on) R.string.expanded else R.string.collapsed)
        setOnClickListener { if (!open.remove(g.name)) open += g.name; refresh() }
    }

    private fun card(m: PhoneModel): View = ui.row().apply {
        setPadding(ui.dp(10), ui.dp(10), ui.dp(14), ui.dp(10))
        background = ui.pressable(ui.c.card, 14, ui.c.line)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }
        addView(ImageView(context).apply { setImageDrawable(PhoneArt(m, ui.c)) }, LinearLayout.LayoutParams(ui.dp(52), ui.dp(64)))
        val t = ui.column()
        t.setPaddingRelative(ui.dp(12), 0, 0, 0)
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
        val silent = m.core == Core.EKA1 || m.id == Phones.OPEN
        val limits = listOfNotNull(if (silent) R.string.lim_sound else R.string.lim_mp3, R.string.lim_states.takeIf { !m.saveStates })
        b.addView(ui.gap(6)); b.addView(ui.text(tr(R.string.not_yet, limits.joinToString(" · ") { tr(it) }), 13f, ui.c.dim))
        b.addView(ui.gap(16))
        val stop = if (m.core == Core.HOSTED) null else Qemu.missing(this)
        if (!installed) {
            val here = m.buildable
            b.addView(ui.text(tr(if (here) R.string.how_build else R.string.how_pc), 14f))
            b.addView(ui.gap(12))
            if (here) {
                b.addView(ui.button(tr(R.string.build_it), primary = true) { s.close(); startActivity(Intent(this, BuilderActivity::class.java).putExtra(BuilderActivity.PHONE, m.id)) })
                b.addView(ui.gap(10))
            }
            b.addView(ui.button(tr(R.string.add_its), primary = !here) { s.close(); pick() })
        } else if (stop != null) b.addView(ui.text(stop, 14f, ui.c.bad))
        else {
            val auto = if (m.saveStates) store.installed(m.id)?.let { p -> SaveStates(store.dataDir(m.id)).let { st -> st.find(SaveStates.AUTO)?.takeIf { x -> st.problem(x, p, version()) == null } } } else null
            if (auto != null) {
                b.addView(ui.button(tr(R.string.continue_from, DateUtils.getRelativeTimeSpanString(auto.savedAt)), primary = true) { s.close(); start(m, SaveStates.AUTO) })
                b.addView(ui.gap(10))
            }
            b.addView(ui.button(tr(if (auto != null) R.string.start_fresh else R.string.start), primary = auto == null) { s.close(); start(m, null) })
            if (m.core != Core.HOSTED) {
                b.addView(ui.gap(10))
                b.addView(ui.text(tr(R.string.uses_space, Formatter.formatShortFileSize(this, store.usedBytes(m.id))), 13f, ui.c.dim))
                s.item(tr(R.string.erase_phone), tr(R.string.erase_note), ui.c.bad) { ask(ui, tr(R.string.erase_ask, m.name), tr(R.string.erase_ask_note), tr(R.string.erase)) { store.erase(m.id); refresh() } }
                if (m.needsFirmware) s.item(tr(R.string.remove_phone), tr(R.string.remove_note), ui.c.bad) { ask(ui, tr(R.string.remove_ask, m.name), tr(R.string.remove_ask_note), tr(R.string.remove)) { store.remove(m.id); refresh() } }
            }
        }
        s.show()
    }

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
        else Sheet(ui, tr(R.string.busy), tr(R.string.busy_note)).show()
    }

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (code == RUN && result == EmulatorActivity.RESULT_RELOAD) Phones.find(data?.getStringExtra(EmulatorActivity.PHONE))?.let { start(it, data?.getStringExtra(EmulatorActivity.SLOT)) }
    }
}
