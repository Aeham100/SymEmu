// Projects.kt: a Firmware Builder project on disk: <files>/projects/<n>/ with project.json, copies of the user's firmware files
// and the package made from them. Pure Kotlin (unit-tested).
package com.symemu.android

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** one firmware file of a project: the name it came with, its copy in the project's folder, what it is, and its ROM header's size (0: none) */
data class SourceFile(val name: String, val stored: String, val size: Long, val sha256: String, val kind: Flash, val rom: Int = 0)

class Project(val dir: File) {
    var phone: String? = null
    /** the user chose the phone: files that come later do not change it */
    var phoneByHand = false
    /** read by the screen while a file is being added */
    val files = java.util.concurrent.CopyOnWriteArrayList<SourceFile>()
    /** role -> the stored name of its file: one entry for each part of the firmware */
    val roles = LinkedHashMap<String, String>()
    /** the roles the user filled (or emptied) himself: nothing else changes them */
    val byHand = LinkedHashSet<String>()
    var choices = Choices()
    /** the finished package; any change of the project removes it */
    val out = File(dir, "package.symphone")
    /** the last check's or build's findings, for as long as the project is open */
    var findings: List<Finding> = emptyList()
    /** new files for places that have one: the screen asks the user about each */
    var questions: List<Pair<Need, SourceFile>> = emptyList()
    val id: String get() = dir.name
    val title: String get() = choices.title.ifBlank { Phones.find(phone)?.name ?: files.firstOrNull()?.name ?: tr(R.string.new_project) }

    fun recipe(all: List<Recipe>) = all.find { it.id == phone }
    fun file(f: SourceFile) = File(dir, f.stored)
    fun of(role: String): SourceFile? = roles[role]?.let { s -> files.find { it.stored == s } }
    fun roleOf(f: SourceFile): String? = roles.entries.find { it.value == f.stored }?.key
    fun inputs(r: Recipe) = r.needs.mapNotNull { w -> of(w.role)?.let { Input(w.role, it.name, file(it), it.kind, it.sha256) } }

    fun save() {
        dir.mkdirs()
        val o = JSONObject().put("schema", SCHEMA).put("phone", phone ?: "").put("phone_by_hand", phoneByHand).put("roles", JSONObject(roles as Map<*, *>)).put("by_hand", JSONArray(byHand))
            .put("files", JSONArray().also { a -> files.forEach { a.put(JSONObject().put("name", it.name).put("stored", it.stored).put("size", it.size).put("sha256", it.sha256).put("kind", it.kind.name).put("rom", it.rom)) } })
            .put("options", JSONObject().put("title", choices.title).put("clock", choices.clock).put("radio", choices.radio).put("trim", choices.trim).put("small", choices.small))
        val t = File(dir, "$INFO.new")
        t.writeText(o.toString(1))
        if (!t.renameTo(File(dir, INFO))) throw java.io.IOException(tr(R.string.err_storage))
    }

    /** after a change of the files, the phone or the options */
    fun changed() { out.delete(); findings = emptyList(); save() }

    /** finds the phone (unless the user chose it) and a file for every free place. A place that has its file keeps it; true: something changed */
    fun arrange(all: List<Recipe>): Boolean {
        val before = phone to LinkedHashMap(roles)
        if (!phoneByHand) Recipe.only(all, files).let { best -> if (best != null) phone = best.id else if (phone != null && Recipe.match(all, files).none { it.id == phone }) phone = null }
        if (phone != before.first) roles.keys.retainAll(byHand)            // another phone: its own files come first
        val r = recipe(all)
        roles.entries.removeAll { (role, _) -> val f = of(role); val w = r?.needs?.find { it.role == role }; f == null || w == null || role !in byHand && r.fit(w, f) == Fit.NO }
        if (r != null) Recipe.roles(r, files, roles, byHand).let { for ((role, f) in it) roles[role] = f }
        return before != phone to roles
    }

    /** the user's own choice for a place; a file leaves the place it had. null: the place stays empty */
    fun assign(role: String, f: SourceFile?) {
        if (f != null) roleOf(f)?.let { old -> if (old != role) { roles.remove(old); byHand -= old } }
        byHand += role
        if (f == null) roles.remove(role) else roles[role] = f.stored
        changed()
    }

    fun choosePhone(id: String, all: List<Recipe>) { if (id != phone) { byHand.clear(); roles.clear() }; phone = id; phoneByHand = true; arrange(all); changed() }

    /** the files without a place that would fit one another file has: the user decides whether they replace it */
    fun rivals(all: List<Recipe>, among: Collection<SourceFile> = files): List<Pair<Need, SourceFile>> = recipe(all)?.let { r ->
        among.filter { roleOf(it) == null }.mapNotNull { f -> r.needs.filter { it.role in roles && r.fit(it, f) != Fit.NO }.maxByOrNull { r.fit(it, f).points }?.let { it to f } } } ?: emptyList()

    private fun free(): String { var n = 1; while (File(dir, "f$n").exists()) n++; return "f$n" }

    /** copies a file into the project; what became of it, in words, when it is not (all) there now */
    fun add(name: String, i: InputStream, tick: (Long) -> Unit = {}): List<String> {
        dir.mkdirs()
        val f = File(dir, free())
        val said = ArrayList<String>()
        try {
            val sha = take(i, f, tick)
            val look = Flash.look(Blob.map(f)); val k = look.kind
            when {
                k == Flash.PACKAGE -> said += tr(R.string.is_package, name)
                k == Flash.ZIP -> ZipInputStream(f.inputStream().buffered(1 shl 16)).use { z ->
                    var n = 0; var usable = 0
                    while (true) {
                        val e = z.nextEntry ?: break
                        if (e.isDirectory) continue
                        if (++n > 500) break
                        val g = File(dir, free())
                        val inner = e.name.substringAfterLast('/').substringAfterLast('\\')
                        try {
                            val s = take(z, g, tick)
                            val il = Flash.look(Blob.map(g)); val ik = il.kind
                            if (ik.usable) { usable++; keep(inner, g, s, il)?.let { said += it } } else if (ik == Flash.NEWER) said += "$inner: " + tr(ik.label)
                        } catch (x: BadPack) { said += "$inner: ${why(x)}"
                        } finally { if (files.none { it.stored == g.name }) g.delete() }
                    }
                    if (usable == 0 && said.isEmpty()) said += "$name: " + tr(R.string.flash_unknown)
                }
                k.usable -> keep(name, f, sha, look)?.let { said += it }
                else -> said += "$name: " + tr(k.label)
            }
        } catch (x: BadPack) { said += "$name: ${why(x)}"
        } finally { if (files.none { it.stored == f.name }) f.delete() }
        return said
    }

    private fun keep(name: String, f: File, sha: String, k: Flash.Look): String? {
        if (files.any { it.sha256 == sha }) return tr(R.string.file_there, name)
        files += SourceFile(PhonePackage.line(name).ifEmpty { f.name }, f.name, f.length(), sha, k.kind, k.header?.size ?: 0)
        return null
    }

    private fun take(i: InputStream, to: File, tick: (Long) -> Unit): String {
        val d = MessageDigest.getInstance("SHA-256")
        var n = 0L
        to.outputStream().use { o ->
            val b = ByteArray(1 shl 16)
            while (true) {
                val k = i.read(b)
                if (k < 0) break
                n += k
                if (n > MAX) throw BadPack(tr(R.string.flash_too_large))
                d.update(b, 0, k); o.write(b, 0, k); tick(n)
            }
        }
        return FirmwareBuilder.hex(d.digest())
    }

    /** its place is free again, also for another file */
    fun drop(f: SourceFile) { roleOf(f)?.let { roles.remove(it); byHand -= it }; files.remove(f); file(f).delete() }

    companion object {
        const val INFO = "project.json"
        private const val MAX = 1L shl 30

        /** 2: the roles' ids of now, and what the user chose by hand. Beta 1.5 (1) took language files for system images: its files are looked at again */
        private const val SCHEMA = 2

        fun load(dir: File): Project? = try {
            val o = JSONObject(File(dir, INFO).readText())
            val old = o.optInt("schema", 1) < SCHEMA
            Project(dir).apply {
                phone = o.optString("phone").ifEmpty { null }
                phoneByHand = o.optBoolean("phone_by_hand", old && phone != null)
                val a = o.getJSONArray("files")
                for (i in 0 until a.length()) a.getJSONObject(i).let { f ->
                    val s = SourceFile(f.getString("name"), f.getString("stored"), f.getLong("size"), f.getString("sha256"), Flash.valueOf(f.getString("kind")), f.optInt("rom"))
                    if (File(dir, s.stored).length() == s.size) files += if (old) Flash.look(Blob.map(File(dir, s.stored))).let { s.copy(kind = it.kind, rom = it.header?.size ?: 0) } else s
                }
                o.optJSONArray("by_hand")?.let { h -> for (i in 0 until h.length()) byHand += h.getString(i) }
                o.optJSONObject("roles")?.let { r -> for (k in r.keys()) if (files.any { it.stored == r.getString(k) }) roles[Role.OLD[k] ?: k] = r.getString(k) else byHand -= k }
                o.optJSONObject("options")?.let { c -> choices = Choices(c.optString("title"), c.optString("clock", Choices.LOCAL), c.optBoolean("radio", true), c.optBoolean("trim", true), c.optBoolean("small", true)) }
                if (old) File(dir, INFO).let { f -> val at = f.lastModified(); try { save(); f.setLastModified(at) } catch (e: java.io.IOException) { } }       // looked at once
            }
        } catch (e: Exception) { null }

        /** a project as it was left; one made by an older SymEmu gets its files' places anew */
        fun open(dir: File, all: List<Recipe>): Project? = load(dir)?.also { if (it.arrange(all)) it.changed() }

        fun all(root: File): List<Project> = (root.listFiles() ?: emptyArray()).filter { File(it, INFO).exists() }.sortedByDescending { File(it, INFO).lastModified() }.mapNotNull { load(it) }

        fun create(root: File, phone: String? = null): Project {
            var n = 1
            while (File(root, "$n").exists()) n++
            return Project(File(root, "$n")).apply { this.phone = phone; phoneByHand = phone != null; save() }
        }
    }
}
