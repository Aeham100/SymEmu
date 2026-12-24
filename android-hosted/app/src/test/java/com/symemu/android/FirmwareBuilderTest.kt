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

    /** role -> file; the system images of a phone's real size are kept compressed */
    private fun files(phone: String): Map<String, File> = expected.getJSONObject(phone).getJSONObject("files").let { f -> f.keys().asSequence().associateWith { given(phone, f.getString(it)) } }
    private fun given(phone: String, name: String): File = File(given, "$phone/$name").takeIf { it.exists() } ?: File(root, "given/$phone/$name").also { to ->
        if (!to.exists()) { to.parentFile!!.mkdirs(); java.util.zip.GZIPInputStream(File(given, "$phone/$name.gz").inputStream()).use { i -> to.outputStream().use { i.copyTo(it) } } } }
    private fun project(phone: String, change: (String, ByteArray) -> ByteArray = { _, b -> b }) = Project.create(File(root, "projects")).also { p ->
        for ((r, f) in files(phone)) assertEquals("$phone $r", emptyList<String>(), p.add(f.name, ByteArrayInputStream(change(r, f.readBytes()))))
        p.arrange(recipes)
        p.changed()
    }
    private fun builder(p: Project) = p.recipe(recipes)!!.let { r -> FirmwareBuilder(r, p.inputs(r), p.choices, File(root, "work"), { File(assets, it).readBytes() }, "SymEmu test") }
    private fun check(p: Project) = builder(p).check { Recipe.owner(recipes, p.recipe(recipes)!!, it) }
    /** what has each place of the project's phone, by the files' names */
    private fun places(p: Project) = p.recipe(recipes)!!.needs.associate { it.role to p.of(it.role)?.name }
    private fun sum(b: ByteArray) = FirmwareBuilder.hex(java.security.MessageDigest.getInstance("SHA-256").digest(b))

    @Test fun theCatalogueKnowsEveryPhoneOfTheBuilder() {
        assertEquals(22, recipes.size)
        for (r in recipes) {
            val m = Phones.find(r.id)!!
            assertTrue(r.id, m.buildable)
            assertEquals(r.id, listOf(m.width, m.height), listOf(r.width, r.height))
            r.radio?.let { assertTrue(it, File(assets, it).length() > 0) }
            assertTrue(r.id, r.keys.length() >= 10 && r.needs.first().role == Role.SYSTEM && r.needs.map { it.role }.toSet().size == r.needs.size && r.kernel in 0x50000000..0x52000000)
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
            assertEquals("$phone ${check(p)}", emptyList<Finding>(), check(p).filter { it.level == Level.ERROR })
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
            // the package says which file was used for what
            val used = java.util.zip.ZipFile(p.out).use { z -> JSONObject(z.getInputStream(z.getEntry("phone.json")).reader().readText()).getJSONArray("firmware").let { a -> (0 until a.length()).map { a.getJSONObject(it) } } }
            assertEquals(phone, files(phone).mapValues { it.value.name }, used.associate { it.getString("role") to it.getString("name") })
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
        assertFalse(q.arrange(recipes))                                             // everything has its place already
        assertEquals(1, Project.all(File(root, "projects")).size)
        p.out.writeText("x"); q.changed(); assertFalse(p.out.exists())              // a change makes the old package invalid
        q.file(q.files[0]).delete()                                                 // a copy that is gone is not offered any more
        assertEquals(1, Project.load(p.dir)!!.files.size)
        File(p.dir, Project.INFO).writeText("{")
        assertNull(Project.load(p.dir))
        assertEquals("2", Project.create(File(root, "projects")).id)
    }

    @Test fun damagedAndForeignFiles() {
        val core = given("ngageqd", "RH2941.0C1").readBytes()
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
        val bad = project("ngageqd") { r, b -> if (r == Role.SYSTEM) b.also { it[b.size / 2] = (it[b.size / 2] + 9).toByte() } else b }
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
        // another phone's files are refused by their name, also when they are of the right kind
        val p = project("se-p800")
        p.choosePhone("se-p910i", recipes)
        assertEquals(setOf(Role.SYSTEM, "rolf"), p.roles.keys)
        assertTrue(check(p).any { it.level == Level.ERROR && "Sony Ericsson P800" in it.detail })
        assertTrue(check(p).any { it.level == Level.ERROR && "Missing" in it.detail })              // its user disk
        val q = project("nokia-6680"); q.choosePhone("nokia-n90", recipes)
        assertEquals(2, check(q).count { it.level == Level.ERROR && "Nokia 6680" in it.detail })
        // files of unknown names, with the kernel at another place: said, and built
        val u = Project.create(File(root, "projects"))
        for ((r, f) in files("nokia-6680")) u.add("my $r.bin", ByteArrayInputStream(f.readBytes()))
        assertFalse(u.arrange(recipes)); assertNull(u.phone)                        // five phones have such files: the user says which
        assertEquals(5, Recipe.match(recipes, u.files).size)
        u.choosePhone("nokia-n90", recipes)
        assertEquals(2, u.roles.size)
        assertTrue(check(u).count { it.level == Level.WARN && "another version" in it.detail } == 2 && check(u).none { it.level == Level.ERROR })
        val b = builder(u)
        b.build(u.out)
        assertEquals(Level.WARN, b.notes.first().level)
        assertNotNull(u.out.takeIf { it.exists() })
    }

    // ---- the parts of a firmware and their places

    private val mcu = "NHL83041.7C1"; private val ppm = "NHL83041.726"
    private fun Project.take(name: String, phone: String = "nokia-3650", called: String = name) {
        assertEquals(emptyList<String>(), add(called, given(phone, name).inputStream())); arrange(recipes); changed() }

    /** beta 1.5: the language file has a ROM header too, was taken for the system image, and the language's place stayed empty */
    @Test fun the3650sTwoFilesHaveTheirOwnPlaces() {
        val (a, b) = Flash.look(Blob.map(given("nokia-3650", mcu))) to Flash.look(Blob.map(given("nokia-3650", ppm)))
        assertEquals(Flash.DCT4_CORE to Flash.DCT4_PPM, a.kind to b.kind)
        val core = Phoenix(Blob.map(given("nokia-3650", mcu)))
        assertTrue(core.records.any { it.address == 0x02000000L })                  // the second chip
        assertTrue(core.records.any { it.address == 0x04000000L })                  // the third chip, not another copy of the first
        val lower = core.runs().filter { it.start < Phoenix.UPPER }.sumOf { minOf(it.end, Phoenix.UPPER) - it.start }
        assertTrue(lower * 2 < minOf(core.header!!.size.toLong(), Phoenix.UPPER))    // the old lower-bank check rejected this MCU
        assertEquals(a.header!!.size, b.header!!.size)                              // the header alone cannot tell them apart
        assertTrue(given("nokia-3650", mcu).length() > 18_000_000 && given("nokia-3650", ppm).length() in 1_200_000..1_500_000)
        for (start in listOf(null, "nokia-3650")) for (order in listOf(listOf(mcu, ppm), listOf(ppm, mcu))) for (together in listOf(false, true)) {
            val p = Project.create(File(root, "projects"), start)
            for ((n, f) in order.withIndex()) {
                p.add(f, given("nokia-3650", f).inputStream())
                if (together && n == 0) continue                                    // both chosen at once in the file picker
                p.arrange(recipes); p.changed()
                if (n == 0) assertEquals(mapOf(Role.SYSTEM to mcu.takeIf { it == f }, Role.CONTENT to ppm.takeIf { it == f }), places(p))
            }
            assertEquals("nokia-3650", p.phone)
            assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to ppm), places(p))
            assertEquals(2, p.roles.values.toSet().size)
            val q = Project.open(p.dir, recipes)!!                                  // the app was closed in between
            assertEquals(places(p), places(q)); assertEquals(p.files, q.files)
            for (f in q.files) assertEquals(f.sha256, sum(q.file(f).readBytes()))
            assertTrue(check(q).toString(), check(q).all { it.level == Level.OK } && check(q).size == 2)
            p.dir.deleteRecursively()
        }
    }

    @Test fun aMissingPartIsNamed() {
        for ((have, lost) in listOf(mcu to ppm, ppm to mcu)) {
            val p = Project.create(File(root, "projects"), "nokia-3650"); p.take(have)
            val bad = check(p).filter { it.level == Level.ERROR }
            assertEquals(listOf(if (lost == ppm) tr(R.string.role_ppm) else tr(R.string.role_core)), bad.map { it.title })
            assertTrue(bad.single().detail, lost in bad.single().detail)
        }
    }

    @Test fun namesOnlyChooseAmongFilesOfTheRightKind() {
        // the content decides, whatever the files are called: here each has the other's name
        val p = Project.create(File(root, "projects"), "nokia-3650"); p.take(mcu, called = ppm); p.take(ppm, called = mcu)
        assertEquals(mapOf(Role.SYSTEM to ppm, Role.CONTENT to mcu), places(p))
        assertEquals(Flash.DCT4_CORE, p.of(Role.SYSTEM)!!.kind)
        val need = Need(Role.SYSTEM, "NHL83050.*C1", false, null)
        assertTrue(need.named("nhl83050.8c1") && need.related("NHL83050.826"))
        assertFalse(need.named("NHL83050.826") || need.named("NHL83041.7C1") || need.related("NHL83041.826"))
        // without a name to go by, only the user knows whether it is a 7650, a 6600 or another one of them
        val u = Project.create(File(root, "projects")); u.take(ppm, called = "language.bin")
        assertNull(u.phone); assertTrue(u.roles.isEmpty())
        u.take(mcu); assertEquals("nokia-3650", u.phone); assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to "language.bin"), places(u))
        assertTrue(check(u).none { it.level == Level.ERROR })
    }

    @Test fun manyFilesAndAnotherPhones() {
        val p = Project.create(File(root, "projects"), "nokia-3650")
        p.take(mcu); p.take(ppm)
        // the 3660's files come too: nothing that has its place is lost, and the user is asked
        p.take("NHL83050.8C1", "nokia-3660"); p.take("NHL83050.826", "nokia-3660")
        assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to ppm), places(p))
        assertEquals(listOf(Role.SYSTEM to "NHL83050.8C1", Role.CONTENT to "NHL83050.826"), p.rivals(recipes).map { it.first.role to it.second.name })
        p.assign(Role.CONTENT, p.files.last())
        assertEquals("NHL83050.826", places(p)[Role.CONTENT])
        assertTrue(check(p).single { it.level == Level.ERROR }.detail.contains("Nokia 3660"))
        // for the 3660 its own files are taken
        p.choosePhone("nokia-3660", recipes)
        assertEquals(mapOf(Role.SYSTEM to "NHL83050.8C1", Role.CONTENT to "NHL83050.826"), places(p))
        assertTrue(check(p).all { it.level == Level.OK })
    }

    @Test fun theUsersChoiceStays() {
        val p = Project.create(File(root, "projects"), "nokia-3650"); p.take(mcu); p.take(ppm)
        val (a, b) = p.files.toList()
        p.assign(Role.CONTENT, null); assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to null), places(p))
        assertFalse(p.arrange(recipes))                                             // left empty on purpose
        assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to null), places(Project.open(p.dir, recipes)!!))
        // a file moves: it has one place, never two
        p.assign(Role.CONTENT, a); assertEquals(mapOf(Role.SYSTEM to null, Role.CONTENT to mcu), places(p))
        assertTrue(check(p).any { it.level == Level.ERROR && it.title == tr(R.string.role_ppm) && tr(R.string.kind_dct4_core) in it.detail })
        assertFalse(p.arrange(recipes).also { assertEquals(mapOf(Role.SYSTEM to null, Role.CONTENT to mcu), places(p)) })
        assertEquals(places(p), places(Project.open(p.dir, recipes)!!))
        p.assign(Role.CONTENT, b); assertTrue(p.arrange(recipes)); assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to ppm), places(p))
        p.drop(b); p.arrange(recipes); assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to null), places(p))
        p.take(ppm); assertEquals(mapOf(Role.SYSTEM to mcu, Role.CONTENT to ppm), places(p))
        // one file twice is never built, even when a project file says so
        val r = p.recipe(recipes)!!; val i = p.inputs(r).first()
        val twice = FirmwareBuilder(r, listOf(i, Input(Role.CONTENT, i.name, i.file, i.kind, i.sha256)), Choices(), root, { ByteArray(0) }).check()
        assertEquals(2, twice.count { it.level == Level.ERROR && it.detail.contains(tr(R.string.check_twice)) })
    }

    @Test fun theLanguageFileBelongsToTheSystemImage() {
        val p = Project.create(File(root, "projects"), "nokia-3650"); p.take(mcu)
        // the N-Gage QD's language file under a name that says nothing: its boot block is made for a ROM of another size
        p.add("x.bin", given("ngageqd", "RH2941.026").inputStream()); p.arrange(recipes)
        assertEquals("x.bin", places(p)[Role.CONTENT])
        assertTrue(check(p).single { it.level == Level.ERROR }.detail.contains(mcu))
    }

    /** a project of beta 1.5 with its wrong places: opened by this version, both files are where they belong */
    @Test fun aProjectOfBeta15IsRepaired() {
        val p = Project.create(File(root, "projects"), "nokia-3650"); p.take(ppm); p.take(mcu)
        fun old(roles: String) {
            val o = JSONObject(File(p.dir, Project.INFO).readText()).put("schema", 1).put("roles", JSONObject(roles))
            o.remove("by_hand"); o.remove("phone_by_hand")
            o.getJSONArray("files").let { a -> for (i in 0 until a.length()) a.getJSONObject(i).put("kind", "DCT4_CORE").remove("rom") }
            File(p.dir, Project.INFO).writeText(o.toString())
            p.out.writeText("a package made of the wrong files")
        }
        for (roles in listOf("{\"core\": \"f1\"}", "{\"core\": \"f2\"}", "{}")) {
            old(roles)
            val q = Project.open(p.dir, recipes)!!
            assertEquals(roles, mapOf(Role.SYSTEM to mcu, Role.CONTENT to ppm), places(q))
            assertFalse(p.out.exists())
            assertEquals(places(q), places(Project.load(p.dir)!!))                  // and saved
        }
    }

    /** no made-up or cut file may do anything but be refused */
    @Test fun brokenFilesNeverCrash() {
        val r = java.util.Random(7)
        for (phone in expected.keys()) for ((role, f) in files(phone)) {
            val b = f.readBytes()
            for (n in 0 until if (b.size > 1 shl 20) 8 else 40) {
                val c = b.copyOf(if (n % 4 == 0) 1 + r.nextInt(b.size) else b.size)
                for (k in 0..r.nextInt(6)) c[if (n % 2 == 0) r.nextInt(c.size) else r.nextInt(minOf(c.size, 1200))] = r.nextInt().toByte()
                val t = File(root, "t"); t.writeBytes(c)
                try {
                    val k = Flash.of(Blob.map(t))
                    if (!k.usable) continue
                    val rec = recipes.find { it.id == phone }!!
                    if (phone in setOf("nokia-3650", "nokia-3660")) continue                // as the N-Gage QD's
                    if (phone.startsWith("nokia-66") && n > 6) continue                     // 69 MB each
                    val inputs = files(phone).map { (o, g) -> if (o == role) Input(o, f.name, t, k, sum(c)) else Input(o, g.name, g, Flash.of(Blob.map(g)), "") }
                    val x = FirmwareBuilder(rec, inputs, Choices(small = false), File(root, "w"), { ByteArray(3) })
                    if (x.check().none { it.level == Level.ERROR }) x.build(File(root, "o"))
                } catch (e: BadPack) { assertTrue(e.message!!.isNotEmpty()) }
            }
        }
    }
}
