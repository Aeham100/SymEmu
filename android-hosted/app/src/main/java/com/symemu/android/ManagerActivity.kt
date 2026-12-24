// ManagerActivity.kt: the Firmware Manager: the packages on this device, where they come from, checking, exporting and removing them.
package com.symemu.android

import android.os.Bundle
import android.text.format.Formatter
import android.widget.LinearLayout

class ManagerActivity : Screen() {
    private lateinit var body: LinearLayout

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        body = ui.column()
        show(tr(R.string.manager), tr(R.string.manager_note), body = body)
    }

    private fun size(n: Long) = Formatter.formatShortFileSize(this, n)

    override fun refresh() {
        body.removeAllViews()
        val packs = Phones.all.filter { it.needsFirmware && it.core != Core.HOSTED }.mapNotNull { m -> store.installed(m.id)?.let { m to it } }
        val fw = MainActivity.firmware(this)
        val hosted = fw.facts().state in setOf("installed", "damaged")
        if (packs.isEmpty() && !hosted) body.addView(ui.text(tr(R.string.mgr_empty), 15f, ui.c.dim).apply { setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(16)) })
        else body.addView(ui.card(*(packs.map { (m, p) -> ui.item(p.title, (if (p.title != m.name) m.name + " · " else "") + size(p.files.sumOf { it.size })) { one(m, p) } } +
            (if (hosted) listOf(ui.item("Nokia 808 PureView", size(bytes(fw))) { the808(fw) }) else emptyList())).toTypedArray()))
        body.addView(ui.gap(16))
        body.addView(ui.button(tr(R.string.import_fw), primary = true) { pick() })
    }

    private fun one(m: PhoneModel, p: PhonePackage) {
        val s = Sheet(ui, p.title, "${m.name} · ${m.os}")
        if (p.romVersion.isNotEmpty()) s.body.addView(ui.text(tr(R.string.mgr_version, "Symbian " + p.romVersion), 14f, ui.c.dim))
        if (p.sources.isNotEmpty()) s.body.addView(ui.text(tr(R.string.mgr_sources, p.sources.joinToString()), 14f, ui.c.dim))
        s.body.addView(ui.text(tr(R.string.uses_space, size(store.usedBytes(m.id))), 14f, ui.c.dim))
        s.body.addView(ui.gap(8))
        s.item(tr(R.string.check_files)) {
            Work.start(tr(R.string.checking, ""), p.title) { store.verify(m.id) { n -> Work.note(tr(R.string.checking, "$n%"), n) }; Work.Result(p.title, tr(R.string.files_ok)) }
        }
        s.item(tr(R.string.export), "${m.id}.symphone") { if (!Work.running) askWhere(m.id) }
        s.item(tr(R.string.remove_phone), tr(R.string.remove_note), ui.c.bad, enabled = Go.running(this)?.id != m.id) { ask(ui, tr(R.string.remove_ask, m.name), tr(R.string.remove_ask_note), tr(R.string.remove)) { store.remove(m.id); refresh() } }
        s.show()
    }

    private fun bytes(fw: Firmware) = fw.dir.walkTopDown().filter { it.isFile }.sumOf { Sparse.stored(it) }

    private fun the808(fw: Firmware) {
        val f = fw.facts()
        val s = Sheet(ui, "Nokia 808 PureView", tr(R.string.uses_space, size(bytes(fw))))
        s.body.addView(ui.text(if (f.state == "installed") tr(R.string.files_ok) else tr(R.string.fw_incomplete, f.detail), 14f, if (f.state == "installed") ui.c.good else ui.c.bad))
        s.body.addView(ui.gap(8))
        s.item(tr(R.string.remove_phone), tr(R.string.remove_note), ui.c.bad, enabled = Phone.state != Phone.State.RUNNING) {
            ask(ui, tr(R.string.remove_ask, "Nokia 808 PureView"), tr(R.string.remove_ask_note), tr(R.string.remove)) { fw.remove(); refresh() }
        }
        s.show()
    }
}
