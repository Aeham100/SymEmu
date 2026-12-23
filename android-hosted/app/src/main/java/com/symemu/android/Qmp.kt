// Qmp.kt: QEMU's control protocol over the private UNIX socket of the running phone (QemuArgs: -qmp unix:...). One command
// at a time; events that arrive in between are dropped. The streams are parameters, so that tests need no socket.
package com.symemu.android

import android.net.LocalSocket
import android.net.LocalSocketAddress
import org.json.JSONObject
import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class QmpError(msg: String) : IOException(msg)

class Qmp(input: InputStream, private val out: OutputStream, private val closer: Closeable? = null) : Closeable {
    private val r: BufferedReader = input.bufferedReader()

    init {
        val hello = JSONObject(r.readLine() ?: throw QmpError("the emulator closed its control channel"))
        if (!hello.has("QMP")) throw QmpError("unexpected greeting")
        run("qmp_capabilities")
    }

    /** the "return" object (empty for commands that return nothing) */
    fun run(cmd: String, args: JSONObject? = null): JSONObject = value(cmd, args) as? JSONObject ?: JSONObject()

    /** what the command returns, whatever its type */
    @Synchronized
    fun value(cmd: String, args: JSONObject? = null): Any? {
        val o = JSONObject().put("execute", cmd)
        if (args != null) o.put("arguments", args)
        out.write((o.toString() + "\n").toByteArray())
        out.flush()
        while (true) {
            val a = JSONObject(r.readLine() ?: throw QmpError("the emulator closed its control channel"))
            a.optJSONObject("error")?.let { throw QmpError("$cmd: ${it.optString("desc")}") }
            if (a.has("return")) return a.get("return")
        }
    }

    fun running() = run("query-status").optBoolean("running")

    override fun close() { try { closer?.close() } catch (e: IOException) { } }

    companion object {
        /** the socket appears while QEMU starts: a few tries */
        fun connect(path: String, waitMs: Long = 5000): Qmp {
            val end = System.nanoTime() + waitMs * 1_000_000
            while (true) {
                val s = LocalSocket()
                try {
                    s.connect(LocalSocketAddress(path, LocalSocketAddress.Namespace.FILESYSTEM))
                    return Qmp(s.inputStream, s.outputStream, s)
                } catch (e: IOException) {
                    try { s.close() } catch (x: IOException) { }
                    if (System.nanoTime() > end) throw e
                    Thread.sleep(100)
                }
            }
        }
    }
}
