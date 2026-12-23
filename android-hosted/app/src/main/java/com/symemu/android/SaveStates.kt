// SaveStates.kt: the whole phone written to a file and started from it again (EKA2 phones without a GPU screen:
// PhoneModel.saveStates). The order is upstream's (tools/sydb/daemon.py snapshot): stop, migrate to a file, copy the drives,
// take the drives back, go on. A state holds memory AND drives: a phone put back without its drives would find another
// file system than the one it has in memory.
package com.symemu.android

import org.json.JSONObject
import java.io.File
import java.io.IOException

data class SaveState(val slot: String, val dir: File, val savedAt: Long, val fingerprint: String, val engine: Int) {
    val picture get() = File(dir, "screen.png")
    val memory get() = File(dir, "state.bin")
}

class SaveStates(private val data: File) {
    private val root = File(data, "states")

    companion object {
        const val AUTO = "auto"             // made when the user leaves the phone (Settings)
        const val SLOTS = 8
        private const val META = "meta.json"
    }

    private fun read(d: File): SaveState? = try {
        val o = JSONObject(File(d, META).readText())
        SaveState(d.name, d, o.getLong("saved_at"), o.getString("fingerprint"), o.getInt("engine")).takeIf { it.memory.length() > 0 }
    } catch (e: Exception) { null }

    /** newest first; a state that was cut short is not listed */
    fun list(): List<SaveState> = (root.listFiles() ?: emptyArray()).filter { it.isDirectory && !it.name.endsWith(".new") }
        .mapNotNull { read(it) }.sortedByDescending { it.savedAt }

    fun find(slot: String) = list().firstOrNull { it.slot == slot }

    /** a free slot's name, or the oldest one's when all are taken (never the automatic one) */
    fun nextSlot(): String {
        val used = list().filter { it.slot != AUTO }
        return (1..SLOTS).map { "$it" }.firstOrNull { s -> used.none { it.slot == s } } ?: used.last().slot
    }

    private fun driveFiles(p: PhonePackage) = p.drives.map { it.file } + "rtc-offset"

    /** writes the running phone into the slot; the phone goes on afterwards, also when it fails */
    fun save(q: Qmp, p: PhonePackage, slot: String, engine: Int, now: Long, picture: (File) -> Unit = {}, waitMs: Long = 120_000): SaveState {
        val tmp = File(root, "$slot.new")
        tmp.deleteRecursively()
        if (!tmp.mkdirs()) throw IOException("no storage for the save state")
        val wasRunning = q.running()
        if (wasRunning) q.run("stop")
        var moved = false
        try {
            q.run("migrate", JSONObject().put("uri", "file:" + File(tmp, "state.bin").path))
            moved = true
            val end = System.nanoTime() + waitMs * 1_000_000
            while (true) {
                val m = q.run("query-migrate")
                when (m.optString("status")) {
                    "completed" -> break
                    "failed", "cancelled" -> throw IOException("the phone's memory could not be written: ${m.optString("error-desc", "no reason given")}")
                }
                if (System.nanoTime() > end) { q.run("migrate_cancel"); throw IOException("writing the phone's memory took too long") }
                Thread.sleep(50)
            }
            for (n in driveFiles(p)) File(data, n).takeIf { it.exists() }?.let { Sparse.copy(it, File(tmp, n)) }
            picture(File(tmp, "screen.png"))
            File(tmp, META).writeText(JSONObject().put("saved_at", now).put("fingerprint", p.fingerprint).put("engine", engine).toString())
            val dst = File(root, slot)
            dst.deleteRecursively()
            if (!tmp.renameTo(dst)) throw IOException("the save state could not be moved into place")
        } finally {
            tmp.deleteRecursively()
            // a finished migration hands the drives over: take them back before the phone goes on
            if (moved) try { q.run("blockdev-set-active", JSONObject().put("active", true)) } catch (e: QmpError) { }
            if (wasRunning) q.run("cont")
        }
        return find(slot) ?: throw IOException("the save state could not be read back")
    }

    /** null, or why this state cannot be started */
    fun problem(s: SaveState, p: PhonePackage, engine: Int): String? = when {
        s.fingerprint != p.fingerprint -> "The phone package was replaced after this state was saved."
        s.engine != engine -> "Another version of SymEmu saved this state."
        else -> null
    }

    /** puts the state's drives in place of the phone's; the emulator must not be running. Returns the memory file */
    fun restore(s: SaveState, p: PhonePackage): File {
        val ready = ArrayList<Pair<File, File>>()
        for (n in driveFiles(p)) {
            val f = File(s.dir, n)
            if (!f.exists()) { if (n != "rtc-offset") throw IOException("the save state has no $n"); continue }
            val t = File(data, "$n.new")
            Sparse.copy(f, t)
            ready += t to File(data, n)
        }
        for ((t, dst) in ready) if (!t.renameTo(dst)) throw IOException("the drive ${dst.name} could not be put back")
        return s.memory
    }

    fun delete(slot: String) = File(root, slot).deleteRecursively()
}
