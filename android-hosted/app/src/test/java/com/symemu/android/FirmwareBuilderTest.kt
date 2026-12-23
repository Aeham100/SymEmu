package com.symemu.android

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The Firmware Builder on made-up flash files (src/test/resources/builder, written by tests/symemu_builder_fixtures.py): every
 *  kind of phone, the images compared with those of qembian's Python extractors, and the way from the files to an installed phone. */
class FirmwareBuilderTest : Words() {
    private fun at(p: String) = listOf(File("src/$p"), File("app/src/$p")).first { it.exists() }
    private val given = at("test/resources/builder")
    private val assets = at("main/assets/builder")
    private val recipes = Recipe.all(File(assets, "builder.json").readText())
    private val expected = JSONObject(File(given, "expected.json").readText())
    private lateinit var root: File

    @Before fun setUp() { root = Files.createTempDirectory("symemu").toFile() }
    @After fun tearDown() { root.deleteRecursively() }

    private fun files(phone: String): Map<String, File> = expected.getJSONObject(phone).getJSONObject("files").let { f -> f.keys().asSequence().associateWith { File(given, "$phone/${f.getString(it)}") } }
    private fun project(phone: String, change: (String, ByteArray) -> ByteArray = { _, b -> b }) = Project.create(File(root, "projects")).also { p ->
        for ((r, f) in files(phone)) assertEquals("$phone $r", emptyList<String>(), p.add(f.name, ByteArrayInputStream(change(r, f.readBytes()))))
        p.arrange(recipes)
        p.changed()
    }
    private fun builder(p: Project) = p.recipe(recipes)!!.let { r -> FirmwareBuilder(r, p.inputs(r), p.choices, File(root, "work"), { File(assets, it).readBytes() }, "SymEmu test") }
    private fun sum(b: ByteArray) = FirmwareBuilder.hex(java.security.MessageDigest.getInstance("SHA-256").digest(b))

    @Test fun theCatalogueKnowsEveryPhoneOfTheBuilder() {
        assertEquals(22, recipes.size)
        for (r in recipes) {
            val m = Phones.find(r.id)!!
            assertTrue(r.id, m.buildable)
            assertEquals(r.id, listOf(m.width, m.height), listOf(r.width, r.height))
            r.radio?.let { assertTrue(it, File(assets, it).length() > 0) }
            assertTrue(r.id, r.keys.length() >= 10 && r.needs.first().role == "core" && r.kernel in 0x50000000..0x52000000)
        }
        assertEquals(recipes.map { it.id }.toSet(), Phones.all.filter { it.buildable }.map { it.id }.toSet())
    }

    /** the main test: found, checked, built, equal to the Python extractors' images, installed, exported, installed again */
    @Test fun buildsWhatThePythonExtractorsMake() {
        for (phone in expected.keys()) {
            val p = project(phone)
            assertEquals(phone, p.phone)                                    // found by the files alone
            assertEquals(phone, files(phone).keys, p.roles.keys)
            for ((r, stored) in p.roles) assertEquals(phone, files(phone).getValue(r).name, p.files.find { it.stored == stored }!!.name)
            p.choices = p.choices.copy(trim = false, small = false)
            val b = builder(p)
            assertEquals("$phone ${b.check()}", emptyList<Finding>(), b.check().filter { it.level == Level.ERROR })
            val steps = ArrayList<Int>()
            b.progress = { s, words, percent -> assertTrue(words.isNotEmpty() && percent in -1..100); if (steps.lastOrNull() != s) steps += s }
            val made = b.build(p.out)
            assertTrue("$phone $steps", steps.first() == 1 && steps.last() == b.steps && steps == steps.sorted())
            assertEquals("$phone ${b.notes}", Level.OK, b.notes.first().level)          // the kernel is where the board expects it
            val want = expected.getJSONObject(phone).getJSONObject("images")
            val got = made.files.filter { it.name != p.recipe(recipes)!!.radio }
            assertEquals(phone, want.keys().asSequence().toSortedSet(), got.map { it.name }.toSortedSet())
            for (f in got) {
                assertEquals("$phone ${f.name}", want.getJSONArray(f.name).getLong(0), f.size)
                assertEquals("$phone ${f.name}", want.getJSONArray(f.name).getString(1), f.sha256)
            }
            val store = PhoneStore(root)
            val i = store.install(p.out.inputStream(), { Phones.find(it)?.needsFirmware == true })
            assertEquals(Phones.find(phone)!!.name, i.title)
            assertEquals("6.01 (1234)", i.romVersion)
            assertEquals(files(phone).values.map { it.name }.toSet(), i.sources.toSet())
            store.verify(phone)
            val a = QemuArgs.build(i, Phones.find(phone)!!, QemuArgs.Host("/b", "/d", "/q", sound = false))
            assertTrue(a.toString(), a[a.indexOf("-M") + 1].startsWith(p.recipe(recipes)!!.machine + ",ppm=/b/ppm,flash=/d/flash.bin") && a.windowed(2).contains(listOf("-rtc", "base=localtime")))
            val out = ByteArrayOutputStream()
            store.export(phone, out)
            store.remove(phone)
            assertEquals(i.fingerprint, store.install(ByteArrayInputStream(out.toByteArray()), { true }).fingerprint)
            store.remove(phone)
            File(root, "work").deleteRecursively()
            p.dir.deleteRecursively()
        }
    }

    @Test fun onlyThePartsTheBoardReads() {
        val p = project("nokia-9500")
        val made = builder(p).build(p.out).files.map { it.name }
        val all = expected.getJSONObject("nokia-9500").getJSONObject("images").keys().asSequence().toSet()
        assertTrue(made.toString(), made.size in 6..7 && (made - "isi-replies-ra2.txt").all { it in all })
        for (what in listOf("ppm/RA2n6270.c01/r01-001C", "ppm/RA2n6270.c01/r02-", "ppm/RA2n6270.l18/r09-001V", "ppm/RA2n6270.l18/r06-", "ppm/RA2n6270.u18/r01-")) assertTrue(what, made.any { it.startsWith(what) })
    }

    @Test fun choices() {
        val p = project("ngageqd")
        p.choices = Choices(title = "  My QD\n ", clock = "2004-12-31", radio = false)
        assertTrue(builder(p).check().any { it.level == Level.WARN && "replies" in it.detail })
        val m = builder(p).build(p.out)
        assertEquals("My QD", m.title)
        assertEquals(listOf("-rtc", "base=2004-12-31T12:00:00"), m.args.takeLast(2))
        assertFalse(m.args.any { "isi=" in it } || m.files.any { it.name.startsWith("isi") })
        for (bad in listOf("2004-13-01", "yesterday", "2004-1-1", "")) assertTrue(bad, FirmwareBuilder(p.recipe(recipes)!!, p.inputs(p.recipe(recipes)!!), Choices(clock = bad), root, { ByteArray(0) }).check().any { it.level == Level.ERROR })
        assertEquals("base=utc", Choices(clock = Choices.UTC).rtc)
    }

    @Test fun aProjectIsStillThereAfterARestart() {
        val p = project("nokia-6680")
        p.choices = Choices("Mine", Choices.UTC, radio = true, trim = false, small = true)
        p.save()
        val q = Project.load(p.dir)!!
        assertEquals(listOf(p.phone, p.files, p.roles, p.choices, "Mine"), listOf(q.phone, q.files, q.roles, q.choices, q.title))
        assertEquals(1, Project.all(File(root, "projects")).size)
        p.out.writeText("x"); q.changed(); assertFalse(p.out.exists())              // a change makes the old package invalid
        q.file(q.files[0]).delete()                                                 // a copy that is gone is not offered any more
        assertEquals(1, Project.load(p.dir)!!.files.size)
        File(p.dir, Project.INFO).writeText("{")
        assertNull(Project.load(p.dir))
        assertEquals("2", Project.create(File(root, "projects")).id)
    }

    @Test fun damagedAndForeignFiles() {
        val core = File(given, "ngageqd/RH2941.0C1").readBytes()
        val p = Project.create(root)
        fun said(name: String, b: ByteArray) = p.add(name, ByteArrayInputStream(b)).joinToString()
        assertTrue(said("a.0C1", core.copyOf(core.size - 5)).contains("ends too early"))
        assertTrue(said("a.bin", ByteArray(5000) { (it * 31).toByte() }).contains("Unknown format"))
        assertTrue(said("a.rar", "Rar!\u001a\u0007\u0001\u0000 and some more".toByteArray()).contains("unpack it first"))
        assertTrue(said("a.exe", ("MZ" + "x".repeat(100)).toByteArray()).contains("Windows program"))
        assertTrue(said("a", ByteArray(0)).contains("Unknown"))
        assertTrue(p.files.isEmpty() && p.dir.listFiles()!!.map { it.name } == listOf(Project.INFO))          // nothing is left behind
        assertEquals("", said("good.0C1", core))
        assertTrue(said("again.0C1", core).contains("already"))
        assertEquals(1, p.files.size)
        // a wrong checksum stops the build
        val bad = project("ngageqd") { r, b -> if (r == "core") b.also { it[b.size / 2] = (it[b.size / 2] + 9).toByte() } else b }
        assertTrue(builder(bad).check().any { it.level == Level.ERROR && "checksum" in it.detail })
        // a missing file too, an optional one does not
        val one = project("ngageqd"); one.drop(one.files.last())
        assertTrue(builder(one).check().any { it.level == Level.ERROR && "RH2941.026" in it.detail })
        val rm1 = project("nokia-6630"); rm1.drop(rm1.files.last())
        assertTrue(builder(rm1).check().none { it.level == Level.ERROR })
        assertTrue(builder(rm1).build(rm1.out).files.any { it.name == "ppm/nand.img" && it.size == 69_206_016L })
        // no room
        assertTrue(builder(rm1).check(100L shl 20).any { it.level == Level.ERROR && it.title == tr(R.string.chk_storage) })
    }

    @Test fun aNewerPhonesFilesAreNamedAndRefused() {
        // an N95's core is a B2 file as well, but its image is not the EKA1 kind
        val b = File(given, "nokia-6630/RM1_6.050340_B4.C0R").readBytes()
        val at = (0 until b.size - 4).first { b[it] == 0xA3.toByte() && b[it + 1] == 0x95.toByte() && b[it + 2] == 0x97.toByte() }
        b[at + 0x3D0] = -1
        val p = Project.create(root)
        assertTrue(p.add("rm320.C00", ByteArrayInputStream(b)).single().contains("made on a PC"))
        assertTrue(p.files.isEmpty())
    }

    @Test fun filesInAZip() {
        val z = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z ->
            z.putNextEntry(ZipEntry("readme.txt")); z.write("hello, this is a text".toByteArray()); z.closeEntry()
            for (f in files("se-p910i").values) { z.putNextEntry(ZipEntry("../P910i\\" + f.name)); z.write(f.readBytes()); z.closeEntry() }
        } }.toByteArray()
        val p = Project.create(root)
        assertEquals(emptyList<String>(), p.add("p910i.zip", ByteArrayInputStream(z)))
        assertEquals(files("se-p910i").values.map { it.name }.toSet(), p.files.map { it.name }.toSet())
        p.arrange(recipes)
        assertEquals("se-p910i", p.phone)
        // a finished package is for "Import firmware"
        val pack = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { it.putNextEntry(ZipEntry("phone.json")); it.write("{}".toByteArray()); it.closeEntry() } }.toByteArray()
        assertTrue(p.add("x.symphone", ByteArrayInputStream(pack)).single().contains("finished phone package"))
    }

    @Test fun stoppingLeavesNoPackage() {
        val p = project("ngageqd")
        val b = builder(p)
        b.progress = { s, _, _ -> if (s == 4) b.stop = true }
        try { b.build(p.out); fail() } catch (e: Stopped) { }
        assertFalse(p.out.exists() || File(p.out.path + ".part").exists())
    }

    @Test fun anotherVersionIsSaidButBuilt() {
        // the same phone's file under another name, and a kernel at another place
        val p = project("se-p800")
        p.phone = "se-p910i"
        p.arrange(recipes)
        assertEquals(setOf("core", "rolf"), p.roles.keys)
        assertTrue(builder(p).check().any { it.level == Level.ERROR })              // its user disk is missing
        val q = project("nokia-6680"); q.phone = "nokia-n90"; q.arrange(recipes)
        assertTrue(builder(q).check().count { it.level == Level.WARN && "another version" in it.detail } == 2)
        val b = builder(q)
        b.build(q.out)
        assertEquals(Level.WARN, b.notes.first().level)
        assertNotNull(q.out.takeIf { it.exists() })
    }

    /** no made-up or cut file may do anything but be refused */
    @Test fun brokenFilesNeverCrash() {
        val r = java.util.Random(7)
        for (phone in expected.keys()) for ((role, f) in files(phone)) {
            val b = f.readBytes()
            for (n in 0 until 40) {
                val c = b.copyOf(if (n % 4 == 0) 1 + r.nextInt(b.size) else b.size)
                for (k in 0..r.nextInt(6)) c[if (n % 2 == 0) r.nextInt(c.size) else r.nextInt(minOf(c.size, 1200))] = r.nextInt().toByte()
                val t = File(root, "t"); t.writeBytes(c)
                try {
                    val k = Flash.of(Blob.map(t))
                    if (!k.usable) continue
                    val rec = recipes.find { it.id == phone }!!
                    if (phone.startsWith("nokia-66") && n > 6) continue                     // 69 MB each
                    val inputs = files(phone).map { (o, g) -> if (o == role) Input(o, f.name, t, k, sum(c)) else Input(o, g.name, g, Flash.of(Blob.map(g)), "") }
                    val x = FirmwareBuilder(rec, inputs, Choices(small = false), File(root, "w"), { ByteArray(3) })
                    if (x.check().none { it.level == Level.ERROR }) x.build(File(root, "o"))
                } catch (e: BadPack) { assertTrue(e.message!!.isNotEmpty()) }
            }
        }
    }
}
