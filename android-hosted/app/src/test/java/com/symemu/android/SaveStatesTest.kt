package com.symemu.android

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.file.Files

/** SaveStates against a scripted QEMU: the order of the commands, and that the phone goes on whatever happens */
class SaveStatesTest : Words() {
    private lateinit var data: File
    private val seen = java.util.Collections.synchronizedList(ArrayList<String>())
    private var migration = "completed"
    private var running = true
    private val p = PhonePackage("nokia-e61-rm89", "E61", 320, 240, listOf("-M", "syborg"), emptyMap(),
        listOf(Drive("nvmemory.img", null, 1)), listOf(PackageFile("rom.img", 1, "aa")))

    @Before fun setUp() { data = Files.createTempDirectory("symemu").toFile(); File(data, "nvmemory.img").writeText("before") }
    @After fun tearDown() { data.deleteRecursively() }

    private fun qmp(): Qmp {
        val toQemu = PipedOutputStream(); val qemuIn = PipedInputStream(toQemu, 1 shl 16)
        val fromQemu = PipedInputStream(1 shl 16); val qemuOut = PipedOutputStream(fromQemu)
        Thread {
            fun say(s: String) { qemuOut.write((s + "\n").toByteArray()); qemuOut.flush() }
            say("""{"QMP":{"version":{}}}""")
            qemuIn.bufferedReader().forEachLine { l ->
                val o = JSONObject(l); val c = o.getString("execute"); seen += c
                say("""{"event":"SOMETHING","data":{}}""")
                when (c) {
                    "query-status" -> say("""{"return":{"running":$running}}""")
                    "stop" -> { running = false; say("""{"return":{}}""") }
                    "cont" -> { running = true; say("""{"return":{}}""") }
                    "migrate" -> { File(o.getJSONObject("arguments").getString("uri").removePrefix("file:")).writeText("memory"); say("""{"return":{}}""") }
                    "query-migrate" -> say("""{"return":{"status":"$migration","error-desc":"disk full"}}""")
                    "qom-get" -> say("""{"return":true}""")
                    "nonsense" -> say("""{"error":{"desc":"no such command"}}""")
                    else -> say("""{"return":{}}""")
                }
            }
        }.apply { isDaemon = true }.start()
        return Qmp(fromQemu, toQemu)
    }

    @Test fun savesAndRestores() {
        val st = SaveStates(data)
        val s = st.save(qmp(), p, "1", 10, 1234, { it.writeText("png") })
        assertEquals(listOf("qmp_capabilities", "query-status", "stop", "migrate", "query-migrate", "blockdev-set-active", "cont"), seen.toList())
        assertTrue(running)
        assertEquals("png", s.picture.readText())
        File(data, "nvmemory.img").writeText("after")
        assertEquals("memory", st.restore(s, p).readText())
        assertEquals("before", File(data, "nvmemory.img").readText())       // the drive goes back with the memory
        assertEquals("2", st.nextSlot())
        assertEquals(null, st.problem(s, p, 10))
        assertNotNull(st.problem(s, p, 11))
        assertNotNull(st.problem(s, PhonePackage(p.id, p.name, 320, 240, p.args, p.keys, p.drives, listOf(PackageFile("rom.img", 1, "bb"))), 10))
        st.delete("1")
        assertTrue(st.list().isEmpty())
    }

    @Test fun aFailedSaveKeepsTheOldStateAndThePhoneRunning() {
        val st = SaveStates(data)
        st.save(qmp(), p, "1", 10, 1)
        migration = "failed"
        try { st.save(qmp(), p, "1", 10, 2); fail() } catch (e: Exception) { assertTrue(e.message!!.contains("disk full")) }
        assertTrue(running)
        assertEquals(1L, st.find("1")!!.savedAt)
        assertFalse(File(data, "states/1.new").exists())
    }

    @Test fun aPausedPhoneStaysPaused() {
        running = false
        SaveStates(data).save(qmp(), p, SaveStates.AUTO, 10, 1)
        assertFalse(running)
        assertFalse("cont" in seen)
        assertEquals("1", SaveStates(data).nextSlot())                       // the automatic state takes no slot
    }

    @Test fun theOldestSlotIsReplacedWhenAllAreUsed() {
        val st = SaveStates(data); val q = qmp()
        for (i in 1..SaveStates.SLOTS) st.save(q, p, "$i", 10, if (i == 3) 1 else 100L + i)
        assertEquals("3", st.nextSlot())
    }

    @Test fun qmpErrors() {
        assertEquals(true, qmp().value("qom-get"))
        assertEquals(0, qmp().run("qom-get").length())
        try { qmp().run("nonsense"); fail() } catch (e: QmpError) { assertTrue(e.message!!.contains("no such command")) }
    }
}
