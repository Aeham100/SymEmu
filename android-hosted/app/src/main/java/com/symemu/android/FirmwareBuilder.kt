// FirmwareBuilder.kt: makes a phone package (.symphone) out of the phone maker's own flash files, on the Android device: the work of
// qembian's extractors and tools/symemu/pack.py for the EKA1 phones, whose firmware needs no other change. (The later phones need a
// kernel built for them on a PC, so their files are recognised and refused.) The phones, their files and the QEMU machines come from
// assets/builder/builder.json, written by pack.py from the emulator's own tables. The builder adds no firmware of its own.
// Pure Kotlin (unit-tested against the Python extractors: tests/symemu_builder_test.py).
package com.symemu.android

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** the parts of a firmware: each has its own id, in builder.json, in a project and in a package. The other ids are in Need.label */
object Role { const val SYSTEM = "system_image"; const val CONTENT = "language_content_image"
    /** what beta 1.5 wrote into its projects */
    val OLD = mapOf("core" to SYSTEM, "ppm" to CONTENT) }

/** one file a phone needs: name = the file the emulated board was written against (* = any letters), sha256 its known sum */
data class Need(val role: String, val name: String, val optional: Boolean, val sha256: String?) {
    val label: String get() = tr(when (role) { Role.SYSTEM -> R.string.role_core; Role.CONTENT -> R.string.role_ppm; "variant" -> R.string.role_variant
        "user" -> R.string.role_user; "rolf" -> R.string.role_rolf; "lng" -> R.string.role_lng; else -> R.string.role_fat })
    fun named(n: String) = if ('*' !in name) n.equals(name, true) else name.split('*', limit = 2).let { (a, z) -> n.length >= a.length + z.length && n.startsWith(a, true) && n.endsWith(z, true) }
    /** the same firmware by its number, another part or language of it: NHL83041.726 and NHL83041.727 */
    fun related(n: String) = name.substringBefore('.').let { it.length >= 5 && it.equals(n.substringBefore('.'), true) }
}

/** how a file fits a place: not at all, by its content only, by its ROM's size, by its firmware's number, by its name */
enum class Fit(val points: Int) { NO(0), KIND(1), SIZE(3), NUMBER(5), NAME(10) }

class Recipe(o: JSONObject) {
    val id: String = o.getString("id")
    val machine: String = o.getString("machine")
    val width = o.getInt("width")
    val height = o.getInt("height")
    val family: String = o.getString("family")
    val kernel = o.getString("kernel").toLong(16)
    val romSize = o.optInt("rom")
    val userStart = o.optInt("user")
    val radio: String? = o.optString("isi").ifEmpty { null }
    val keys: JSONObject = o.getJSONObject("keys")
    val needs: List<Need> = o.getJSONArray("files").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map {
        Need(it.getString("role"), it.getString("name"), it.optBoolean("optional"), it.optString("sha256").ifEmpty { null }) } }
    /** role -> record number -> what it must be: the records a Series 80/90 board reads */
    val keep: Map<String, Map<Int, String>> = o.optJSONObject("keep")?.let { k -> k.keys().asSequence().associateWith { r ->
        k.getJSONObject(r).let { m -> m.keys().asSequence().associate { it.toInt() to m.getString(it) } } } } ?: emptyMap()

    fun accepts(role: String, k: Flash) = when (family) {
        "dct4" -> k == if (role == Role.SYSTEM) Flash.DCT4_CORE else Flash.DCT4_PPM
        "bb5" -> k == if (role == Role.SYSTEM) Flash.BB5_CORE else Flash.BB5_VARIANT
        "a2" -> k == Flash.SERIES80
        "linda" -> k == Flash.LINDA
        "linda5" -> if (role == Role.SYSTEM) k == Flash.LINDA else k == Flash.LINDA || k == Flash.DCT4_PPM
        else -> k == when (role) { Role.SYSTEM -> Flash.SE_ROM; "rolf" -> Flash.SE_ROLF; "lng" -> Flash.SE_DATA; else -> Flash.SE_FAT }
    }

    /** the content decides whether a file can take a place at all; its name only which of several is the better one */
    fun fit(w: Need, f: SourceFile): Fit = when {
        !accepts(w.role, f.kind) -> Fit.NO
        w.named(f.name) -> Fit.NAME
        w.related(f.name) -> Fit.NUMBER
        romSize != 0 && f.rom == romSize -> Fit.SIZE
        else -> Fit.KIND
    }

    companion object {
        fun all(json: String): List<Recipe> = JSONObject(json).getJSONArray("phones").let { a -> (0 until a.length()).map { Recipe(a.getJSONObject(it)) } }

        private fun points(all: List<Recipe>, files: List<SourceFile>) = all.map { r -> r to files.sumOf { f -> r.needs.maxOf { r.fit(it, f).points }.toInt() } }
            .filter { it.second > 0 }.sortedByDescending { it.second }

        /** the phones these files can be for, the best match first */
        fun match(all: List<Recipe>, files: List<SourceFile>): List<Recipe> = points(all, files).map { it.first }

        /** the phone the files are for, when they say it: several phones may fit equally well */
        fun only(all: List<Recipe>, files: List<SourceFile>): Recipe? = points(all, files).let { l -> l.firstOrNull()?.takeIf { l.size == 1 || it.second > l[1].second }?.first }

        /** the phone a file is made for by its name, when that is another one than r */
        fun owner(all: List<Recipe>, r: Recipe, name: String): String? =
            if (r.needs.any { it.named(name) || it.related(name) }) null else all.find { o -> o.needs.any { it.named(name) || it.related(name) } }?.let { Phones.find(it.id)?.name }

        /** a file for every free place, the best fit first; a file has one place at most, whatever the order they came in */
        fun roles(r: Recipe, files: List<SourceFile>, taken: Map<String, String> = emptyMap(), closed: Set<String> = emptySet()): Map<String, String> {
            val out = LinkedHashMap(taken)
            for (level in Fit.entries.drop(1).reversed()) for (w in r.needs) if (w.role !in out && w.role !in closed)
                files.firstOrNull { it.stored !in out.values && r.fit(w, it) == level }?.let { out[w.role] = it.stored }
            return out
        }
    }
}

data class Finding(val level: Level, val title: String, val detail: String)

/** what the user chose for the package beside its files */
data class Choices(val title: String = "", val clock: String = LOCAL, val radio: Boolean = true, val trim: Boolean = true, val small: Boolean = true) {
    companion object { const val LOCAL = "localtime"; const val UTC = "utc"; val DATE = Regex("(19[89]\\d|20\\d\\d)-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])") }
    val rtc get() = "base=" + if (DATE.matches(clock)) "${clock}T12:00:00" else if (clock == UTC) UTC else LOCAL
}

class Input(val role: String, val name: String, val file: File, val kind: Flash, val sha256: String)
class Stopped : Exception()

object Bb5 {
    private const val STREAM = 0x3D0         // the first bytes of the partition are copied, a raw deflate stream follows
    private const val SKIP = 0x30            // which begins with zeros up to the ROM

    /** the partition as in the flash: its 0x400-byte record, then the data */
    private fun head(b: Blob, p: Fiasco.Part): Blob = b.slice(p.head, p.headSize)

    fun isEka1(b: Blob, p: Fiasco.Part): Boolean = try {
        if (head(b, p).be(0, 4) != 0xA3959780) false
        else {
            val lo = p.lo
            val first = p.chunks.filter { it.to == lo }.maxByOrNull { it.size }!!
            val z = Inflater(true)
            z.setInput(head(b, p).bytes(STREAM, 0x400 - STREAM) + b.bytes(first.at, minOf(first.size, 1 shl 16)))
            val out = ByteArray(SKIP + 0x100)
            var n = 0
            while (n < out.size) { val k = z.inflate(out, n, out.size - n); if (k == 0 && (z.finished() || z.needsInput())) break; n += k }
            z.end()
            n == out.size && RomHeader.read(Blob.of(out).slice(SKIP)) != null
        }
    } catch (e: Exception) { false }

    /** the ROM (padded to its size) into `out`; the plain file system behind it, or null */
    fun unpack(b: Blob, p: Fiasco.Part, tmp: File, out: File, tick: (Long, Long) -> Unit): Blob? {
        assemble(b, p, tmp, head(b, p))
        val part = Blob.map(tmp)
        val z = Inflater(true)
        val end: Int
        try {
            RandomAccessFile(out, "rw").use { o ->
                o.setLength(0)
                val i = ByteArray(1 shl 16); val u = ByteArray(1 shl 16)
                var at = STREAM; var skip = SKIP; var done = 0L
                while (!z.finished()) {
                    if (z.needsInput()) {
                        val n = minOf(i.size, part.size - at)
                        if (n <= 0) throw BadPack(tr(R.string.flash_bad_stream))
                        part.read(at, i, 0, n); z.setInput(i, 0, n); at += n
                        tick(at.toLong(), part.size.toLong())
                    }
                    var n = try { z.inflate(u) } catch (e: java.util.zip.DataFormatException) { throw BadPack(tr(R.string.flash_bad_stream)) }
                    if (n == 0 && z.needsDictionary()) throw BadPack(tr(R.string.flash_bad_stream))
                    val s = minOf(skip, n)
                    for (k in 0 until s) if (u[k].toInt() != 0) throw BadPack(tr(R.string.flash_bad_stream))
                    skip -= s; n -= s
                    o.write(u, s, n)
                    done += n
                    if (done > 0x8000000) throw BadPack(tr(R.string.flash_bad_stream))
                }
                end = STREAM + z.bytesRead.toInt()
                val h = Blob.map(out).let { RomHeader.read(it) } ?: throw BadPack(tr(R.string.flash_no_rom))
                if (done > h.size) throw BadPack(tr(R.string.flash_bad_stream))
                o.setLength(h.size.toLong())
            }
        } finally { z.end() }
        var at = (end + 0xFFFF) and 0xFFFF.inv()
        while (at + 0x30 <= part.size) {
            if (part.has(at, "ROFS")) { val n = part.len(at + 0x24, 4, true); return if (at + n <= part.size) part.slice(at, n) else null }
            if (!part.allAre(at, minOf(0x10000, part.size - at), 0xFF)) return null
            at += 0x10000
        }
        return null
    }

    /** a partition's chunks at their places, 0xFF between them */
    fun assemble(b: Blob, p: Fiasco.Part, to: File, before: Blob? = null) {
        val lo = p.lo; val n = p.hi - lo
        if (n > 0x10000000) throw BadPack(tr(R.string.flash_too_large))
        RandomAccessFile(to, "rw").use { o ->
            o.setLength(0)
            before?.pieces { a, k -> o.write(a, 0, k) }
            val base = o.filePointer
            val ff = ByteArray(1 shl 16) { -1 }
            var left = n
            while (left > 0) { val k = minOf(left, ff.size.toLong()).toInt(); o.write(ff, 0, k); left -= k }
            for (c in p.chunks) { o.seek(base + c.to - lo); b.slice(c.at, c.size).pieces { a, k -> o.write(a, 0, k) } }
        }
    }

    // ---- the NAND chip: 4096 blocks of 32 pages of 512 + 16 bytes, with the controller's error-correcting codes

    private const val PAGE = 512
    private const val PAGES = 4096 * 32
    private const val ROFS_AT = 0x100000
    private const val USER_END = (4096 - 0x4C) * PAGE * 32
    private const val WINDOW = 0x1000L

    private fun ecc(b: Int, i: Int): Int {
        var r = 0
        for (bit in 0..7) if (b shr bit and 1 != 0) { val a = i * 8 + bit; for (k in 0..11) r = r xor (1 shl if (a shr k and 1 != 0) k else k + 16) }
        return r
    }
    private val ECC_BYTE = IntArray(256) { ecc(it, 0) and 0x00070007 }
    private val ECC_AT = IntArray(PAGE) { i -> var r = 0; for (k in 3..11) r = r or (1 shl if (i shr (k - 3) and 1 != 0) k else k + 16); r }
    private val ODD = BooleanArray(256) { Integer.bitCount(it) and 1 == 1 }
    fun pageEcc(d: ByteArray, at: Int): Int { var r = 0; for (i in 0 until PAGE) { val v = d[at + i].toInt() and 0xFF; r = r xor ECC_BYTE[v]; if (ODD[v]) r = r xor ECC_AT[i] }; return r }
    private fun pack(r: Int, d: ByteArray, at: Int, n: Int) { val v = intArrayOf(r, r shr 16, (r shr 8 and 0x0F) or (r shr 20 and 0xF0)); for (k in 0 until n) d[at + k] = v[k].toByte() }

    private class FileEntry(val at: Int, val key: String, val size: Long, val address: Long)
    private fun entries(b: Blob): List<FileEntry> {
        val base = b.le32(8) - 0x30
        val p0 = b.le32(0x10) - base; val end = p0 + b.le32(0x14)
        val out = ArrayList<FileEntry>()
        if (p0 < 0x30 || end < p0 || end > b.size) return out
        var p = p0.toInt()
        while (p + 2 <= end) {
            val n = b.le(p, 2).toInt()
            if (n < 0x1E || p + n > end) { p = (p + 4) and 3.inv(); continue }
            val size = b.le32(p + 0x14)
            val name = String(b.bytes(p + 0x1E, 2 * b.u8(p + 0x1D)), Charsets.UTF_16LE)
            out += FileEntry(p, name + "|" + size + "|" + b.bytes(p + 2, 16).joinToString(""), size, b.le32(p + 0x18))
            p = (p + n + 3) and 3.inv()
        }
        return out
    }

    /** a variant made for a slightly different core (Nokia 6680): its pointers into the core move to the core's own files */
    fun rebase(rofs: Blob, rofx: File): Int {
        val x = Blob.map(rofx)
        if (!rofs.has(0, "ROFS") || !x.has(0, "ROFx")) return 0
        val core = entries(rofs).groupBy({ it.key }, { it.address })
        val moves = ArrayList<Pair<Int, Long>>()
        for (e in entries(x)) {
            if (e.address >= rofs.le32(0x2C) || e.size == 0L) continue
            val c = core[e.key] ?: emptyList()
            if (e.address in c) continue
            moves += e.at + 0x18 to (c.filter { it - e.address in 1..WINDOW }.minOrNull() ?: throw BadPack(tr(R.string.build_other_variant)))
        }
        if (moves.isNotEmpty()) RandomAccessFile(rofx, "rw").use { o ->
            for ((at, a) in moves) { o.seek(at.toLong()); o.write(ByteArray(4) { (a shr (8 * it)).toByte() }) }
        }
        return moves.size
    }

    fun nand(rofs: Blob, rofx: Blob?, userStart: Int, out: OutputStream, tick: (Long, Long) -> Unit) {
        val parts = ArrayList<Pair<Int, Blob>>()
        parts += ROFS_AT to rofs
        var end = ROFS_AT.toLong() + rofs.size
        if (rofx != null) {
            val max = if (rofs.size >= 0x30 && rofs.has(0, "ROFS")) rofs.le32(0x2C) else 0
            if (max < rofs.size || max > userStart) throw BadPack(tr(R.string.build_other_variant))
            parts += ROFS_AT + max.toInt() to rofx
            end = ROFS_AT + max + rofx.size
        }
        if (end > userStart) throw BadPack(tr(R.string.build_too_big))
        val toc = ByteArray(2 * PAGE) { -1 }
        listOf(Triple("SOS-ROFS", ROFS_AT, end.toInt() - ROFS_AT), Triple("SOS-USER", userStart, USER_END - userStart)).forEachIndexed { i, (n, a, s) ->
            toc.fill(0, i * 32, i * 32 + 32)
            for (k in 0..3) { toc[i * 32 + k] = (a shr (8 * k)).toByte(); toc[i * 32 + 4 + k] = (s shr (8 * k)).toByte() }
            n.toByteArray().copyInto(toc, i * 32 + 20)
        }
        parts.add(0, 0x100 * PAGE to Blob.of(toc))
        val blank = ByteArray(PAGE + 16) { -1 }
        val page = ByteArray(PAGE + 16)
        for (pg in 0 until PAGES) {
            val o = pg * PAGE
            page.fill(-1)
            var used = false
            for ((at, d) in parts) {
                val a = maxOf(o, at); val e = minOf(o + PAGE, at + d.size)
                if (a < e) { d.read(a - at, page, a - o, e - a); used = true }
            }
            if (used && (0 until PAGE).any { page[it].toInt() != -1 }) {
                pack(pageEcc(page, 0), page, PAGE + 6, 3)
                pack(ecc(0xFF, 0) xor ecc(0xFF, 1) xor ecc(0xFF, 2), page, PAGE + 9, 2)
                out.write(page)
            } else out.write(blank)
            if (pg and 0xFFF == 0) tick(pg.toLong(), PAGES.toLong())
        }
    }
}

/** the 9500's and 7710's records: raw images, or packed ones behind a small header */
class Series80(val b: Blob) {
    class Item(val index: Int, val offset: Int, val data: Blob, val tag: String?, val packed: Boolean, val size: Int, val body: Int) {
        val raw get() = "r%02d-%07x.bin".format(Locale.ROOT, index, offset)
        val image get() = "r%02d-%s.img".format(Locale.ROOT, index, tag!!.map { if (it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z') it else '_' }.joinToString(""))
        /** whether this is the record a board looks for: part of its tag, or a kind of file system */
        fun isA(what: String) = when (what) { "ROFS", "ROFx" -> tag == null && data.has(0, what); "FAT" -> tag == null && data.has(3, "EPOC"); else -> tag != null && what in image }
    }
    val items: List<Item> = Phoenix(b).records.mapIndexed { i, r ->
        if (r.kind != 0x28) throw BadPack(tr(R.string.flash_bad_record, "0x%02x".format(Locale.ROOT, r.kind), "0x%x".format(Locale.ROOT, r.head)))
        val d = b.slice(r.at, r.size)
        if (d.size < 40 || d.le32(0) != 0x99123456L) Item(i, r.head, d, null, false, d.size, 0)
        else {
            var z = 36
            while (d.u8(z) != 0) if (++z > 36 + 64) throw BadPack(tr(R.string.flash_bad_stream))       // it becomes a file's name
            val how = d.le32(16)
            if (how > 1) throw BadPack(tr(R.string.flash_bad_stream))
            Item(i, r.head, d, String(d.bytes(36, z - 36), Charsets.ISO_8859_1), how == 1L, d.len(12, 4, true), maxOf(z + 1, 56))
        }
    }

    fun unpack(t: Item, o: OutputStream) {
        if (!t.packed) { t.data.slice(t.body, t.size).pieces { a, n -> o.write(a, 0, n) }; return }
        val z = Inflater(true)
        try {
            val u = ByteArray(1 shl 16)
            var done = 0L
            t.data.slice(t.body).pieces { a, n ->
                z.setInput(a, 0, n)
                while (!z.finished() && !z.needsInput()) {
                    val k = try { z.inflate(u) } catch (e: java.util.zip.DataFormatException) { throw BadPack(tr(R.string.flash_bad_stream)) }
                    if (k == 0 && z.needsDictionary()) throw BadPack(tr(R.string.flash_bad_stream))
                    done += k
                    if (done > t.size) throw BadPack(tr(R.string.flash_bad_stream))
                    o.write(u, 0, k)
                }
            }
            if (!z.finished() || done != t.size.toLong()) throw BadPack(tr(R.string.flash_bad_stream))
        } finally { z.end() }
    }
}

/** the Nokia 9210 and 9210i: two chips side by side, 8 bits each */
object Linda {
    private const val DEV8 = 0x24DE00L

    private fun lane(b: Blob, r: Rec, odd: Int, img: ByteArray, at: Long, limit: Int) {
        val n = r.size / 2
        if (at < 0 || at + n > limit) throw BadPack(tr(R.string.build_does_not_fit, "0x%x".format(Locale.ROOT, r.address)))
        val d = b.bytes(r.at, r.size)
        for (i in 0 until n) img[at.toInt() + i] = d[2 * i + odd]
    }
    private fun plain(b: Blob, r: Rec, img: ByteArray, at: Long) {
        if (at < 0 || at + r.size > img.size) throw BadPack(tr(R.string.build_does_not_fit, "0x%x".format(Locale.ROOT, r.address)))
        b.read(r.at, img, at.toInt(), r.size)
    }

    fun rae3(b: Blob): ByteArray {
        val img = ByteArray(0x1000000) { -1 }
        for (r in Phoenix(b).records) when {
            r.kind == 0x19 && r.device == 1 -> { lane(b, r, 0, img, r.address, 0x400000); lane(b, r, 1, img, 0x400000 + r.address, 0x800000) }
            r.kind == 0x19 && r.device == 8 -> lane(b, r, 0, img, if (r.address < DEV8) -1 else 0x800000 + r.address - DEV8, 0x1000000)
            r.kind == 0x14 && r.address in 0x02000000 until 0x02800000 -> plain(b, r, img, 0x800000 + r.address - 0x02000000)
            r.kind != 0x14 && r.kind != 0x19 -> throw BadPack(tr(R.string.flash_bad_record, "0x%02x".format(Locale.ROOT, r.kind), "0x%x".format(Locale.ROOT, r.head)))
        }
        val h = RomHeader.read(Blob.of(img)) ?: throw BadPack(tr(R.string.flash_no_rom))
        if (h.size <= 0x800000 || h.size > img.size) throw BadPack(tr(R.string.flash_no_rom))
        return img.copyOf(h.size)
    }

    fun rae5(files: List<Blob>): ByteArray {
        val img = ByteArray(0x1000000) { -1 }
        for (b in files) {
            val rec = Phoenix(b).records
            for (r in rec) if (r.kind == 0x14 && r.address < 0x02000000) plain(b, r, img, if (r.address < 0x01000000) r.address else 0x800000 + r.address - 0x01000000)
                else if (r.kind != 0x19 || r.device != 1) throw BadPack(tr(R.string.build_does_not_fit, "0x%x".format(Locale.ROOT, r.address)))
            if (rec.none { it.kind == 0x19 }) continue
            img.fill(-1, 0, 0x7D0000); img.fill(-1, 0x800000, 0xFD0000)
            for (r in rec) if (r.kind == 0x19) { lane(b, r, 0, img, r.address, 0x7D0000); lane(b, r, 1, img, 0x800000 + r.address, 0xFD0000) }
        }
        val h = RomHeader.read(Blob.of(img)) ?: throw BadPack(tr(R.string.flash_no_rom))
        if (h.size !in 0x800001..0xFE0000) throw BadPack(tr(R.string.flash_no_rom))
        return img.copyOf(0x800000 + 0x7D0000 + 0x10800)
    }
}

/** checks a set of files, and builds the package. dir: a place for the images while it works */
class FirmwareBuilder(private val recipe: Recipe, private val inputs: List<Input>, private val choices: Choices, private val dir: File,
                      private val table: (String) -> ByteArray, private val made: String = "SymEmu") {
    /** 1..steps, what is being done, percent of it (-1: unknown) */
    var progress: (Int, String, Int) -> Unit = { _, _, _ -> }
    @Volatile var stop = false
    val steps = 4
    private var step = 0
    private var words = ""
    private val made_ = LinkedHashMap<String, File>()       // name in the package -> image
    val images: Map<String, File> get() = made_
    val notes = ArrayList<Finding>()

    private fun input(role: String) = inputs.find { it.role == role }
    private fun step(s: Int, what: String) { step = s; words = what; tick(0, 0) }
    private fun tick(done: Long, of: Long) {
        if (stop) throw Stopped()
        progress(step, words, if (of <= 0) -1 else (done * 100 / of).toInt())
    }

    // ---- before building

    /** every reason why a build cannot start or may not run; ERROR stops it. owner: the other phone a file's name belongs to */
    fun check(free: Long = Long.MAX_VALUE, owner: (String) -> String? = { null }): List<Finding> {
        val out = ArrayList<Finding>()
        for (w in recipe.needs) {
            val i = input(w.role)
            if (i == null) { out += Finding(if (w.optional) Level.WARN else Level.ERROR, w.label, tr(if (w.optional) R.string.check_no_optional else R.string.check_missing, w.name)); continue }
            try {
                val b = Blob.map(i.file)
                if (Flash.of(b) != i.kind) throw BadPack(tr(R.string.flash_unknown))
                if (inputs.any { it !== i && (it.file == i.file || it.sha256.isNotEmpty() && it.sha256 == i.sha256) }) throw BadPack(tr(R.string.check_twice))
                if (!recipe.accepts(w.role, i.kind)) throw BadPack(tr(R.string.check_wrong_kind, tr(i.kind.label), w.label))
                owner(i.name)?.let { throw BadPack(tr(R.string.check_other_phone, it)) }
                if (b.u8(0) == 0xA2) Phoenix(b).badSums.let { if (it > 0) out += Finding(Level.ERROR, w.label, tr(R.string.check_sums, i.name, it)) }
                if (recipe.family == "a2") { val s = Series80(b); for ((n, what) in recipe.keep[w.role] ?: emptyMap()) if (s.items.getOrNull(n)?.isA(what) != true) throw BadPack(tr(R.string.check_other_version, w.name)) }
                if (w.role == Role.SYSTEM) {
                    val h = Flash.look(b).header
                    if (h != null && recipe.romSize != 0 && h.size != recipe.romSize) out += Finding(Level.WARN, w.label, tr(R.string.check_other_version, w.name))
                }
                // the language file writes the start of the ROM again: it must be the start of this system image
                if (w.role == Role.CONTENT) input(Role.SYSTEM)?.takeIf { it.kind == Flash.DCT4_CORE }?.let { s ->
                    val mine = Flash.look(b).header; val its = Flash.look(Blob.map(s.file)).header
                    if (mine != null && its != null && mine.size != its.size) throw BadPack(tr(R.string.check_pair, s.name))
                    if (mine != null && its != null && mine.root != its.root) out += Finding(Level.WARN, w.label, i.name + ": " + tr(R.string.build_other_variant))
                }
                out += when {
                    w.sha256 != null && w.sha256 == i.sha256 -> Finding(Level.OK, w.label, tr(R.string.check_same_file, i.name))
                    w.sha256 != null && w.named(i.name) -> Finding(Level.WARN, w.label, tr(R.string.check_changed, i.name))
                    w.named(i.name) -> Finding(Level.OK, w.label, tr(R.string.check_right_name, i.name))
                    else -> Finding(Level.WARN, w.label, tr(R.string.check_other_name, i.name, w.name))
                }
            } catch (e: BadPack) { out += Finding(Level.ERROR, w.label, i.name + ": " + why(e))
            } catch (e: java.io.IOException) { out += Finding(Level.ERROR, w.label, i.name + ": " + why(e)) }
        }
        val need = 260L shl 20
        if (free < need) out += Finding(Level.ERROR, tr(R.string.chk_storage), tr(R.string.space_low, free shr 20, need shr 20))
        if (choices.clock != Choices.LOCAL && choices.clock != Choices.UTC && !Choices.DATE.matches(choices.clock)) out += Finding(Level.ERROR, tr(R.string.opt_clock), tr(R.string.check_date))
        if (!choices.radio && recipe.radio != null) out += Finding(Level.WARN, tr(R.string.opt_radio), tr(R.string.opt_radio_off))
        return out
    }

    // ---- building

    private fun image(name: String, write: (OutputStream) -> Unit): File {
        val f = File(dir, "images/$name")
        f.parentFile!!.mkdirs()
        f.outputStream().buffered(1 shl 16).use(write)
        made_[name] = f
        return f
    }
    private fun copy(b: Blob, o: OutputStream) { var n = 0L; b.pieces { a, k -> o.write(a, 0, k); n += k; if (n and 0xFFFFF == 0L) tick(n, b.size.toLong()) } }

    /** the images the phone's board reads; the ROM's name in the package */
    private fun images(): String {
        val core = Blob.map(input(Role.SYSTEM)!!.file)
        when (recipe.family) {
            "dct4" -> {
                image("ROM.bin") { it.write(dct4(core)) }
                val b = Blob.map(input(Role.CONTENT)!!.file)
                // neighbours of one kind and device are one segment
                class Seg(val kind: Int, val dev: Int, val at: Long, val parts: ArrayList<Rec>) { val end get() = parts.last().let { it.address + it.size } }
                val segs = ArrayList<Seg>()
                for (r in Phoenix(b).records) if (r.address >= 0)
                    (segs.lastOrNull { it.kind == r.kind && it.dev == r.device && it.end == r.address }?.parts ?: ArrayList<Rec>().also { segs += Seg(r.kind, r.device, r.address, it) }) += r
                segs.forEachIndexed { i, s -> image("ppm/segment_%03d_type%02x_%08x.bin".format(Locale.ROOT, i, s.kind, s.at)) { o -> for (r in s.parts) copy(b.slice(r.at, r.size), o) } }
                return "ROM.bin"
            }
            "bb5" -> {
                val rom = File(dir, "images/ppm/ROM.bin").also { it.parentFile!!.mkdirs() }
                val f = Fiasco(core)
                val rofs = Bb5.unpack(core, f.core ?: throw BadPack(tr(R.string.flash_no_rom)), File(dir, "core.tmp"), rom, ::tick) ?: throw BadPack(tr(R.string.build_no_files))
                made_["ppm/ROM.bin"] = rom
                val x = input("variant")?.let { v ->
                    val b = Blob.map(v.file)
                    val t = File(dir, "variant.tmp")
                    Bb5.assemble(b, Fiasco(b).variant ?: throw BadPack(tr(R.string.flash_unknown)), t)
                    Bb5.rebase(rofs, t).let { if (it > 0) notes += Finding(Level.INFO, tr(R.string.role_variant), tr(R.string.build_moved, it)) }
                    Blob.map(t)
                }
                step(2, tr(R.string.step_storage))
                image("ppm/nand.img") { Bb5.nand(rofs, x, recipe.userStart, it, ::tick) }
                return "ppm/ROM.bin"
            }
            "a2" -> {
                var rom = ""
                for (w in recipe.needs) {
                    val folder = "ppm/${w.name}/"             // the board looks for these names
                    val s = Series80(Blob.map(input(w.role)!!.file))
                    val keep = recipe.keep.getValue(w.role)
                    for (t in s.items) {
                        if (t.data.size == 0) continue
                        val wanted = keep[t.index]
                        if (wanted == null && choices.trim) continue
                        if (t.tag == null || !choices.trim) image(folder + t.raw) { copy(t.data, it) }
                        if (t.tag != null) { image(folder + t.image) { s.unpack(t, it) }; if (w.role == Role.SYSTEM && wanted != null) rom = folder + t.image }
                    }
                }
                return rom
            }
            "linda" -> { image("ppm/ROM.bin") { it.write(Linda.rae3(core)) }; return "ppm/ROM.bin" }
            "linda5" -> { image("ppm/ROM.bin") { it.write(Linda.rae5(listOfNotNull(core, input("variant")?.let { v -> Blob.map(v.file) }))) }; return "ppm/ROM.bin" }
            else -> {
                image("ppm/core/ROM.bin") { copy(SeFile(core).body, it) }
                for ((role, name) in listOf("rolf" to "rolf.bin", "lng" to "lng.bin")) input(role)?.let { v -> image("ppm/$name") { copy(SeFile(Blob.map(v.file)).body, it) } }
                input("fat")?.let { v ->
                    val s = SeFile(Blob.map(v.file))
                    if (s.fatSize > 0x20000000) throw BadPack(tr(R.string.flash_too_large))
                    val f = image("ppm/c.img") { copy(s.body, it) }
                    RandomAccessFile(f, "rw").use { it.setLength(maxOf(s.fatSize, s.body.size.toLong())) }      // the file has the volume's used start only
                }
                return "ppm/core/ROM.bin"
            }
        }
    }

    /** a DCT4 phone's ROM: the lower flash bank as it is, then what lies above 16 MB, right behind it */
    private fun dct4(b: Blob): ByteArray {
        val p = Phoenix(b)
        val size = (p.header ?: throw BadPack(tr(R.string.flash_no_rom))).size
        val img = ByteArray(size) { -1 }
        val runs = p.runs()
        val low = runs.filter { it.start < UPPER }
        var to = low.maxOf { it.end }
        for (r in low + runs.filter { it.start >= UPPER }) {
            val at = if (r.start < UPPER) r.start else to.also { to += r.end - r.start }
            if (at + r.end - r.start > size) throw BadPack(tr(R.string.build_does_not_fit, "0x%x".format(Locale.ROOT, r.start)))
            var filled = r.start
            for (c in r.parts) {
                val o = (at + c.address - r.start).toInt()
                val same = minOf(filled - c.address, c.size.toLong()).toInt()
                for (i in 0 until same) if (img[o + i] != b.u8(c.at + i).toByte()) throw BadPack(tr(R.string.build_conflict, "0x%x".format(Locale.ROOT, c.address)))
                if (same < c.size) b.read(c.at + maxOf(same, 0), img, o + maxOf(same, 0), c.size - maxOf(same, 0))
                filled = maxOf(filled, c.address + c.size)
            }
        }
        return img
    }

    /** makes the package; the caller removes dir. Returns the package's description */
    fun build(out: File): PhonePackage {
        File(dir, "images").deleteRecursively()
        made_.clear(); notes.clear()
        step(1, tr(R.string.step_unpack))
        val rom = images()
        step(3, tr(R.string.step_verify))
        val tree = RomTree(Blob.map(made_.getValue(rom)))
        tick(1, 2)
        val k = tree.kernel ?: throw BadPack(tr(R.string.build_no_kernel))
        notes.add(0, if (k == recipe.kernel) Finding(Level.OK, tr(R.string.role_core), tr(R.string.build_known_rom, tree.header.version, tree.files.size))
            else Finding(Level.WARN, tr(R.string.role_core), tr(R.string.build_other_rom, tree.header.version, tree.files.size)))
        val args = JSONArray()
        var machine = "${recipe.machine},ppm=@BUNDLE@/ppm,flash=@DATA@/flash.bin"
        if (choices.radio) recipe.radio?.let { n -> image(n) { it.write(table(n)) }; machine += ",isi=@BUNDLE@/$n" }
        for (a in listOf("-M", machine, "-bios", "@BUNDLE@/$rom", "-rtc", choices.rtc)) args.put(a)
        val names = made_.keys.sorted()
        val total = names.sumOf { made_.getValue(it).length() } * 2
        var done = 0L
        step(4, tr(R.string.step_pack))
        val files = JSONArray()
        for (n in names) {
            val f = made_.getValue(n)
            val d = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val c = i.read(b); if (c < 0) break; d.update(b, 0, c); done += c; tick(done, total) } }
            files.put(JSONObject().put("name", n).put("size", f.length()).put("sha256", hex(d.digest())))
        }
        val model = Phones.find(recipe.id)!!
        val source = JSONArray()
        for (i in inputs) source.put(JSONObject().put("role", i.role).put("name", i.name).put("sha256", i.sha256))
        val text = JSONObject().put("schema", PhonePackage.SCHEMA).put("id", recipe.id).put("name", model.name).put("title", choices.title.ifBlank { model.name })
            .put("width", recipe.width).put("height", recipe.height).put("args", args).put("keys", recipe.keys).put("drives", JSONArray()).put("files", files)
            .put("firmware", source).put("rom_version", tree.header.version).put("made_by", made).toString(1)
        val p = PhonePackage.parse(text)
        val part = File(out.path + ".part")
        try {
            ZipOutputStream(part.outputStream().buffered(1 shl 16)).use { z ->
                z.setLevel(if (choices.small) 6 else Deflater.BEST_SPEED)
                z.putNextEntry(ZipEntry(PhonePackage.INFO)); z.write(text.toByteArray()); z.closeEntry()
                for (n in names) {
                    z.putNextEntry(ZipEntry(n))
                    made_.getValue(n).inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val c = i.read(b); if (c < 0) break; z.write(b, 0, c); done += c; tick(done, total) } }
                    z.closeEntry()
                }
            }
            if (!part.renameTo(out)) throw java.io.IOException(tr(R.string.err_storage))
        } finally { part.delete() }
        return p
    }

    companion object {
        private const val UPPER = Phoenix.UPPER
        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(Locale.ROOT, it) }
    }
}
