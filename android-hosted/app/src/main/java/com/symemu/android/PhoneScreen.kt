// PhoneScreen.kt: what the home screen and My Devices share: which phones are here, one phone's sheet, and starting it.
// QEMU phones open in EmulatorActivity (its own process), the 808 in MainActivity.
package com.symemu.android

import android.content.Intent
import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import android.text.format.Formatter
import java.io.File

abstract class PhoneScreen : Screen() {
    private val main = Handler(Looper.getMainLooper())
    override fun onDestroy() { main.removeCallbacksAndMessages(null); super.onDestroy() }

    protected fun here(m: PhoneModel) = when {
        m.id == Phones.OPEN -> OpenSymbian.available(this)
        m.core == Core.HOSTED -> MainActivity.firmware(this).facts().state == "installed"
        else -> store.isInstalled(m.id)
    }

    /** the phones on this device, the last used one first */
    protected fun mine(): List<PhoneModel> = Phones.all.filter { here(it) }.sortedByDescending { usedAt(it) }

    /** when a phone ran last, 0: never. Its engine's log tells it for the runs before beta 2 */
    protected fun usedAt(m: PhoneModel) = maxOf(settings.usedAt(m.id), File(store.dataDir(m.id), "engine.log").lastModified())

    protected fun ago(at: Long): CharSequence = if (System.currentTimeMillis() - at in 0 until DateUtils.MINUTE_IN_MILLIS) RelativeDateTimeFormatter.getInstance(ULocale.getDefault(), null,
        RelativeDateTimeFormatter.Style.LONG, DisplayContext.CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE).format(RelativeDateTimeFormatter.Direction.PLAIN, RelativeDateTimeFormatter.AbsoluteUnit.NOW)
        else DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)

    /** the state the phone was left in, when it can still be loaded */
    private fun left(m: PhoneModel): SaveState? = if (!m.saveStates) null else store.installed(m.id)?.let { p ->
        SaveStates(store.dataDir(m.id)).let { st -> st.find(SaveStates.AUTO)?.takeIf { x -> st.problem(x, p, version()) == null } } }

    // ---- one phone

    protected fun details(m: PhoneModel) {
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
        else if (Go.running(this)?.id == m.id) onNow(s, m)
        else {
            val auto = left(m)
            if (auto != null) {
                b.addView(ui.button(tr(R.string.continue_from, ago(auto.savedAt)), primary = true) { s.close(); start(m, SaveStates.AUTO) })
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

    /** the phone is on, behind this screen */
    private fun onNow(s: Sheet, m: PhoneModel) {
        s.body.addView(ui.button(tr(R.string.show_screen), primary = true) { s.close(); Go.toPhone(this, m) })
        if (m.core != Core.HOSTED) s.item(tr(R.string.quit), if (m.core == Core.EKA1) tr(R.string.quit_note) else "", ui.c.bad) { Go.toPhone(this, m, off = true) }
    }

    // ---- starting

    /** the last used phone goes on; without one the user chooses */
    protected fun startLast() {
        val on = Go.running(this)
        val l = mine()
        val last = l.firstOrNull()?.takeIf { usedAt(it) > 0 }
        when {
            on != null -> Go.toPhone(this, on)
            last != null -> start(last, left(last)?.slot)
            l.size == 1 -> details(l[0])
            l.isEmpty() -> startActivity(Intent(this, DevicesActivity::class.java))
            else -> choose(R.string.choose_phone, l)
        }
    }

    protected fun choose(title: Int, l: List<PhoneModel>) {
        val s = Sheet(ui, tr(title))
        for (m in l) s.item(m.name, usedAt(m).let { if (it > 0) ago(it).toString() else m.os }) { details(m) }
        s.show()
    }

    protected fun start(m: PhoneModel, slot: String?) {
        if (m.core != Core.HOSTED) Qemu.missing(this)?.let { Sheet(ui, m.name, it).show(); return }
        val on = Go.running(this)
        when {
            on == null || on.core == Core.HOSTED && m.core == Core.HOSTED -> {
                settings.used(m.id)
                if (m.core == Core.HOSTED) startActivity(Intent(this, MainActivity::class.java))
                else whenEngineFree { startActivity(Intent(this, EmulatorActivity::class.java).putExtra(EmulatorActivity.PHONE, m.id).putExtra(EmulatorActivity.SLOT, slot)) }
            }
            on.id == m.id -> Go.toPhone(this, m)
            else -> Sheet(ui, tr(R.string.ntf_running, on.name)).also { onNow(it, on) }.show()           // one phone at a time
        }
    }

    /** the last phone's process ends a moment after its screen; a new phone needs a new one */
    private fun whenEngineFree(tries: Int = 50, f: () -> Unit) {
        if (!Go.engineLives(this)) f()
        else if (tries > 0) main.postDelayed({ whenEngineFree(tries - 1, f) }, 100)
        else Sheet(ui, tr(R.string.busy), tr(R.string.busy_note)).show()
    }
}
