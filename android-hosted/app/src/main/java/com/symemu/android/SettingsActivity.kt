// SettingsActivity.kt: Appearance, Language, Firmware, Emulator, About. A phone reads its settings when it starts.
package com.symemu.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

class SettingsActivity : Screen() {
    private lateinit var body: LinearLayout

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        body = ui.column()
        show(tr(R.string.settings), body = body)
    }

    override fun refresh() {
        body.removeAllViews()
        fun part(title: Int, vararg v: android.view.View) { body.addView(ui.head(tr(title))); body.addView(ui.card(*v)) }
        val open = { c: Class<*> -> { startActivity(Intent(this, c)) } }

        part(R.string.set_look, ui.item(tr(R.string.theme), end = tr(Look.theme(this).label)) { themes() })
        part(R.string.set_language, ui.item(tr(R.string.set_language), end = Look.LANGUAGES[Look.language(this)] ?: tr(R.string.system_default)) { languages() })
        part(R.string.set_firmware,
            ui.item(tr(R.string.builder), tr(R.string.builder_note), f = open(BuilderActivity::class.java)),
            ui.item(tr(R.string.import_fw), tr(R.string.import_note)) { pick() },
            ui.item(tr(R.string.manager), tr(R.string.manager_note), f = open(ManagerActivity::class.java)))
        part(R.string.set_emulator,
            ui.item(tr(R.string.performance)) { performance() },
            ui.item(tr(R.string.graphics)) { graphics() },
            ui.item(tr(R.string.audio)) { audio() },
            ui.item(tr(R.string.input)) { input() },
            ui.item("Nokia 808: " + tr(R.string.start_check), tr(R.string.start_check_note), f = open(MainActivity::class.java)))
        part(R.string.about,
            ui.item(tr(R.string.version), end = packageManager.getPackageInfo(packageName, 0).versionName ?: "") { about() },
            ui.item(tr(R.string.release_info)) { Sheet(ui, tr(R.string.release_info), "SymEmu " + packageManager.getPackageInfo(packageName, 0).versionName).apply { body.addView(ui.text(tr(R.string.news), 15f)) }.show() },
            ui.item(tr(R.string.licenses)) { licenses() },
            ui.item(tr(R.string.source_code), "github.com/Aeham100/SymEmu") { browse() })
    }

    // ---- appearance and language

    private fun themes() {
        val s = Sheet(ui, tr(R.string.theme))
        for (t in Theme.entries) s.choice(tr(t.label), "", t == Look.theme(this)) { restyle { Look.setTheme(this, t) } }
        s.show()
    }

    private fun languages() {
        val now = Look.language(this)
        val s = Sheet(ui, tr(R.string.set_language))
        s.choice(tr(R.string.system_default), "", now.isEmpty()) { restyle { Look.setLanguage(this, "") } }
        for ((tag, name) in Look.LANGUAGES) s.choice(name, "", tag == now) { restyle { Look.setLanguage(this, tag) } }
        s.show()
    }

    // ---- emulator

    private fun performance() {
        val s = Sheet(ui, tr(R.string.performance), tr(R.string.next_start))
        s.toggle(tr(R.string.pause), tr(R.string.pause_note), settings.pauseInBackground) { settings.pauseInBackground = it }
        s.toggle(tr(R.string.autosave), tr(R.string.autosave_note), settings.autoSave) { settings.autoSave = it }
        for (mb in Settings.CACHES) s.choice(tr(R.string.cache) + ": " + value("$mb MB"), if (mb == Settings.CACHES.last()) tr(R.string.cache_note) else "", settings.codeCache == mb) { settings.codeCache = mb }
        s.show()
    }

    private fun graphics() {
        val s = Sheet(ui, tr(R.string.graphics))
        s.toggle(tr(R.string.sharp), tr(R.string.sharp_note), settings.sharpPixels) { settings.sharpPixels = it }
        s.toggle(tr(R.string.show_fps), "", settings.showSpeed) { settings.showSpeed = it }
        for (n in GlArgs.MSAA_CHOICES) s.choice("Nokia 808: " + tr(R.string.aa) + ": " + if (n == 0) tr(R.string.off) else value("${n}x"), "", GlArgs.msaa(this) == n) { GlArgs.setMsaa(this, n) }
        s.show()
    }

    private fun audio() = Sheet(ui, tr(R.string.audio), tr(R.string.next_start)).toggle(tr(R.string.sound), tr(R.string.sound_note), settings.sound) { settings.sound = it }.show()

    private fun input() {
        val s = Sheet(ui, tr(R.string.input))
        s.toggle(tr(R.string.on_screen_keys), "", settings.showKeys) { settings.showKeys = it }
        s.toggle(tr(R.string.haptics), "", settings.haptics) { settings.haptics = it }
        for ((v, n) in Settings.KEYPAD_SIZES) s.choice(tr(R.string.key_size) + ": " + tr(n), "", settings.keypadSize == v) { settings.keypadSize = v }
        s.show()
    }

    // ---- about

    private fun about() {
        val s = Sheet(ui, "SymEmu " + packageManager.getPackageInfo(packageName, 0).versionName)
        s.body.addView(ui.text(tr(R.string.about_text) + "\n\n" + tr(R.string.about_firmware), 14f))
        s.show()
    }

    /** the texts as their authors wrote them: assets/licenses/, "NN Title.txt" */
    private fun licenses() {
        val s = Sheet(ui, tr(R.string.licenses))
        for (f in assets.list("licenses")!!.sorted()) s.item(f.substringAfter(' ').removeSuffix(".txt")) {
            val t = Sheet(ui, f.substringAfter(' ').removeSuffix(".txt"))
            // a long text in one view is slow to lay out: one view per part
            for (p in assets.open("licenses/$f").use { it.reader().readText() }.split(Regex("\n\\s*\n")).chunked(12))
                t.body.addView(ui.text(p.joinToString("\n\n") + "\n", 12f).apply { textDirection = android.view.View.TEXT_DIRECTION_LTR; setTextIsSelectable(true) })
            t.show()
        }
        s.show()
    }

    private fun browse() = try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Aeham100/SymEmu"))) } catch (e: android.content.ActivityNotFoundException) { }
}
