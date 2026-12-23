// BuilderActivity.kt: the Firmware Builder: the list of projects, and one project from its firmware files to a phone package.
// The work itself is in Projects.kt and FirmwareBuilder.kt.
package com.symemu.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.view.View
import android.widget.LinearLayout
import java.io.File
import java.io.OutputStream

class BuilderActivity : Screen() {
    private lateinit var body: LinearLayout
    private lateinit var root: File
    private lateinit var recipes: List<Recipe>
    private var project: Project? = null

    companion object {
        const val PHONE = "phone"           // a new project for this phone
        private const val PROJECT = "project"
        private const val FILES = 3
        /** the open project, for as long as the process lives: work goes on while the screen is made again */
        private var current: Project? = null
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        root = File(filesDir, "projects")
        recipes = Recipe.all(assets.open("builder/builder.json").use { it.reader().readText() })
        val id = saved?.getString(PROJECT) ?: intent.getStringExtra(PROJECT)
        project = when {
            id != null -> current?.takeIf { it.id == id && it.dir.isDirectory } ?: Project.load(File(root, id))
            intent.hasExtra(PHONE) -> intent.getStringExtra(PHONE).let { p -> Project.all(root).find { it.phone == p } ?: Project.create(root, p) }
            else -> null
        }
        if (id != null && project == null) { body = ui.column(); show("", body = body); finish(); return }
        project?.let { current = it }
        body = ui.column()
        val p = project
        show(p?.title ?: tr(R.string.builder), if (p == null) tr(R.string.builder_note) else tr(R.string.builder), body = body)
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); project?.let { o.putString(PROJECT, it.id) } }

    override fun refresh() {
        body.removeAllViews()
        val p = project
        if (p == null) projects() else if (p.dir.isDirectory) project(p) else finish()
    }

    private fun size(n: Long) = Formatter.formatShortFileSize(this, n)
    private fun open(p: Project) { current = p; startActivity(Intent(this, BuilderActivity::class.java).putExtra(PROJECT, p.id)) }
    private fun small(s: String) = ui.text(s, 14f, ui.c.dim).apply { setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(10)) }
    private fun button(label: Int, primary: Boolean = false, f: () -> Unit) = body.addView(ui.button(tr(label), primary) { if (!Work.running) f() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })

    // ---- the projects

    private fun projects() {
        body.addView(small(tr(R.string.bld_intro) + "\n\n" + tr(R.string.bld_legal)))
        button(R.string.new_project, primary = true) { open(Project.create(root)) }
        body.addView(ui.head(tr(R.string.projects)))
        val l = Project.all(root)
        if (l.isEmpty()) body.addView(small(tr(R.string.no_projects)))
        else body.addView(ui.card(*l.map { p -> ui.item(p.title, listOfNotNull(Phones.find(p.phone)?.name, size(p.files.sumOf { it.size }), tr(R.string.build_done).takeIf { p.out.exists() }).joinToString(" · ")) { open(p) } }.toTypedArray()))
    }

    // ---- one project

    private fun project(p: Project) {
        val r = p.recipe(recipes)
        findViewById<android.widget.TextView>(android.R.id.title)?.say(p.title)
        body.addView(ui.head(tr(R.string.files)))
        if (p.files.isEmpty()) body.addView(small(tr(R.string.bld_intro)))
        else body.addView(ui.card(*p.files.map { f -> ui.item(f.name, tr(f.kind.label) + " · " + size(f.size)) { fileMenu(p, f) } }.toTypedArray()))
        button(R.string.add_files, primary = p.files.isEmpty()) { pick(FILES, many = true) }

        body.addView(ui.head(tr(R.string.phone)))
        val m = Phones.find(p.phone)
        body.addView(ui.card(ui.item(m?.name ?: tr(R.string.choose_phone), m?.let { "${it.os} · ${it.proof.short}" } ?: if (p.files.isEmpty()) "" else tr(R.string.no_match), end = "›") { phones(p) }))
        if (m != null && m.note.isNotEmpty()) body.addView(small(m.note))

        if (r != null) {
            body.addView(ui.head(tr(R.string.components)))
            body.addView(ui.card(*r.needs.map { w ->
                val f = p.files.find { it.stored == p.roles[w.role] }
                val name = w.label + if (w.optional) " (" + tr(R.string.optional) + ")" else ""
                ui.item(name, f?.name ?: (tr(R.string.not_chosen) + ". " + tr(R.string.expected, w.name)), if (f == null && !w.optional) ui.c.bad else ui.c.text, end = "›") { component(p, r, w) }
            }.toTypedArray()))
            options(p, r)
            if (p.findings.isNotEmpty()) findings(p.findings)
            body.addView(ui.gap(10))
            if (p.out.exists()) {
                body.addView(ui.head(tr(R.string.build_done) + " · " + size(p.out.length())))
                button(R.string.install, primary = true) { add { p.out.inputStream() } }
                button(R.string.export) { askWhere(r.id) }
            } else {
                button(R.string.validate) { check(p, r) }
                button(R.string.build, primary = p.files.isNotEmpty()) { build(p, r) }
            }
        }
        body.addView(ui.gap(14))
        body.addView(ui.button(tr(R.string.delete_project), color = ui.c.bad) {
            if (!Work.running) ask(ui, tr(R.string.delete_project_ask, p.title), tr(R.string.delete_project_note), tr(R.string.delete)) { p.dir.deleteRecursively(); current = null; finish() }
        })
    }

    private fun fileMenu(p: Project, f: SourceFile) {
        val s = Sheet(ui, f.name, tr(f.kind.label) + " · " + size(f.size))
        s.body.addView(ui.text("SHA-256\n" + f.sha256, 12f, ui.c.dim).apply { setTextIsSelectable(true); textDirection = View.TEXT_DIRECTION_LTR })
        s.body.addView(ui.gap(8))
        s.item(tr(R.string.remove), color = ui.c.bad, enabled = !Work.running) { p.drop(f); p.changed(); refresh() }
        s.show()
    }

    private fun phones(p: Project) {
        if (Work.running) return
        val best = Recipe.match(recipes, p.kinds()).filter { r -> Recipe.roles(r, p.kinds()).let { got -> r.needs.all { it.optional || it.role in got } } }
        val s = Sheet(ui, tr(R.string.choose_phone))
        fun list(title: Int, l: List<Recipe>) {
            if (l.isEmpty()) return
            s.body.addView(ui.head(tr(title)))
            for (r in l) { val m = Phones.find(r.id)!!; s.choice(m.name, "${m.os} · ${m.proof.short}", p.phone == r.id) { p.phone = r.id; p.arrange(recipes); p.changed(); refresh() } }
        }
        list(R.string.best_match, best)
        list(if (best.isEmpty()) R.string.phone else R.string.other_phones, recipes - best.toSet())
        s.show()
    }

    private fun component(p: Project, r: Recipe, w: Need) {
        if (Work.running) return
        val s = Sheet(ui, w.label, tr(R.string.expected, w.name))
        for (f in p.files) if (r.accepts(w.role, f.kind)) s.choice(f.name, tr(f.kind.label), p.roles[w.role] == f.stored) { p.roles.values.remove(f.stored); p.roles[w.role] = f.stored; p.changed(); refresh() }
        s.choice(tr(R.string.not_chosen), "", w.role !in p.roles) { p.roles.remove(w.role); p.changed(); refresh() }
        s.show()
    }

    private fun options(p: Project, r: Recipe) {
        body.addView(ui.head(tr(R.string.options)))
        fun set(c: Choices) { p.choices = c; p.changed(); refresh() }
        val c = p.choices
        val clock = when (c.clock) { Choices.LOCAL -> tr(R.string.clock_local); Choices.UTC -> tr(R.string.clock_utc); else -> c.clock }
        val l = ArrayList<View>()
        l += ui.item(tr(R.string.opt_title), end = p.title) { if (!Work.running) write(tr(R.string.opt_title), c.title, Phones.find(r.id)!!.name) { set(p.choices.copy(title = PhonePackage.line(it))) } }
        l += ui.item(tr(R.string.opt_clock), end = clock) { if (!Work.running) {
            val s = Sheet(ui, tr(R.string.opt_clock))
            s.choice(tr(R.string.clock_local), "", c.clock == Choices.LOCAL) { set(p.choices.copy(clock = Choices.LOCAL)) }
            s.choice(tr(R.string.clock_utc), "", c.clock == Choices.UTC) { set(p.choices.copy(clock = Choices.UTC)) }
            s.choice(tr(R.string.clock_date), "", c.clock != Choices.LOCAL && c.clock != Choices.UTC) { write(tr(R.string.clock_date), c.clock.takeIf { Choices.DATE.matches(it) } ?: "", "2004-12-31") { d ->
                if (Choices.DATE.matches(d)) set(p.choices.copy(clock = d)) else Sheet(ui, tr(R.string.clock_date), tr(R.string.check_date)).show() } }
            s.show()
        } }
        fun toggle(label: Int, note: Int, on: Boolean, f: (Boolean) -> Choices) { l += ui.toggle(tr(label), tr(note), on) { v -> if (!Work.running) set(f(v)) else refresh() } }
        if (r.radio != null) toggle(R.string.opt_radio, R.string.opt_radio_note, c.radio) { p.choices.copy(radio = it) }
        if (r.family == "a2") toggle(R.string.opt_trim, R.string.opt_trim_note, c.trim) { p.choices.copy(trim = it) }
        toggle(R.string.opt_small, R.string.opt_small_note, c.small) { p.choices.copy(small = it) }
        body.addView(ui.card(*l.toTypedArray()))
    }

    private fun write(title: String, value: String, hint: String, f: (String) -> Unit) {
        val s = Sheet(ui, title)
        val e = ui.field(value, hint)
        s.body.addView(e, LinearLayout.LayoutParams(-1, -2))
        s.body.addView(ui.gap(12))
        s.body.addView(ui.button(tr(R.string.save), primary = true) { s.close(); f(e.text.toString().trim()) })
        s.show()
    }

    private fun findings(l: List<Finding>) {
        body.addView(ui.head(tr(R.string.validate)))
        body.addView(ui.card(*l.map { f -> ui.finding(f.level, f.title, f.detail) }.toTypedArray()))
    }

    // ---- the work

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        val p = project
        if (code != FILES || result != RESULT_OK || data == null || p == null) return
        val uris = data.clipData?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } } ?: listOfNotNull(data.data)
        if (uris.isEmpty()) return
        val named: List<Pair<Uri, String>> = uris.map { it to name(it) }
        Work.start(tr(R.string.reading, named.first().second), tr(R.string.add_files)) {
            val said = ArrayList<String>()
            for ((u, n) in named) {
                Work.note(tr(R.string.reading, n))
                try { open(u).use { said += p.add(n, it) } } catch (e: java.io.IOException) { said += "$n: " + tr(R.string.err_storage) }
            }
            p.arrange(recipes)
            p.changed()
            if (said.isEmpty()) null else Work.Result(tr(R.string.add_files), said.joinToString("\n\n"))
        }
    }

    private fun builder(p: Project, r: Recipe) = FirmwareBuilder(r, p.inputs(r), p.choices, File(p.dir, "work"), { n -> assets.open("builder/$n").use { it.readBytes() } }, "SymEmu " + packageManager.getPackageInfo(packageName, 0).versionName)

    private fun check(p: Project, r: Recipe) = Work.start(tr(R.string.step_verify), tr(R.string.validate)) { p.findings = builder(p, r).check(filesDir.usableSpace); null }

    private fun build(p: Project, r: Recipe) = Work.start(tr(R.string.building, p.title), tr(R.string.build_failed), canStop = true) {
        val b = builder(p, r)
        val name = p.title
        b.progress = { n, what, percent -> if (Work.stop) b.stop = true; Work.note(tr(R.string.building, name) + "\n" + tr(R.string.step_of, n, b.steps, what), percent) }
        try {
            val found = b.check(filesDir.usableSpace)
            p.findings = found
            val bad = found.filter { it.level == Level.ERROR }
            if (bad.isNotEmpty()) Work.Result(tr(R.string.build_failed), bad.joinToString("\n\n") { it.title + ": " + it.detail })
            else { b.build(p.out); p.findings = b.notes + found; Work.Result(tr(R.string.build_done), b.notes.joinToString("\n\n") { it.detail }) }
        } finally { File(p.dir, "work").deleteRecursively() }
    }

    override fun export(id: String, out: OutputStream) = project!!.out.inputStream().use { i ->
        val total = project!!.out.length().coerceAtLeast(1); var n = 0L
        val b = ByteArray(1 shl 16)
        while (true) { val k = i.read(b); if (k < 0) break; out.write(b, 0, k); n += k; (n * 100 / total).toInt().let { Work.note(tr(R.string.exporting, "$it%"), it) } }
    }
}
