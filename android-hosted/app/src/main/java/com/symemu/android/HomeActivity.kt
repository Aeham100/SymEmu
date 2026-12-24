// HomeActivity.kt: the first screen: what one does most, the phones, and what was done last.
package com.symemu.android

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import java.io.File

class HomeActivity : PhoneScreen() {
    private lateinit var body: LinearLayout
    private var fresh = true                    // the parts come in once
    private var ask: Intent? = null             // what another screen wants to have started here

    companion object {
        const val START = "start"               // the last phone
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        fresh = saved == null
        if (saved == null) ask = intent
        body = ui.column()
        val gear = ImageView(this).apply {
            setImageDrawable(Gear(ui.c.dim)); setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
            background = ui.pressable(0, 24); contentDescription = tr(R.string.settings)
            setOnClickListener { go(SettingsActivity::class.java) }
        }
        val logo = ImageView(this).apply { setImageResource(R.mipmap.ic_app); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        show("SymEmu", tr(R.string.version) + " " + value(packageManager.getPackageInfo(packageName, 0).versionName ?: ""), back = false, end = gear, logo = logo, body = body)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); ask = i }

    override fun onResume() {
        super.onResume()
        val i = ask ?: return
        ask = null
        val m = Phones.find(i.getStringExtra(EmulatorActivity.PHONE))
        if (m != null) { if (here(m)) start(m, i.getStringExtra(EmulatorActivity.SLOT)) } else if (i.getBooleanExtra(START, false)) startLast()
    }

    /** a phone that runs below this screen comes back, and nothing is turned off */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val on = Go.running(this)
        if (on != null && on.core != Core.HOSTED && !isTaskRoot) Go.toPhone(this, on) else @Suppress("DEPRECATION") super.onBackPressed()
    }

    private fun go(c: Class<*>) = startActivity(Intent(this, c))

    override fun refresh() {
        body.removeAllViews()
        val mine = mine()
        val projects = Project.all(File(filesDir, "projects"))
        body.addView(top())
        body.addView(ui.head(tr(R.string.quick)))
        quick(mine, projects)
        body.addView(ui.head(tr(R.string.my_devices)))
        body.addView(phones(mine))
        body.addView(ui.head(tr(R.string.recent)))
        body.addView(recent(mine, projects))
        if (fresh) { fresh = false; ui.enter(body) }
    }

    // ---- the parts

    private fun top(): View {
        val on = Go.running(this)
        return ui.row().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ui.c.pane, ui.c.card)).apply { cornerRadius = ui.dp(20).toFloat(); setStroke(ui.dp(1), if (on == null) ui.c.line else ui.c.accent) }
            setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(16))
            val t = ui.column()
            t.addView(ui.text(if (on == null) tr(R.string.welcome) else tr(R.string.ntf_running, on.name), 19f, bold = true))
            t.addView(ui.text(tr(if (on == null) R.string.home_sub else R.string.ntf_back), 13.5f, ui.c.dim))
            addView(t, LinearLayout.LayoutParams(0, -2, 1f))
            if (on != null) {
                addView(ui.badge(R.drawable.ic_play), LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)).apply { marginStart = ui.dp(12) })
                isClickable = true; isFocusable = true
                ui.press(this)
                setOnClickListener { Go.toPhone(this@HomeActivity, on) }
            }
        }
    }

    private fun quick(mine: List<PhoneModel>, projects: List<Project>) {
        val last = mine.firstOrNull { usedAt(it) > 0 }
        val tiles = listOf(
            tile(R.drawable.ic_play, tr(R.string.start_emulator), last?.name ?: tr(R.string.choose_phone), strong = true) { startLast() },
            tile(R.drawable.ic_build, tr(R.string.builder), if (projects.isEmpty()) tr(R.string.builder_note) else tr(R.string.projects) + ": ${projects.size}") { go(BuilderActivity::class.java) },
            tile(R.drawable.ic_phones, tr(R.string.my_devices), tr(R.string.on_device) + ": ${mine.size}") { go(DevicesActivity::class.java) },
            tile(R.drawable.ic_import, tr(R.string.import_fw), tr(R.string.import_note)) { import() },
            tile(R.drawable.ic_history, tr(R.string.recent_sessions), last?.let { ago(usedAt(it)).toString() } ?: tr(R.string.no_sessions)) { sessions(mine) },
            tile(R.drawable.ic_settings, tr(R.string.settings), tr(R.string.theme) + " · " + tr(R.string.set_language) + " · " + tr(R.string.ball)) { go(SettingsActivity::class.java) })
        val across = if (resources.configuration.screenWidthDp >= 600) 3 else 2
        for (l in tiles.chunked(across)) body.addView(LinearLayout(this).apply {
            clipChildren = false
            l.forEachIndexed { i, v -> addView(v, LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = ui.dp(10) }) }
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
    }

    private fun tile(icon: Int, title: String, note: String, strong: Boolean = false, f: () -> Unit): View = ui.column(14).apply {
        background = ui.pressable(ui.c.card, 18, if (strong) ui.c.accent else ui.c.line)
        minimumHeight = ui.dp(116)
        addView(ui.badge(icon), LinearLayout.LayoutParams(ui.dp(42), ui.dp(42)))
        addView(ui.gap(10))
        addView(ui.text(title, 15.5f, bold = true).apply { maxLines = 2 })
        addView(ui.text(note, 12.5f, ui.c.dim).apply { maxLines = 4; ellipsize = android.text.TextUtils.TruncateAt.END })
        isClickable = true; isFocusable = true
        ui.press(this)
        setOnClickListener { f() }
    }

    private fun phones(mine: List<PhoneModel>): View {
        val row = ui.row().apply { gravity = Gravity.TOP }
        fun put(v: View) = row.addView(v, LinearLayout.LayoutParams(ui.dp(132), -1).apply { marginEnd = ui.dp(10) })
        for (m in mine) put(phone(m, true))
        for (m in Phones.SHOWN.mapNotNull { Phones.find(it) }) if (m !in mine) put(phone(m, false))
        put(ui.column(12).apply {
            gravity = Gravity.CENTER
            background = ui.pressable(ui.c.card, 18, ui.c.line)
            addView(ui.badge(R.drawable.ic_phones), LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
            addView(ui.gap(10))
            addView(ui.text(tr(R.string.all_phones), 14.5f, ui.c.accent, bold = true).centred())
            isClickable = true; isFocusable = true
            ui.press(this)
            setOnClickListener { go(DevicesActivity::class.java) }
        })
        return HorizontalScrollView(this).apply { id = android.R.id.tabs; isHorizontalScrollBarEnabled = false; clipChildren = false; addView(row) }
    }

    private fun phone(m: PhoneModel, installed: Boolean): View = ui.column(12).apply {
        background = ui.pressable(ui.c.card, 18, if (installed) ui.c.accent else ui.c.line)
        gravity = Gravity.CENTER_HORIZONTAL
        addView(ImageView(context).apply { setImageDrawable(PhoneArt(m, ui.c)); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, LinearLayout.LayoutParams(ui.dp(72), ui.dp(84)))
        addView(ui.gap(8))
        addView(ui.text(m.name.removePrefix(m.maker + " "), 14f, bold = true).centred().apply { minLines = 2; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        addView(ui.gap(4))
        addView(ui.chip(if (installed) tr(R.string.on_device) else m.proof.short, if (installed) ui.c.accent else ui.c.proof(m.proof)).centred(), LinearLayout.LayoutParams(-2, -2))
        if (!installed) addView(ui.text(m.way, 11.5f, ui.c.dim).centred().apply { setPadding(0, ui.dp(5), 0, 0) })
        contentDescription = m.name + ", " + if (installed) tr(R.string.on_device) else m.proof.short + ", " + m.way
        isClickable = true; isFocusable = true
        ui.press(this)
        setOnClickListener { details(m) }
    }

    private class Event(val icon: Int, val what: Int, val name: String, val at: Long, val open: () -> Unit)

    private fun recent(mine: List<PhoneModel>, projects: List<Project>): View {
        val l = ArrayList<Event>()
        mine.firstOrNull { usedAt(it) > 0 }?.let { m -> l += Event(R.drawable.ic_play, R.string.act_session, m.name, usedAt(m)) { details(m) } }
        for (m in mine) if (m.needsFirmware && m.core != Core.HOSTED) File(store.bundleDir(m.id), PhonePackage.INFO).lastModified().let { if (it > 0) l += Event(R.drawable.ic_import, R.string.act_import, m.name, it) { details(m) } }
        for (p in projects) l += Event(R.drawable.ic_build, R.string.act_project, p.title, File(p.dir, Project.INFO).lastModified()) { startActivity(Intent(this, BuilderActivity::class.java).putExtra(BuilderActivity.PROJECT, p.id)) }
        if (l.isEmpty()) return ui.text(tr(R.string.no_recent), 14f, ui.c.dim).apply { setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(10)) }
        return ui.card(*l.sortedByDescending { it.at }.take(6).map { e -> (ui.item(e.name, tr(e.what), end = ago(e.at).toString(), f = e.open) as LinearLayout).apply {
            addView(ui.icon(e.icon), 0, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)).apply { marginEnd = ui.dp(14) }) } }.toTypedArray())
    }

    // ---- behind the tiles

    /** a finished package, or a phone's own flash files */
    private fun import() {
        val s = Sheet(ui, tr(R.string.import_fw), tr(R.string.bld_legal))
        s.item(tr(R.string.add_package), tr(R.string.import_note)) { pick() }
        s.item(tr(R.string.add_files), tr(R.string.builder_note)) { startActivity(Intent(this, BuilderActivity::class.java).putExtra(BuilderActivity.FILES_NOW, true)) }
        s.item(tr(R.string.manager), tr(R.string.manager_note)) { go(ManagerActivity::class.java) }
        s.show()
    }

    private fun sessions(mine: List<PhoneModel>) {
        val l = mine.filter { usedAt(it) > 0 }
        if (l.isEmpty()) Sheet(ui, tr(R.string.recent_sessions), tr(R.string.no_sessions)).show() else choose(R.string.recent_sessions, l)
    }
}
