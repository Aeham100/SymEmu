// Projects.kt: a Firmware Builder project on disk: <files>/projects/<n>/ with project.json, copies of the user's firmware files
// and the package made from them. Pure Kotlin (unit-tested).
package com.symemu.android

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class SourceFile(val name: String, val stored: String, val size: Long, val sha256: String, val kind: Flash)

class Project(val dir: File) {
    var phone: String? = null
    /** read by the screen while a file is being added */
    val files = java.util.concurrent.CopyOnWriteArrayList<SourceFile>()
    /** role -> the stored name of its file */
    val roles = LinkedHashMap<String, String>()
    var choices = Choices()
    /** the finished package; any change of the project removes it */
    val out = File(dir, "package.symphone")
    /** the last check's or build's findings, for as long as the project is open */
    var findings: List<Finding> = emptyList()
    val id: String get() = dir.name
    val title: String get() = choices.title.ifBlank { Phones.find(phone)?.name ?: files.firstOrNull()?.name ?: tr(R.string.new_project) }

    fun recipe(all: List<Recipe>) = all.find { it.id == phone }
    fun file(f: SourceFile) = File(dir, f.stored)
    fun inputs(r: Recipe) = r.needs.mapNotNull { w -> files.find { it.stored == roles[w.role] }?.let { Input(w.role, it.name, file(it), it.kind, it.sha256) } }
    fun kinds() = files.map { it.name to it.kind }

    fun save() {
        dir.mkdirs()
        val o = JSONObject().put("schema", 1).put("phone", phone ?: "").put("roles", JSONObject(roles as Map<*, *>))
            .put("files", JSONArray().also { a -> files.forEach { a.put(JSONObject().put("name", it.name).put("stored", it.stored).put("size", it.size).put("sha256", it.sha256).put("kind", it.kind.name)) } })
            .put("options", JSONObject().put("title", choices.title).put("clock", choices.clock).put("radio", choices.radio).put("trim", choices.trim).put("small", choices.small))
        val t = File(dir, "$INFO.new")
        t.writeText(o.toString(1))
        if (!t.renameTo(File(dir, INFO))) throw java.io.IOException(tr(R.string.err_storage))
    }

    /** after a change of the files, the phone or the options */
    fun changed() { out.delete(); findings = emptyList(); save() }

    /** chooses the phone (when none is chosen) and every file's place again */
    fun arrange(all: List<Recipe>) {
        if (phone == null) phone = Recipe.match(all, kinds()).firstOrNull()?.id
        roles.clear()
        recipe(all)?.let { r -> for ((role, i) in Recipe.roles(r, kinds())) roles[role] = files[i].stored }
    }

    private fun free(): String { var n = 1; while (File(dir, "f$n").exists()) n++; return "f$n" }

    /** copies a file into the project; what became of it, in words, when it is not (all) there now */
    fun add(name: String, i: InputStream, tick: (Long) -> Unit = {}): List<String> {
        dir.mkdirs()
        val f = File(dir, free())
        val said = ArrayList<String>()
        try {
            val sha = take(i, f, tick)
            val k = Flash.of(Blob.map(f))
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
                            val ik = Flash.of(Blob.map(g))
                            if (ik.usable) { usable++; keep(inner, g, s, ik)?.let { said += it } } else if (ik == Flash.NEWER) said += "$inner: " + tr(ik.label)
                        } catch (x: BadPack) { said += "$inner: ${why(x)}"
                        } finally { if (files.none { it.stored == g.name }) g.delete() }
                    }
                    if (usable == 0 && said.isEmpty()) said += "$name: " + tr(R.string.flash_unknown)
                }
                k.usable -> keep(name, f, sha, k)?.let { said += it }
                else -> said += "$name: " + tr(k.label)
            }
        } catch (x: BadPack) { said += "$name: ${why(x)}"
        } finally { if (files.none { it.stored == f.name }) f.delete() }
        return said
    }

    private fun keep(name: String, f: File, sha: String, k: Flash): String? {
        if (files.any { it.sha256 == sha }) return tr(R.string.file_there, name)
        files += SourceFile(PhonePackage.line(name).ifEmpty { f.name }, f.name, f.length(), sha, k)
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

    fun drop(f: SourceFile) { files.remove(f); file(f).delete(); roles.values.remove(f.stored) }

    companion object {
        const val INFO = "project.json"
        private const val MAX = 1L shl 30

        fun load(dir: File): Project? = try {
            val o = JSONObject(File(dir, INFO).readText())
            Project(dir).apply {
                phone = o.optString("phone").ifEmpty { null }
                val a = o.getJSONArray("files")
                for (i in 0 until a.length()) a.getJSONObject(i).let { f ->
                    val s = SourceFile(f.getString("name"), f.getString("stored"), f.getLong("size"), f.getString("sha256"), Flash.valueOf(f.getString("kind")))
                    if (File(dir, s.stored).length() == s.size) files += s
                }
                o.optJSONObject("roles")?.let { r -> for (k in r.keys()) if (files.any { it.stored == r.getString(k) }) roles[k] = r.getString(k) }
                o.optJSONObject("options")?.let { c -> choices = Choices(c.optString("title"), c.optString("clock", Choices.LOCAL), c.optBoolean("radio", true), c.optBoolean("trim", true), c.optBoolean("small", true)) }
            }
        } catch (e: Exception) { null }

        fun all(root: File): List<Project> = (root.listFiles() ?: emptyArray()).filter { File(it, INFO).exists() }.sortedByDescending { File(it, INFO).lastModified() }.mapNotNull { load(it) }

        fun create(root: File, phone: String? = null): Project {
            var n = 1
            while (File(root, "$n").exists()) n++
            return Project(File(root, "$n")).apply { this.phone = phone; save() }
        }
    }
}
