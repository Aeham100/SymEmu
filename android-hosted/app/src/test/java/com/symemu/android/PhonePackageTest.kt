package com.symemu.android

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PhonePackageTest {
    private lateinit var root: File
    private lateinit var store: PhoneStore
    private val rom = ByteArray(5000) { (it * 7).toByte() }
    private val args = listOf("-M", "syborg", "-cpu", "arm1136-r2", "-m", "128M", "-global", "syborg-fb.width=240", "-kernel", "@BUNDLE@/rom.img")

    @Before fun setUp() { root = Files.createTempDirectory("symemu").toFile(); store = PhoneStore(root) }
    @After fun tearDown() { root.deleteRecursively() }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun info(id: String = "nokia-n95-8gb-rm320", a: List<String> = args, name: String = "rom.img", sum: String = sha(rom), schema: Int = 1,
                     drives: JSONArray = JSONArray("""[{"file":"nvmemory.img","from":"rom.img"},{"file":"nvmemory2.img","size_mb":2}]""")) =
        JSONObject().put("schema", schema).put("id", id).put("name", "x").put("width", 240).put("height", 320).put("args", JSONArray(a))
            .put("keys", JSONObject("""{"lsk":"f1","bad":"no spaces allowed"}""")).put("drives", drives)
            .put("files", JSONArray().put(JSONObject().put("name", name).put("size", rom.size).put("sha256", sum))).toString()

    private fun zip(vararg files: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z -> for ((n, b) in files) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
    }.toByteArray()

    private fun pack(json: String = info(), vararg more: Pair<String, ByteArray>) = zip("phone.json" to json.toByteArray(), "rom.img" to rom, *more)
    private fun install(b: ByteArray) = store.install(ByteArrayInputStream(b), { Phones.find(it) != null })
    private fun refused(b: ByteArray, why: String) {
        try { install(b); fail("installed: $why") } catch (e: BadPack) { assertTrue("${e.message} / $why", e.message!!.contains(why)) }
        assertFalse("something was left behind", store.isInstalled("nokia-n95-8gb-rm320"))
        assertEquals(0, File(root, "phones").listFiles()?.size ?: 0)
    }

    @Test fun installsAndReadsBack() {
        val p = install(pack())
        assertEquals("nokia-n95-8gb-rm320", p.id)
        assertEquals(mapOf("lsk" to "f1"), p.keys)                  // a value that is no QEMU key name is dropped
        assertArrayEquals(rom, File(store.bundleDir(p.id), "rom.img").readBytes())
        assertEquals(p.fingerprint, store.installed(p.id)!!.fingerprint)
        val d = store.prepareDrives(p)
        assertArrayEquals(rom, File(d, "nvmemory.img").readBytes())
        assertEquals(2L shl 20, File(d, "nvmemory2.img").length())
        File(d, "nvmemory.img").writeText("used")
        store.prepareDrives(p)
        assertEquals("used", File(d, "nvmemory.img").readText())    // a phone's drive is made once
    }

    @Test fun refusesWhatIsNotAPackage() {
        refused(ByteArray(100), "not a phone package")
        refused(zip("a.txt" to rom), "not a phone package")
        refused(pack(info(schema = 2)), "format 2")
        refused(pack(info(id = "nokia-9999")), "does not know")
        refused(pack(info(id = "../../x")), "no valid phone id")
    }

    @Test fun refusesDamage() {
        refused(pack(info(sum = sha(byteArrayOf(1)))), "damaged")
        refused(pack(info(), "extra.bin" to rom), "does not list")
        refused(zip("phone.json" to info().toByteArray()), "is missing")
    }

    @Test fun refusesFilesOutsideThePackage() {
        for (n in listOf("../x", "/etc/x", "a/../../x", "a\\b", ".hidden", "phone.json", "a/b/c/d")) refused(pack(info(name = n)), "bad name")
        refused(pack(info(drives = JSONArray("""[{"file":"../../phones/x","size_mb":1}]"""))), "drive that cannot be made")
        refused(pack(info(drives = JSONArray("""[{"file":"a.img","from":"nothing.img"}]"""))), "drive that cannot be made")
        refused(pack(info(drives = JSONArray("""[{"file":"a.img","size_mb":99999999}]"""))), "drive that cannot be made")
    }

    @Test fun qemuOptions() {
        assertNull(PhonePackage.checkArgs(args))
        assertNull(PhonePackage.checkArgs(listOf("-M", "ngage,ppm=@BUNDLE@/ppm,flash=@DATA@/flash.bin,isi=@BUNDLE@/isi.txt", "-bios", "@BUNDLE@/ROM.bin", "-rtc", "base=localtime")))
        assertNull(PhonePackage.checkArgs(listOf("-global", "syborg-dsp.format=48000/2/24")))
        for (a in listOf(
            listOf("-chardev", "socket,id=x"), listOf("-drive", "file=@DATA@/x"), listOf("-netdev", "user"), listOf("-qmp", "tcp::1"), listOf("-monitor", "stdio"),
            listOf("-kernel", "/data/x"), listOf("-kernel", "@BUNDLE@/../../x"), listOf("-kernel", "rom.img"), listOf("-dtb", "@DATA@/x"),
            listOf("-global", "syborg-gl.identity=/data/x"), listOf("-global", "virtio-blk.x=1"), listOf("-global", "syborg-x.y=1,z=/etc/passwd"),
            listOf("-M", "syborg,dumpdtb=@DATA@/x"), listOf("-M", "ngage,flash=/sdcard/x"), listOf("-M", "syborg,firmware=@BUNDLE@/x"),
            listOf("-M"), emptyList(), listOf("-kernel", "@BUNDLE@"), listOf("-kernel", "@BUNDLE@x/y")))
            assertNotNull(a.toString(), PhonePackage.checkArgs(a))
    }

    @Test fun commandLine() {
        val p = install(pack())
        val h = QemuArgs.Host("/b", "/d", "/q.sock", sound = false, restore = "/d/states/1/state.bin")
        val a = QemuArgs.build(p, Phones.find(p.id)!!, h)
        assertTrue(a.windowed(2).contains(listOf("-kernel", "/b/rom.img")))
        assertTrue(a.contains("if=mtd,index=0,format=raw,file=/d/nvmemory.img") && a.contains("if=mtd,index=1,format=raw,file=/d/nvmemory2.img"))
        assertTrue(a.contains("none,id=snd0") && a.contains("syborg-gl.backend=off") && a.windowed(2).contains(listOf("-incoming", "file:/d/states/1/state.bin")))
        assertTrue(a.none { "@" in it })
        val n8 = QemuArgs.build(p, Phones.find("nokia-n8-rm596")!!, h.copy(sound = true, restore = null))
        assertTrue(n8.contains("syborg-gl.present=window") && n8.contains("aaudio,id=snd0") && !n8.contains("-incoming"))
        val old = QemuArgs.build(p, Phones.find("nokia-6600")!!, h)
        assertTrue(old.none { it.startsWith("syborg-gl") || it.startsWith("if=mtd") || it == "-incoming" || it == "-audiodev" })
    }

    @Test fun eraseKeepsThePackageAndRemoveDoesNot() {
        val p = install(pack())
        store.prepareDrives(p)
        store.erase(p.id)
        assertFalse(store.dataDir(p.id).exists())
        assertTrue(store.isInstalled(p.id))
        store.prepareDrives(p)
        store.remove(p.id)
        assertFalse(store.isInstalled(p.id) || store.dataDir(p.id).exists())
    }

    @Test fun the808PackInAZip() {
        val b = zip("manifest.json" to "{}".toByteArray(), "a.qsp" to rom, "b.qsp" to byteArrayOf(1, 2))
        val z = ZipSource { ByteArrayInputStream(b) }
        assertEquals("{}", z.manifest())
        assertArrayEquals(rom, z.open("a.qsp").use { it.readBytes() })
        assertArrayEquals(byteArrayOf(1, 2), z.open("b.qsp").use { it.readBytes() })
        assertArrayEquals(rom, z.open("a.qsp").use { it.readBytes() })          // out of order: reads the zip again
        try { z.open("c.qsp"); fail() } catch (e: BadPack) { }
        assertNull(ZipSource { ByteArrayInputStream(pack()) }.manifest())
    }

    @Test fun builtInRom() {
        val p = PhonePackage.parse(OpenSymbian.describe("x\nsha256 of rom.img: ${"ab".repeat(32)}, 4194304 bytes\n", 2533))
        assertEquals(Phones.OPEN, p.id)
        assertEquals(listOf("rom.img", "board.dtb"), p.files.map { it.name })
        assertEquals("ret", p.keys["enter"])
        assertTrue(KeypadLayout.rows(Pad.QWERTY, p.keys.keys).flatten().map { it.name }.containsAll(listOf("q", "m", "space", "enter", "clear", "0")))
    }
}
