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
    private var part: String? = null                    // the role the file picker is open for
    private var asking = false

    companion object {
        const val PHONE = "phone"           // a new project for this phone
        const val PROJECT = "project"       // an existing one
        const val FILES_NOW = "files_now"   // a new project that starts with choosing its files
        private const val FILES = 3
        private const val ONE = 4           // the file for one part
        /** the open project, for as long as the process lives: work goes on while the screen is made again */
        private var current: Project? = null
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        root = File(filesDir, "projects")
        recipes = Recipe.all(assets.open("builder/builder.json").use { it.reader().readText() })
        val id = saved?.getString(PROJECT) ?: intent.getStringExtra(PROJECT)
        project = when {
            id != null -> current?.takeIf { it.id == id && it.dir.isDirectory } ?: Project.open(File(root, id), recipes)
            intent.hasExtra(PHONE) -> intent.getStringExtra(PHONE).let { p -> Project.all(root).find { it.phone == p } ?: Project.create(root, p) }
            intent.hasExtra(FILES_NOW) -> Project.create(root)
            else -> null
        }
        part = saved?.getString("part")
        if (id != null && project == null) { body = ui.column(); show("", body = body); finish(); return }
        project?.let { current = it }
        body = ui.column()
        val p = project
        show(p?.title ?: tr(R.string.builder), if (p == null) tr(R.string.builder_note) else tr(R.string.builder), body = body)
        if (id == null && intent.hasExtra(FILES_NOW)) pick(FILES, many = true)
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); project?.let { o.putString(PROJECT, it.id) }; o.putString("part", part) }

    override fun refresh() {
        body.removeAllViews()
        val p = project
        if (p == null) projects() else if (p.dir.isDirectory) { project(p); questions(p) } else finish()
    }

    private fun size(n: Long) = Formatter.formatShortFileSize(this, n).replace(' ', '\u00A0')       // "19 MB" stays on one line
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
        val m = Phones.find(p.phone)
        findViewById<android.widget.TextView>(android.R.id.title)?.say(p.title)
        if (p.files.isEmpty()) body.addView(small(tr(R.string.bld_intro)))
        body.addView(ui.head(tr(R.string.phone)))
        body.addView(ui.card(ui.item(m?.name ?: tr(R.string.choose_phone), m?.let { "${it.os} · ${it.proof.short}" } ?: if (p.files.isEmpty()) "" else tr(R.string.no_match), end = "›") { phones(p) }))
        if (m != null && m.note.isNotEmpty()) body.addView(small(m.note))
        button(R.string.add_files, primary = p.files.isEmpty()) { pick(FILES, many = true) }

        if (r != null) {
            body.addView(ui.head(tr(R.string.components)))
            val needed = r.needs.filter { !it.optional }
            val there = needed.count { p.of(it.role) != null }
            body.addView(ui.text(tr(R.string.parts_ready, there, needed.size), 13.5f, if (there == needed.size) ui.c.good else ui.c.dim).apply { setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(8)) })
            for (w in r.needs) body.addView(part(p, r, w), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
        }
        val loose = p.files.filter { p.roleOf(it) == null }
        if (loose.isNotEmpty()) {
            body.addView(ui.head(tr(if (r == null) R.string.files else R.string.unused_files)))
            body.addView(ui.card(*loose.map { f -> ui.item(f.name, tr(f.kind.label) + " · " + size(f.size), end = "›") { fileMenu(p, f) } }.toTypedArray()))
        }
        if (r != null) {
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

    /** one part of the firmware: its own place with its own file, what the file is and whether it fits */
    private fun part(p: Project, r: Recipe, w: Need): View = ui.column(14).apply {
        val f = p.of(w.role)
        val fit = f?.let { r.fit(w, it) } ?: Fit.NO
        val other = f?.let { Recipe.owner(recipes, r, it.name) }
        val (mark, colour, words) = when {
            f == null && w.optional -> Triple("–", ui.c.dim, tr(R.string.not_chosen))
            f == null -> Triple("✕", ui.c.bad, tr(R.string.not_chosen))
            fit == Fit.NO -> Triple("✕", ui.c.bad, tr(R.string.check_wrong_kind, tr(f.kind.label), w.label))
            other != null -> Triple("✕", ui.c.bad, tr(R.string.check_other_phone, other))
            fit == Fit.NAME -> Triple("✓", ui.c.good, tr(R.string.fit_name))
            fit == Fit.NUMBER -> Triple("✓", ui.c.good, tr(R.string.fit_number))
            else -> Triple("!", ui.c.warn, tr(R.string.fit_kind))
        }
        background = ui.shape(ui.c.card, 16, if (colour == ui.c.bad) ui.c.bad else ui.c.line)
        val top = ui.row()
        top.addView(ui.badge(when (w.role) { Role.SYSTEM -> R.drawable.ic_build; Role.CONTENT, "variant", "lng" -> R.drawable.ic_language; else -> R.drawable.ic_file }, colour), LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)).apply { marginEnd = ui.dp(12) })
        val t = ui.column()
        t.addView(ui.text(w.label, 16f, bold = true))
        val how = listOfNotNull(tr(R.string.optional).takeIf { w.optional }, if (f == null) null else tr(if (w.role in p.byHand) R.string.by_hand else R.string.auto_chosen))
        if (how.isNotEmpty()) t.addView(ui.text(how.joinToString(" · "), 12.5f, ui.c.dim))
        top.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        addView(top)
        addView(ui.gap(10))
        if (f != null) {
            addView(ui.text(f.name, 15.5f, bold = true).apply { setOnClickListener { if (!Work.running) fileMenu(p, f) } })
            addView(ui.text(tr(f.kind.label) + " · " + size(f.size), 13f, ui.c.dim))
        } else addView(ui.text(tr(R.string.expected, w.name), 13f, ui.c.dim))
        addView(ui.text("$mark $words", 13f, colour).apply { setPadding(0, ui.dp(4), 0, 0) })
        addView(ui.gap(10))
        val does = ui.row()
        fun act(label: Int, colour: Int, g: () -> Unit) = does.addView(ui.button(tr(label), color = colour) { if (!Work.running) g() }.apply { contentDescription = tr(label) + ", " + w.label },
            LinearLayout.LayoutParams(0, -1, 1f).apply { if (does.childCount > 0) marginStart = ui.dp(10) })
        act(if (f == null) R.string.choose_file else R.string.replace, ui.c.accent) { component(p, r, w) }
        if (f != null) act(R.string.remove, ui.c.bad) { remove(p, f) }
        addView(does, LinearLayout.LayoutParams(-1, -2))
    }

    private fun remove(p: Project, f: SourceFile) { p.drop(f); p.arrange(recipes); p.changed(); refresh() }

    private fun fileMenu(p: Project, f: SourceFile) {
        val s = Sheet(ui, f.name, tr(f.kind.label) + " · " + size(f.size))
        s.body.addView(ui.text("SHA-256\n" + f.sha256, 12f, ui.c.dim).apply { setTextIsSelectable(true); textDirection = View.TEXT_DIRECTION_LTR })
        s.body.addView(ui.gap(8))
        p.recipe(recipes)?.let { r -> for (w in r.needs) if (r.fit(w, f) != Fit.NO && p.of(w.role) != f) s.item(tr(R.string.use_as, w.label), enabled = !Work.running) { place(p, r, w, f) } }
        s.item(tr(R.string.remove), color = ui.c.bad, enabled = !Work.running) { remove(p, f) }
        s.show()
    }

    private fun phones(p: Project) {
        if (Work.running) return
        val best = Recipe.match(recipes, p.files).filter { r -> Recipe.roles(r, p.files).let { got -> r.needs.all { it.optional || it.role in got } } }
        val s = Sheet(ui, tr(R.string.choose_phone))
        fun list(title: Int, l: List<Recipe>) {
            if (l.isEmpty()) return
            s.body.addView(ui.head(tr(title)))
            for (r in l) { val m = Phones.find(r.id)!!; s.choice(m.name, "${m.os} · ${m.proof.short}", p.phone == r.id) { p.choosePhone(r.id, recipes); refresh() } }
        }
        list(R.string.best_match, best)
        list(if (best.isEmpty()) R.string.phone else R.string.other_phones, recipes - best.toSet())
        s.show()
    }

    /** the user's own choice for a part: one of the project's files that fit it, or a new one */
    private fun component(p: Project, r: Recipe, w: Need) {
        fun other() { part = w.role; pick(ONE) }
        if (p.files.none { r.fit(w, it) != Fit.NO && p.of(w.role) != it }) return other()
        val s = Sheet(ui, w.label, tr(R.string.expected, w.name))
        for (f in p.files) if (r.fit(w, f) != Fit.NO) s.choice(f.name, tr(f.kind.label) + " · " + size(f.size), p.of(w.role) == f) { place(p, r, w, f) }
        s.item(tr(R.string.other_file)) { other() }
        s.show()
    }

    /** puts a file into a part's place. Nothing that is already chosen changes without a question */
    private fun place(p: Project, r: Recipe, w: Need, f: SourceFile, then: () -> Unit = {}) {
        val now = p.of(w.role)
        val from = r.needs.find { it.role == p.roleOf(f) }
        fun go() { p.assign(w.role, f); if (p.arrange(recipes)) p.changed(); refresh() }
        if (now == f) return then()
        if (now == null && from == null) { go(); return then() }
        val s = Sheet(ui, if (now != null) tr(R.string.replace_ask, f.name, now.name) else tr(R.string.move_ask, f.name), w.label + if (from != null) "\n" + tr(R.string.move_note, from.label) else "")
        s.body.addView(ui.button(tr(if (now != null) R.string.replace else R.string.use_as, w.label), primary = true) { s.close(); go() })
        s.body.addView(ui.gap(10))
        s.body.addView(ui.button(tr(R.string.keep_it)) { s.close() })
        s.onClosed = then
        s.show()
    }

    /** new files that fit a part which has its file already */
    private fun questions(p: Project) {
        val r = p.recipe(recipes) ?: return
        if (asking || Work.running || isFinishing) return
        val (w, f) = p.questions.firstOrNull() ?: return
        p.questions = p.questions.drop(1)
        if (f !in p.files) return questions(p)
        asking = true
        place(p, r, w, f) { asking = false; questions(p) }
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
        val p = project ?: return
        if (code != FILES && code != ONE) return
        val role = part.takeIf { code == ONE }
        part = null
        val uris = data?.takeIf { result == RESULT_OK }?.let { d -> d.clipData?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } } ?: listOfNotNull(d.data) } ?: emptyList()
        if (uris.isEmpty()) {
            if (intent.hasExtra(FILES_NOW) && p.files.isEmpty()) { p.dir.deleteRecursively(); current = null; finish() }         // nothing was chosen
            return
        }
        val named: List<Pair<Uri, String>> = uris.map { it to name(it) }
        Work.start(tr(R.string.reading, named.first().second), tr(R.string.add_files)) {
            val said = ArrayList<String>()
            val before = p.files.toList()
            for ((u, n) in named) {
                Work.note(tr(R.string.reading, n))
                try { open(u).use { said += p.add(n, it) } } catch (e: java.io.IOException) { said += "$n: " + tr(R.string.err_storage) }
            }
            val new = p.files - before.toSet()
            val r = p.recipe(recipes)
            val w = r?.needs?.find { it.role == role }
            val one = new.singleOrNull()
            if (r != null && w != null && one != null) {                    // for this part, the user said
                if (r.fit(w, one) == Fit.NO) said += one.name + ": " + tr(R.string.check_wrong_kind, tr(one.kind.label), w.label)
                else if (p.of(w.role) == null) p.assign(w.role, one)
                else p.questions = listOf(w to one)
            }
            p.arrange(recipes)
            if (w == null || p.questions.isEmpty()) p.questions = p.rivals(recipes, new)
            p.changed()
            if (said.isEmpty()) null else Work.Result(tr(R.string.add_files), said.joinToString("\n\n"))
        }
    }

    private fun builder(p: Project, r: Recipe) = FirmwareBuilder(r, p.inputs(r), p.choices, File(p.dir, "work"), { n -> assets.open("builder/$n").use { it.readBytes() } }, "SymEmu " + packageManager.getPackageInfo(packageName, 0).versionName)

    private fun check(p: Project, r: Recipe) = Work.start(tr(R.string.step_verify), tr(R.string.validate)) { p.findings = builder(p, r).check(filesDir.usableSpace) { Recipe.owner(recipes, r, it) }; null }

    private fun build(p: Project, r: Recipe) = Work.start(tr(R.string.building, p.title), tr(R.string.build_failed), canStop = true) {
        val b = builder(p, r)
        val name = p.title
        b.progress = { n, what, percent -> if (Work.stop) b.stop = true; Work.note(tr(R.string.building, name) + "\n" + tr(R.string.step_of, n, b.steps, what), percent) }
        try {
            val found = b.check(filesDir.usableSpace) { Recipe.owner(recipes, r, it) }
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
