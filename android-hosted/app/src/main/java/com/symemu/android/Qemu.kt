// Qemu.kt: the QEMU engine (libsymemu-qemu.so, android/native/symemu_android.c). QEMU runs once per process, so it lives
// in the ":qemu" process of EmulatorActivity; only that process may touch this object's native calls.
package com.symemu.android

import android.content.Context
import android.os.Process
import android.view.Surface
import java.io.File

object Qemu {
    const val LIB = "libsymemu-qemu.so"
    const val RUNNING = 1
    const val ENDED = 2

    @JvmStatic external fun start(args: Array<String>, log: String): Boolean
    /** 0 not started, 1 running, 2 ended */
    @JvmStatic external fun state(): Int
    /** QEMU's exit status once ended; -2: QEMU refused to run (its log says why) */
    @JvmStatic external fun status(): Int
    @JvmStatic external fun frames(): Long
    @JvmStatic external fun key(qcode: String, down: Boolean): Boolean
    /** x, y: 0..0x7fff over the picture; state: 1 down or moved, 0 up, 2 cancelled */
    @JvmStatic external fun touch(finger: Int, x: Int, y: Int, state: Int, fingers: Boolean)
    /** a phone with two displays shows the outer one (true) or the main one */
    @JvmStatic external fun outerScreen(on: Boolean)
    /** width shl 16 or height of the last picture; 0: none yet, or the GPU shows it */
    @JvmStatic external fun pictureSize(): Int
    @JvmStatic external fun setWindow(surface: Surface?, scale: Int)
    @JvmStatic external fun quit()
    @JvmStatic external fun reset()
    @JvmStatic external fun screenshot(size: IntArray): IntArray?

    fun load() = System.loadLibrary("symemu-qemu")

    /** null, or why this device cannot run the QEMU phones */
    fun missing(ctx: Context): String? = when {
        !Process.is64Bit() -> "This phone or its Android is 32-bit. QEMU phones need a 64-bit Android."
        !File(ctx.applicationInfo.nativeLibraryDir, LIB).exists() -> "This build of SymEmu has no QEMU engine."
        else -> null
    }
}
