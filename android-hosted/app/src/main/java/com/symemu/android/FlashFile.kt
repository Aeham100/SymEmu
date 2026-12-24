// FlashFile.kt: the phone makers' flash files, for the Firmware Builder: what a file is, and its records. The formats are the ones
// qembian's extractors read (eka1/dct4_extract.py, eka1/tools/*.py, tools/fiasco.py, tools/fw/semc.py). A file comes from outside:
// every offset is checked, nothing in it is run. Files are mapped, never held in the heap. Pure Kotlin (unit-tested).
package com.symemu.android

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale

/** a part of a file (or of an array), read with checked offsets */
class Blob private constructor(private val b: ByteBuffer, private val from: Int, val size: Int) {
    private fun need(at: Int, n: Int) { if (at < 0 || n < 0 || at > size - n) throw BadPack(tr(R.string.flash_cut_short, "0x%x".format(Locale.ROOT, at))) }

    fun u8(at: Int): Int { need(at, 1); return b.get(from + at).toInt() and 0xFF }
    fun be(at: Int, n: Int): Long { need(at, n); var v = 0L; for (i in 0 until n) v = v shl 8 or (b.get(from + at + i).toLong() and 0xFF); return v }
    fun le(at: Int, n: Int): Long { need(at, n); var v = 0L; for (i in n - 1 downTo 0) v = v shl 8 or (b.get(from + at + i).toLong() and 0xFF); return v }
    fun le32(at: Int) = le(at, 4)
    /** a length or offset from the file: never negative, never past 2 GB */
    fun len(at: Int, n: Int, little: Boolean = false): Int {
        val v = if (little) le(at, n) else be(at, n)
        if (v > Int.MAX_VALUE / 2) throw BadPack(tr(R.string.flash_cut_short, "0x%x".format(Locale.ROOT, at)))
        return v.toInt()
    }
    fun slice(at: Int, n: Int = size - at): Blob { need(at, n); return Blob(b, from + at, n) }
    fun read(at: Int, dst: ByteArray, to: Int, n: Int) { need(at, n); val d = b.duplicate(); d.position(from + at); d.get(dst, to, n) }
    fun bytes(at: Int, n: Int) = ByteArray(n).also { read(at, it, 0, n) }
    fun has(at: Int, s: String) = at >= 0 && at + s.length <= size && s.indices.all { u8(at + it) == s[it].code }
    fun allAre(at: Int, n: Int, v: Int): Boolean { need(at, n); return (at until at + n).all { b.get(from + it).toInt() and 0xFF == v } }

    /** the whole blob in pieces, for hashing and copying */
    inline fun pieces(f: (ByteArray, Int) -> Unit) {
        val buf = ByteArray(1 shl 16)
        var p = 0
        while (p < size) { val n = minOf(buf.size, size - p); read(p, buf, 0, n); f(buf, n); p += n }
    }

    companion object {
        fun of(a: ByteArray) = Blob(ByteBuffer.wrap(a), 0, a.size)
        fun map(f: File): Blob {
            if (f.length() > Int.MAX_VALUE) throw BadPack(tr(R.string.flash_too_large))
            if (f.length() == 0L) return of(ByteArray(0))
            return RandomAccessFile(f, "r").use { Blob(it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()), 0, it.length().toInt()) }
        }
    }
}

/** one record of a Phoenix (0xA2) file: where its bytes are and where they go in the phone's flash (-1: nowhere) */
class Rec(val kind: Int, val at: Int, val head: Int, val size: Int, val address: Long, val device: Int)

/** Nokia's Phoenix container: a header, then records until the end */
class Phoenix(val b: Blob) {
    val records = ArrayList<Rec>()
    /** records whose checksum does not match (a stored sum one too high is a known quirk of old files) */
    var badSums = 0; private set

    init {
        if (b.size < 9 || b.u8(0) != 0xA2) throw BadPack(tr(R.string.flash_unknown))
        var p = 5 + b.len(1, 4)
        if (p > b.size) throw BadPack(tr(R.string.flash_cut_short, "0x1"))
        while (p < b.size) {
            val k = b.u8(p)
            var head = 10; var addr = -1L; var dev = 0
            val n: Int
            when (k) {
                0x14 -> { addr = b.be(p + 1, 4); n = b.len(p + 6, 3) }
                0x21 -> { head = 16; addr = b.be(p + 7, 4); n = b.len(p + 12, 3) }
                0x2E -> { dev = b.len(p + 1, 2); addr = b.be(p + 3, 2) shl 9; n = b.len(p + 6, 3) }
                0x19 -> { head = 14; dev = b.len(p + 4, 2); addr = b.be(p + 6, 3); n = b.len(p + 10, 3) }
                0x28 -> { head = 16; n = b.len(p + 8, 4) }
                0x20 -> { head = 6; n = b.len(p + 3, 2) }
                0x25 -> { head = 0; n = 2 + b.u8(p + 1) }
                0x26 -> { head = 0; n = 10 }
                else -> throw BadPack(tr(R.string.flash_bad_record, "0x%02x".format(Locale.ROOT, k), "0x%x".format(Locale.ROOT, p)))
            }
            if (p > b.size - head - n) throw BadPack(tr(R.string.flash_cut_short, "0x%x".format(Locale.ROOT, p)))
            if (k == 0x14) {
                var sum = 0
                b.slice(p + head, n).pieces { a, m -> for (i in 0 until m) sum += a[i] }
                val d = (b.u8(p + 5) - (sum and 0xFF xor 0xFF)) and 0xFF
                if (d > 1) badSums++
            }
            records += Rec(k, p + head, p, n, addr, dev)
            p += head + n
        }
        if (records.isEmpty()) throw BadPack(tr(R.string.flash_empty))
    }

    /** runs of flash bytes without a hole; two records may cover the same bytes when they agree */
    class Run(val start: Long, var end: Long, val parts: ArrayList<Rec>)
    fun runs(): List<Run> {
        val out = ArrayList<Run>()
        for (r in records.filter { it.address >= 0 }.sortedBy { it.address }) {
            val l = out.lastOrNull()
            if (l != null && r.address <= l.end) { l.parts += r; l.end = maxOf(l.end, r.address + r.size) }
            else out += Run(r.address, r.address + r.size, arrayListOf(r))
        }
        return out
    }

    /** the start of the flash, when the file holds it: an EKA1 ROM has its header there */
    fun first(n: Int): Blob? = records.filter { it.address == 0L && it.size >= n }.firstOrNull()?.let { b.slice(it.at, n) }

    /** the ROM header the file writes. That alone does not make it the system image: see holdsRom */
    val header: RomHeader? get() = first(0x100)?.let { RomHeader.read(it) }

    /** the bytes backed by this file in the ROM image, using the same bank layout as the builder. A DCT4 phone can have
     *  more than two flash chips (the 3650 has three), so measuring only the first 16 MB loses most of its system image. */
    private fun romCoverage(size: Int): Long {
        val limit = size.toLong()
        val all = runs()
        val low = all.filter { it.start < UPPER }
        var next = low.maxOfOrNull { it.end } ?: 0L
        val spans = ArrayList<Pair<Long, Long>>()
        for (r in low) if (r.start < limit) spans += r.start to minOf(r.end, limit)
        for (r in all.filter { it.start >= UPPER }) {
            val length = r.end - r.start
            if (next < limit) spans += next to next + minOf(length, limit - next)
            next += length
        }
        spans.sortBy { it.first }
        var covered = 0L; var end = 0L
        for ((start, stop) in spans) {
            if (stop <= end) continue
            covered += stop - maxOf(start, end)
            end = stop
        }
        return covered
    }

    /** whether the file is the system image itself. A phone's language file (PPM) starts with the same ROM header, because it writes
     *  the boot block again with new checksums (docs/eka1-ngage-questions.md, Q28). What tells the two apart is how much of the
     *  whole ROM they fill, across all its flash banks, or just the boot block and a few parts. */
    val holdsRom: Boolean get() {
        val h = header ?: return false
        return romCoverage(h.size) * 2 >= h.size.toLong()
    }

    companion object { /** where the upper flash banks start on the usual two-bank layout */ const val UPPER = 0x01000000L }
}

/** Nokia's BB5 container ("B2"): partition records, each followed by its data chunks */
class Fiasco(val b: Blob) {
    class Chunk(val to: Long, val at: Int, val size: Int)
    class Part(val name: String, val head: Int, val headSize: Int, val chunks: ArrayList<Chunk> = ArrayList()) {
        val lo get() = chunks.minOf { it.to }
        val hi get() = chunks.maxOf { it.to + it.size }
    }
    val parts = ArrayList<Part>()

    init {
        if (b.size < 16 || b.u8(0) != 0xB2) throw BadPack(tr(R.string.flash_unknown))
        var p = b.len(1, 4) + 5
        while (p < b.size && b.u8(p) != 0x54 && b.u8(p) != 0x5D) p++
        var cur: Part? = null
        while (p < b.size) {
            val m = b.u8(p)
            if ((m != 0x54 && m != 0x5D) || b.u8(p + 1) != 1) throw BadPack(tr(R.string.flash_bad_record, "0x%02x".format(Locale.ROOT, m), "0x%x".format(Locale.ROOT, p)))
            val tag = b.u8(p + 2); val n = b.u8(p + 3); val d = p + 4; val q = d + n + 1
            val at = when { tag == 0x27 || tag == 0x28 -> 37; tag == 0x17 -> 6; tag == 0x2E -> 17; tag == 0x30 && n >= 21 -> 13
                else -> throw BadPack(tr(R.string.flash_bad_record, "0x%02x".format(Locale.ROOT, tag), "0x%x".format(Locale.ROOT, p))) }
            val size = b.len(d + at, 4); val to = b.be(d + at + 4, 4)
            if (q > b.size - size) throw BadPack(tr(R.string.flash_cut_short, "0x%x".format(Locale.ROOT, p)))
            when (tag) {
                0x27, 0x28 -> parts += Part(String(b.bytes(d + 20, 12), Charsets.ISO_8859_1).trimEnd('\u0000'), q, size).also { cur = it }
                0x30 -> { val name = "_dev%02x".format(Locale.ROOT, b.u8(d + 8)); (parts.find { it.name == name } ?: Part(name, 0, 0).also { parts += it }).chunks += Chunk(to, q, size) }
                else -> (cur ?: Part(PRE, 0, 0).also { cur = it; parts += it }).chunks += Chunk(to, q, size)
            }
            p = q + size
        }
        if (parts.isEmpty()) throw BadPack(tr(R.string.flash_empty))
    }

    /** the compressed core of an EKA1 phone, and a variant file's own part (data without a record before it) */
    val core get() = parts.find { it.name == CORE && it.chunks.isNotEmpty() && it.headSize == 0x400 }
    val variant get() = parts.find { it.name == PRE && it.chunks.isNotEmpty() }

    companion object { const val CORE = "SOS*CORE"; const val PRE = "_pre" }
}

/** the ROM header of an EKA1 phone (Symbian 6 to 8.1a) */
class RomHeader private constructor(val base: Long, val size: Int, val root: Long, val version: String) {
    companion object {
        fun read(d: Blob): RomHeader? {
            if (d.size < 0x100) return null
            val base = d.le32(0x8C); val size = d.le32(0x90); val root = d.le32(0x94)
            if (base != 0x50000000L || size !in 0x1000..0x8000000 || root < base || root >= base + size) return null
            return RomHeader(base, size.toInt(), root, "%d.%02d (%d)".format(Locale.ROOT, d.u8(0x80), d.u8(0x81), d.le(0x82, 2)))
        }
    }
}

/** the files of a complete EKA1 ROM: walking its directory proves that the image is whole */
class RomTree(private val rom: Blob) {
    class Entry(val path: String, val address: Long, val size: Long)
    val header = RomHeader.read(rom) ?: throw BadPack(tr(R.string.flash_no_rom))
    val files = ArrayList<Entry>()
    /** the kernel's place tells the firmware version: the emulated boards know the ROM by address */
    val kernel: Long? get() = files.find { it.path.substringAfterLast('/').equals("ekern.exe", true) }?.address
    private var entries = 0

    init {
        val root = off(header.root)
        val n = rom.len(root, 4, true)
        if (n !in 1..64 || root + 4 + 8 * n > rom.size) throw BadPack(tr(R.string.flash_bad_tree))
        for (i in 0 until n) walk(rom.le32(root + 8 + i * 8), "", emptyList())
        if (files.isEmpty()) throw BadPack(tr(R.string.flash_bad_tree))
    }

    private fun off(a: Long): Int { val o = a - header.base; if (o < 0 || o >= rom.size) throw BadPack(tr(R.string.flash_bad_tree)); return o.toInt() }

    private fun walk(dir: Long, path: String, above: List<Int>) {
        val at = off(dir)
        if (at in above || above.size > 64) throw BadPack(tr(R.string.flash_bad_tree))
        // TRomDir's size is the entry bytes after the size field, not the whole directory (eka1_extract.py).
        val end = at.toLong() + 4 + rom.len(at, 4, true)
        if (end < at + 4L || end > rom.size || (end - at) % 4 != 0L) throw BadPack(tr(R.string.flash_bad_tree))
        val last = end.toInt()
        var p = at + 4
        while (p < last) {
            if (p + 10 > last) throw BadPack(tr(R.string.flash_bad_tree))
            val size = rom.le32(p); val a = rom.le32(p + 4); val attr = rom.u8(p + 8); val n = rom.u8(p + 9)
            val nameEnd = p.toLong() + 10 + 2L * n
            if (n == 0 || nameEnd > last || ++entries > 100_000) throw BadPack(tr(R.string.flash_bad_tree))
            val name = path + "/" + String(rom.bytes(p + 10, 2 * n), Charsets.UTF_16LE)
            if (attr and 0x10 != 0) walk(a, name, above + at)
            else {
                if (size > 0 && (a < header.base || a + size > header.base + rom.size)) throw BadPack(tr(R.string.flash_bad_tree))
                files += Entry(name, a, size)
            }
            p = (nameEnd + 3).toInt() and 3.inv()
        }
        if (p != last) throw BadPack(tr(R.string.flash_bad_tree))
    }
}

/** a Sony Ericsson file: a small header, one image, zeros */
class SeFile(b: Blob) {
    val fat = b.size >= 9 + 512 && b.le32(0) == 0L && b.u8(9 + 510) == 0x55 && b.u8(9 + 511) == 0xAA && b.u8(9) in setOf(0xE9, 0xEB)
    val address = if (fat) 0L else b.le32(0)
    val body: Blob = if (fat) b.slice(9, b.len(5, 4, true)) else {
        val n = b.le32(4)
        if (n <= 0 || n > b.size - 8 || !b.allAre(8 + n.toInt(), b.size - 8 - n.toInt(), 0)) throw BadPack(tr(R.string.flash_unknown))
        b.slice(8, n.toInt())
    }
    /** the size of the whole FAT volume; the file holds only its used start */
    val fatSize: Long get() { val s = body.le(19, 2); return (if (s != 0L) s else body.le32(32)) * body.le(11, 2) }
}

enum class Flash(val label: Int, val usable: Boolean = false) {
    DCT4_CORE(R.string.kind_dct4_core, true), DCT4_PPM(R.string.kind_dct4_ppm, true), SERIES80(R.string.kind_series80, true),
    LINDA(R.string.kind_linda, true), BB5_CORE(R.string.kind_bb5_core, true), BB5_VARIANT(R.string.kind_bb5_variant, true),
    SE_ROM(R.string.kind_se_rom, true), SE_ROLF(R.string.kind_se_rolf, true), SE_FAT(R.string.kind_se_fat, true), SE_DATA(R.string.kind_se_data, true),
    NEWER(R.string.kind_newer), PACKAGE(R.string.kind_package), ZIP(R.string.kind_zip), RAR(R.string.kind_rar), PROGRAM(R.string.kind_program),
    UNKNOWN(R.string.kind_unknown);

    /** what a look into a file tells: its kind, and the ROM header it holds */
    class Look(val kind: Flash, val header: RomHeader? = null)

    companion object {
        fun of(b: Blob): Flash = look(b).kind

        /** what the file is, from its content; a file of a known format that is damaged throws BadPack with the reason */
        fun look(b: Blob): Look {
            var h: RomHeader? = null
            return Look(kind(b) { h = it }, h)
        }

        private fun kind(b: Blob, header: (RomHeader?) -> Unit): Flash = when {
            b.size < 16 -> UNKNOWN
            b.has(0, "PK\u0003\u0004") -> { val n = b.len(26, 2, true); val name = String(b.bytes(30, minOf(n, b.size - 30)), Charsets.UTF_8)
                if (name == PhonePackage.INFO || name == "manifest.json") PACKAGE else ZIP }
            b.has(0, "Rar!") -> RAR
            b.has(0, "MZ") -> PROGRAM
            b.u8(0) == 0xA2 -> { val p = Phoenix(b)
                when { p.records.any { it.kind == 0x28 } -> SERIES80; p.records.any { it.kind == 0x19 } -> LINDA
                    p.records.none { it.address >= 0 } -> UNKNOWN; else -> { header(p.header); if (p.holdsRom) DCT4_CORE else DCT4_PPM } } }
            b.u8(0) == 0xB2 -> { val f = Fiasco(b)
                when { f.core != null -> if (Bb5.isEka1(b, f.core!!)) BB5_CORE else NEWER
                    f.variant?.let { v -> v.chunks.minByOrNull { it.to }!!.let { b.has(it.at, "ROFx") } } == true && f.parts.size == 1 -> BB5_VARIANT
                    else -> NEWER } }
            else -> try { val s = SeFile(b)
                when { s.fat -> SE_FAT; RomHeader.read(s.body).also(header) != null -> SE_ROM; s.body.has(0, "ROLF") -> SE_ROLF; s.address >= 0x10000000 -> SE_DATA; else -> UNKNOWN }
            } catch (e: BadPack) { UNKNOWN }
        }
    }
}
