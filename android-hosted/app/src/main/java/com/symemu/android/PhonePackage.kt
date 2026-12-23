// PhonePackage.kt: a phone package (.symphone, made by tools/symemu/pack.py) for the QEMU engine: reading phone.json,
// installing the zip, and the QEMU command line. A package comes from outside, so nothing in it is trusted: file names stay
// below the package directory, files must match their SHA-256, and its QEMU options are the ones in OPTIONS only (no
// devices, sockets, network, or files elsewhere). Pure Kotlin (unit-tested).
package com.symemu.android

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class PackageFile(val name: String, val size: Long, val sha256: String)
data class Drive(val file: String, val from: String?, val sizeMb: Long)

class PhonePackage(
    val id: String, val name: String, val width: Int, val height: Int,
    val args: List<String>, val keys: Map<String, String>, val drives: List<Drive>, val files: List<PackageFile>,
    val title: String = name, val romVersion: String = "", val sources: List<String> = emptyList(),      // from the Firmware Builder
) {
    /** changes with any file or argument: a save state belongs to one version of its package */
    val fingerprint: String by lazy {
        val d = MessageDigest.getInstance("SHA-256")
        files.sortedBy { it.name }.forEach { d.update("${it.name} ${it.sha256}\n".toByteArray()) }
        args.forEach { d.update((it + "\n").toByteArray()) }
        d.digest().take(8).joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val SCHEMA = 1
        const val INFO = "phone.json"
        val OPTIONS = setOf("-M", "-cpu", "-m", "-global", "-kernel", "-dtb", "-bios", "-rtc")
        private val MACHINE_OPTIONS = setOf("ppm", "isi", "flash", "nos")
        private val FILE_NAME = Regex("[A-Za-z0-9_][A-Za-z0-9_.-]*(/[A-Za-z0-9_][A-Za-z0-9_.-]*){0,2}")
        private val ID = Regex("[a-z0-9][a-z0-9-]{1,40}")
        private val QCODE = Regex("[a-z0-9_]{1,24}")
        const val MAX_FILE = 4L shl 30

        fun safeName(n: String) = FILE_NAME.matches(n) && n.split('/').none { it == ".." || it == "." }

        fun parse(text: String): PhonePackage {
            val o = try { JSONObject(text) } catch (e: Exception) { throw BadPack(tr(R.string.pack_unreadable)) }
            val schema = o.optInt("schema")
            if (schema != SCHEMA) throw BadPack(tr(R.string.pack_format, schema, SCHEMA))
            val id = o.optString("id")
            if (!ID.matches(id)) throw BadPack(tr(R.string.pack_bad, "id"))
            val w = o.optInt("width")
            val h = o.optInt("height")
            if (w !in 32..2048 || h !in 32..2048) throw BadPack(tr(R.string.pack_bad, "${w}x$h"))
            val a = o.optJSONArray("args") ?: throw BadPack(tr(R.string.pack_bad, "args"))
            val args = (0 until a.length()).map { a.getString(it) }
            checkArgs(args)?.let { throw BadPack(it) }
            val k = o.optJSONObject("keys") ?: JSONObject()
            val keys = LinkedHashMap<String, String>()
            for (n in k.keys()) k.getString(n).let { if (QCODE.matches(it)) keys[n] = it }
            val fa = o.optJSONArray("files") ?: throw BadPack(tr(R.string.pack_bad, "files"))
            val files = (0 until fa.length()).map { fa.getJSONObject(it) }.map { PackageFile(it.getString("name"), it.getLong("size"), it.optString("sha256")) }
            for (f in files) {
                if (!safeName(f.name) || f.name == INFO) throw BadPack(tr(R.string.pack_bad, f.name))
                if (f.size !in 0..MAX_FILE) throw BadPack(tr(R.string.pack_bad, "${f.name}: ${f.size}"))
            }
            val da = o.optJSONArray("drives")
            val drives = (0 until (da?.length() ?: 0)).map { da!!.getJSONObject(it) }.map {
                val d = Drive(it.getString("file"), it.optString("from").ifEmpty { null }, it.optLong("size_mb", 64))
                if (!safeName(d.file) || '/' in d.file || (d.from != null && files.none { f -> f.name == d.from }) || d.sizeMb !in 1..32768)
                    throw BadPack(tr(R.string.pack_bad, d.file))
                d
            }
            val name = o.optString("name", id)
            val sa = o.optJSONArray("firmware")
            return PhonePackage(id, name, w, h, args, keys, drives, files, line(o.optString("title")).ifEmpty { name }, line(o.optString("rom_version")),
                (0 until (sa?.length() ?: 0)).mapNotNull { sa!!.optJSONObject(it)?.optString("name") }.map { line(it) }.filter { it.isNotEmpty() })
        }

        /** a package's own words, for one line on the screen */
        fun line(s: String) = s.filter { !it.isISOControl() }.trim().take(80)

        /** null, or what is wrong with a package's QEMU arguments */
        fun checkArgs(args: List<String>): String? {
            if (args.isEmpty() || args.size % 2 != 0) return tr(R.string.pack_bad, "args")
            for (i in args.indices step 2) {
                val opt = args[i]
                val v = args[i + 1]
                if (opt !in OPTIONS) return tr(R.string.pack_forbidden, opt)
                if (!pathsInside(v)) return tr(R.string.pack_outside, opt)
                if (opt == "-global" && !Regex("syborg-[a-z]+\\.[a-z0-9-]+=.*", RegexOption.DOT_MATCHES_ALL).matches(v)) return tr(R.string.pack_forbidden, v)
                if (opt == "-M") for (p in v.split(',').drop(1))
                    if (p.substringBefore('=') !in MACHINE_OPTIONS) return tr(R.string.pack_forbidden, p)
                if (opt in setOf("-kernel", "-dtb", "-bios") && !v.startsWith("@BUNDLE@/")) return tr(R.string.pack_outside, opt)
            }
            return null
        }

        /** every path in the value starts at @BUNDLE@ or @DATA@ and stays there */
        private fun pathsInside(v: String): Boolean {
            if (".." in v || '\\' in v || '\n' in v) return false
            val rest = v.replace(Regex("@(BUNDLE|DATA)@(/[A-Za-z0-9_.-]+)+"), "")
            if ("@BUNDLE" in rest || "@DATA" in rest) return false
            // a '/' that is left must not begin a path (the profiles have values such as 48000/2/24)
            return !Regex("(^|[=,;:])\\s*/").containsMatchIn(rest)
        }
    }
}

/** the installed packages: <files>/phones/<id>/ (read only) and <files>/data/<id>/ (drives, save states, log) */
class PhoneStore(val root: File) {
    fun bundleDir(id: String) = File(root, "phones/$id")
    fun dataDir(id: String) = File(root, "data/$id")

    fun installed(id: String): PhonePackage? = try {
        File(bundleDir(id), PhonePackage.INFO).takeIf { it.exists() }?.let { PhonePackage.parse(it.readText()) }
    } catch (e: Exception) { null }

    fun isInstalled(id: String) = File(bundleDir(id), PhonePackage.INFO).exists()

    /** install a package; the old version stays in place until the new one is complete */
    fun install(input: InputStream, known: (String) -> Boolean, progress: (Int) -> Unit = {}): PhonePackage {
        val z = ZipInputStream(input.buffered(1 shl 16))
        val first = z.nextEntry ?: throw BadPack(tr(R.string.pack_not))
        if (first.name != PhonePackage.INFO) throw BadPack(tr(R.string.pack_not))
        val text = String(readLimited(z, 4L shl 20), Charsets.UTF_8)
        val p = PhonePackage.parse(text)
        if (!known(p.id)) throw BadPack(tr(R.string.pack_unknown_phone, p.id))
        val tmp = File(root, "phones/${p.id}.new")
        tmp.deleteRecursively()
        if (!tmp.mkdirs()) throw IOException(tr(R.string.err_storage))
        try {
            val want = p.files.associateBy { it.name }.toMutableMap()
            val total = p.files.sumOf { it.size }.coerceAtLeast(1)
            var done = 0L
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                val f = want.remove(e.name) ?: throw BadPack(tr(R.string.pack_extra, e.name))
                val out = File(tmp, f.name)
                out.parentFile?.mkdirs()
                val sha = MessageDigest.getInstance("SHA-256")
                var n = 0L
                out.outputStream().use { o ->
                    val b = ByteArray(1 shl 16)
                    while (true) {
                        val k = z.read(b)
                        if (k < 0) break
                        n += k
                        if (n > f.size) throw BadPack(tr(R.string.pack_damaged, f.name))
                        sha.update(b, 0, k)
                        o.write(b, 0, k)
                        done += k
                        progress((done * 100 / total).toInt())
                    }
                }
                if (n != f.size || sha.digest().joinToString("") { "%02x".format(it) } != f.sha256)
                    throw BadPack(tr(R.string.pack_damaged, f.name))
            }
            if (want.isNotEmpty()) throw BadPack(tr(R.string.pack_damaged, want.keys.first()))
            File(tmp, PhonePackage.INFO).writeText(text)
            val dst = bundleDir(p.id)
            dst.deleteRecursively()
            if (!tmp.renameTo(dst)) throw IOException(tr(R.string.err_storage))
        } finally { tmp.deleteRecursively() }
        return p
    }

    /** an installed package as a .symphone file again: the description first, then the files it lists */
    fun export(id: String, out: OutputStream, progress: (Int) -> Unit = {}) {
        val p = installed(id) ?: throw BadPack(tr(R.string.pack_unreadable))
        val total = p.files.sumOf { it.size }.coerceAtLeast(1)
        var done = 0L
        ZipOutputStream(out.buffered(1 shl 16)).use { z ->
            z.putNextEntry(ZipEntry(PhonePackage.INFO))
            z.write(File(bundleDir(id), PhonePackage.INFO).readBytes())
            z.closeEntry()
            for (f in p.files) {
                z.putNextEntry(ZipEntry(f.name))
                each(File(bundleDir(id), f.name), f) { b, k -> z.write(b, 0, k); done += k; progress((done * 100 / total).toInt()) }
                z.closeEntry()
            }
        }
    }

    /** reads every file of the package again; the first one that is no longer as it was added throws BadPack */
    fun verify(id: String, progress: (Int) -> Unit = {}) {
        val p = installed(id) ?: throw BadPack(tr(R.string.pack_unreadable))
        val total = p.files.sumOf { it.size }.coerceAtLeast(1)
        var done = 0L
        for (f in p.files) each(File(bundleDir(id), f.name), f) { _, k -> done += k; progress((done * 100 / total).toInt()) }
    }

    private inline fun each(file: File, f: PackageFile, use: (ByteArray, Int) -> Unit) {
        if (file.length() != f.size) throw BadPack(tr(R.string.pack_damaged, f.name))
        val sha = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { i ->
            val b = ByteArray(1 shl 16)
            while (true) { val k = i.read(b); if (k < 0) break; sha.update(b, 0, k); use(b, k) }
        }
        if (sha.digest().joinToString("") { "%02x".format(it) } != f.sha256) throw BadPack(tr(R.string.pack_damaged, f.name))
    }

    private fun readLimited(i: InputStream, max: Long): ByteArray {
        val o = java.io.ByteArrayOutputStream()
        val b = ByteArray(1 shl 14)
        while (true) {
            val k = i.read(b)
            if (k < 0) return o.toByteArray()
            o.write(b, 0, k)
            if (o.size() > max) throw BadPack(tr(R.string.pack_unreadable))
        }
    }

    /** the phone's own drives, made once: a copy of the package's image or a blank (sparse) one the phone formats */
    fun prepareDrives(p: PhonePackage): File {
        val d = dataDir(p.id)
        if (!d.isDirectory && !d.mkdirs()) throw IOException(tr(R.string.err_storage))
        for (v in p.drives) {
            val f = File(d, v.file)
            if (f.exists()) continue
            val t = File(d, v.file + ".new")
            if (v.from != null) Sparse.copy(File(bundleDir(p.id), v.from), t)
            else RandomAccessFile(t, "rw").use { it.setLength(v.sizeMb shl 20) }
            if (!t.renameTo(f)) throw IOException(tr(R.string.err_storage))
        }
        return d
    }

    /** a phone as new: its drives and save states go, the package stays */
    fun erase(id: String) = dataDir(id).deleteRecursively()
    fun remove(id: String) { bundleDir(id).deleteRecursively(); erase(id) }

    fun usedBytes(id: String): Long = listOf(bundleDir(id), dataDir(id)).sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { Sparse.stored(it) } }
}

/** drive images are mostly empty: zero blocks are not written, so the copy stays small */
object Sparse {
    private const val BLOCK = 1 shl 16
    private val ZERO = ByteArray(BLOCK)
    /** the blocks a file really takes (the app replaces it with Android's stat; plain length in unit tests) */
    var stored: (File) -> Long = { it.length() }

    fun copy(src: File, dst: File) {
        dst.delete()
        RandomAccessFile(src, "r").use { i ->
            RandomAccessFile(dst, "rw").use { o ->
                val size = i.length()
                o.setLength(size)
                val b = ByteArray(BLOCK)
                var pos = 0L
                while (pos < size) {
                    val n = i.read(b, 0, minOf(BLOCK.toLong(), size - pos).toInt())
                    if (n <= 0) throw IOException(tr(R.string.err_read, src.name))
                    if (!isZero(b, n)) { o.seek(pos); o.write(b, 0, n) }
                    pos += n
                }
                o.fd.sync()
            }
        }
    }

    private fun isZero(b: ByteArray, n: Int): Boolean =
        if (n == BLOCK) b.contentEquals(ZERO) else (0 until n).all { b[it] == 0.toByte() }

}

/** the whole QEMU command line: the package's machine, then the host side, which is always the app's */
object QemuArgs {
    data class Host(val bundle: String, val data: String, val qmpSocket: String, val sound: Boolean = true,
                    val codeCacheMb: Int = 256, val restore: String? = null)

    fun build(p: PhonePackage, m: PhoneModel, h: Host): List<String> {
        val a = p.args.map { it.replace("@BUNDLE@", h.bundle).replace("@DATA@", h.data) }.toMutableList()
        a += listOf("-display", "none", "-monitor", "none", "-serial", "file:${h.data}/serial.log",
            "-qmp", "unix:${h.qmpSocket},server=on,wait=off", "-accel", "tcg,tb-size=${h.codeCacheMb}", "-nic", "none")
        if (m.core == Core.SYBORG) {
            p.drives.forEachIndexed { i, d -> a += listOf("-drive", "if=mtd,index=$i,format=raw,file=${h.data}/${d.file}") }
            a += listOf("-global", "syborg-rtc.offset-file=${h.data}/rtc-offset")
            // a phone that draws on the GPU presents straight into the window; the others are a frame buffer
            if (m.gl) a += listOf("-global", "syborg-gl.backend=host", "-global", "syborg-gl.thread=on",
                "-global", "syborg-gl.present=window", "-global", "syborg-gl.msaa=0")
            else a += listOf("-global", "syborg-gl.backend=off")
            if (m.sound) a += listOf("-audiodev", if (h.sound) "aaudio,id=snd0" else "none,id=snd0", "-machine", "audiodev=snd0")
            if (m.saveStates) a += listOf("-global", "migration.store-global-state=off")
            h.restore?.let { a += listOf("-incoming", "file:$it") }
        }
        return a
    }
}
