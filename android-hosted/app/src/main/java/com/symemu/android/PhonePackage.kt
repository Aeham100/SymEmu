// PhonePackage.kt: a phone package (.symphone, made by tools/symemu/pack.py) for the QEMU engine: reading phone.json,
// installing the zip, and the QEMU command line. A package comes from outside, so nothing in it is trusted: file names stay
// below the package directory, files must match their SHA-256, and its QEMU options are the ones in OPTIONS only (no
// devices, sockets, network, or files elsewhere). Pure Kotlin (unit-tested).
package com.symemu.android

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class PackageFile(val name: String, val size: Long, val sha256: String)
data class Drive(val file: String, val from: String?, val sizeMb: Long)

class PhonePackage(
    val id: String, val name: String, val width: Int, val height: Int,
    val args: List<String>, val keys: Map<String, String>, val drives: List<Drive>, val files: List<PackageFile>,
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
            val o = try { JSONObject(text) } catch (e: Exception) { throw BadPack("its phone.json cannot be read (${e.message})") }
            val schema = o.optInt("schema")
            if (schema != SCHEMA) throw BadPack("it has format $schema and this SymEmu reads format $SCHEMA. Update the app or make the package again")
            val id = o.optString("id")
            if (!ID.matches(id)) throw BadPack("it has no valid phone id")
            val w = o.optInt("width")
            val h = o.optInt("height")
            if (w !in 32..2048 || h !in 32..2048) throw BadPack("its screen size ${w}x$h is not possible")
            val a = o.optJSONArray("args") ?: throw BadPack("it has no machine description")
            val args = (0 until a.length()).map { a.getString(it) }
            checkArgs(args)?.let { throw BadPack(it) }
            val k = o.optJSONObject("keys") ?: JSONObject()
            val keys = LinkedHashMap<String, String>()
            for (n in k.keys()) k.getString(n).let { if (QCODE.matches(it)) keys[n] = it }
            val fa = o.optJSONArray("files") ?: throw BadPack("it lists no files")
            val files = (0 until fa.length()).map { fa.getJSONObject(it) }.map { PackageFile(it.getString("name"), it.getLong("size"), it.optString("sha256")) }
            for (f in files) {
                if (!safeName(f.name) || f.name == INFO) throw BadPack("it has a file with a bad name: ${f.name}")
                if (f.size !in 0..MAX_FILE) throw BadPack("${f.name} has a bad size")
            }
            val da = o.optJSONArray("drives")
            val drives = (0 until (da?.length() ?: 0)).map { da!!.getJSONObject(it) }.map {
                val d = Drive(it.getString("file"), it.optString("from").ifEmpty { null }, it.optLong("size_mb", 64))
                if (!safeName(d.file) || '/' in d.file || (d.from != null && files.none { f -> f.name == d.from }) || d.sizeMb !in 1..32768)
                    throw BadPack("it describes a drive that cannot be made: ${d.file}")
                d
            }
            return PhonePackage(id, o.optString("name", id), w, h, args, keys, drives, files)
        }

        /** null, or what is wrong with a package's QEMU arguments */
        fun checkArgs(args: List<String>): String? {
            if (args.isEmpty() || args.size % 2 != 0) return "its machine description is not complete"
            for (i in args.indices step 2) {
                val opt = args[i]
                val v = args[i + 1]
                if (opt !in OPTIONS) return "it asks for something a phone package may not do ($opt)"
                if (!pathsInside(v)) return "it names a file outside the package ($opt)"
                if (opt == "-global" && !Regex("syborg-[a-z]+\\.[a-z0-9-]+=.*", RegexOption.DOT_MATCHES_ALL).matches(v)) return "it asks for something a phone package may not do ($v)"
                if (opt == "-M") for (p in v.split(',').drop(1))
                    if (p.substringBefore('=') !in MACHINE_OPTIONS) return "it asks for something a phone package may not do ($p)"
                if (opt in setOf("-kernel", "-dtb", "-bios") && !v.startsWith("@BUNDLE@/")) return "it names a file outside the package ($opt)"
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
        val first = z.nextEntry ?: throw BadPack("it is not a phone package")
        if (first.name != PhonePackage.INFO) throw BadPack("it is not a phone package (no ${PhonePackage.INFO})")
        val text = String(readLimited(z, 4L shl 20), Charsets.UTF_8)
        val p = PhonePackage.parse(text)
        if (!known(p.id)) throw BadPack("this SymEmu does not know the phone \"${p.id}\"")
        val tmp = File(root, "phones/${p.id}.new")
        tmp.deleteRecursively()
        if (!tmp.mkdirs()) throw IOException("no storage for the package")
        try {
            val want = p.files.associateBy { it.name }.toMutableMap()
            val total = p.files.sumOf { it.size }.coerceAtLeast(1)
            var done = 0L
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                val f = want.remove(e.name) ?: throw BadPack("it has a file it does not list: ${e.name}")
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
                        if (n > f.size) throw BadPack("${f.name} is larger than listed")
                        sha.update(b, 0, k)
                        o.write(b, 0, k)
                        done += k
                        progress((done * 100 / total).toInt())
                    }
                }
                if (n != f.size || sha.digest().joinToString("") { "%02x".format(it) } != f.sha256)
                    throw BadPack("${f.name} is damaged. Copy the package again")
            }
            if (want.isNotEmpty()) throw BadPack("${want.keys.first()} is missing from it. Copy the package again")
            File(tmp, PhonePackage.INFO).writeText(text)
            val dst = bundleDir(p.id)
            dst.deleteRecursively()
            if (!tmp.renameTo(dst)) throw IOException("the package could not be moved into place")
        } finally { tmp.deleteRecursively() }
        return p
    }

    private fun readLimited(i: InputStream, max: Long): ByteArray {
        val o = java.io.ByteArrayOutputStream()
        val b = ByteArray(1 shl 14)
        while (true) {
            val k = i.read(b)
            if (k < 0) return o.toByteArray()
            o.write(b, 0, k)
            if (o.size() > max) throw BadPack("its phone.json is too large")
        }
    }

    /** the phone's own drives, made once: a copy of the package's image or a blank (sparse) one the phone formats */
    fun prepareDrives(p: PhonePackage): File {
        val d = dataDir(p.id)
        if (!d.isDirectory && !d.mkdirs()) throw IOException("no storage for the phone")
        for (v in p.drives) {
            val f = File(d, v.file)
            if (f.exists()) continue
            val t = File(d, v.file + ".new")
            if (v.from != null) Sparse.copy(File(bundleDir(p.id), v.from), t)
            else RandomAccessFile(t, "rw").use { it.setLength(v.sizeMb shl 20) }
            if (!t.renameTo(f)) throw IOException("the drive ${v.file} could not be made")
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
                    if (n <= 0) throw IOException("${src.name} ended early")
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
