// OpenSymbian.kt: the ROM inside the APK: Symbian's kernel, file server, window server and text shell, built from the Symbian
// Foundation's EPL sources by .github/workflows/open-symbian-rom.yml. It is unpacked like a phone package on first use.
package com.symemu.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream

object OpenSymbian {
    private const val DIR = "open-symbian"
    private const val ROM = "rom.img.gzip"          // not .gz: the Android Gradle plugin unpacks such assets and drops the suffix
    private val SHA = Regex("sha256 of rom\\.img: ([0-9a-f]{64}), (\\d+) bytes")

    fun available(ctx: Context) = try { ctx.assets.list(DIR)?.contains(ROM) == true } catch (e: IOException) { false }

    /** the phone.json a PC-made package would have */
    fun describe(sources: String, dtbSize: Long): String {
        val m = SHA.find(sources) ?: throw IOException("the built-in ROM has no description")
        val (sha, size) = m.destructured
        val model = Phones.find(Phones.OPEN)!!
        val files = JSONArray().put(JSONObject().put("name", "rom.img").put("size", size.toLong()).put("sha256", sha))
            .put(JSONObject().put("name", "board.dtb").put("size", dtbSize).put("sha256", ""))
        val args = listOf("-M", "syborg", "-cpu", "arm1136-r2", "-m", "128M", "-global", "syborg-fb.width=${model.width}",
            "-global", "syborg-fb.height=${model.height}", "-kernel", "@BUNDLE@/rom.img", "-dtb", "@BUNDLE@/board.dtb")
        return JSONObject().put("schema", PhonePackage.SCHEMA).put("id", model.id).put("name", model.name).put("width", model.width)
            .put("height", model.height).put("args", JSONArray(args)).put("keys", JSONObject(KeypadLayout.PC_KEYS)).put("files", files)
            .put("drives", JSONArray().put(JSONObject().put("file", "nvmemory.img").put("size_mb", 64))).toString()
    }

    fun ensure(ctx: Context, store: PhoneStore): PhonePackage {
        val am = ctx.assets
        val text = describe(am.open("$DIR/SOURCES.txt").use { it.reader().readText() }, am.open("$DIR/board.dtb").use { it.readBytes().size.toLong() })
        val dir = store.bundleDir(Phones.OPEN)
        val info = File(dir, PhonePackage.INFO)
        if (!info.exists() || info.readText() != text) {
            store.remove(Phones.OPEN)
            if (!dir.mkdirs()) throw IOException("no storage for the built-in ROM")
            GZIPInputStream(am.open("$DIR/$ROM")).use { i -> File(dir, "rom.img").outputStream().use { i.copyTo(it) } }
            am.open("$DIR/board.dtb").use { i -> File(dir, "board.dtb").outputStream().use { i.copyTo(it) } }
            info.writeText(text)
        }
        return PhonePackage.parse(text)
    }
}
