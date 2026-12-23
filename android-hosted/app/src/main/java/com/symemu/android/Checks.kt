// Checks.kt: what the app checks before it starts the phone, and what the phone program's own refusals mean
// (project android-app; docs/hosted-eka2/android/plan.md). Pure Kotlin (no Android types): DeviceFacts.kt gathers the
// facts, ChecksTest.kt tests the rules. The nucleus's codes mirror src/hosted/nucleus/nu_check.{h,c}
// (tests/android_hosted_app_test.py keeps them in step).
package com.symemu.android

enum class Level { OK, INFO, WARN, ERROR }

data class Check(val id: String, val title: String, val level: Level, val detail: String, val fix: String = "")

/** everything the checks look at, gathered once (DeviceFacts.gather) */
data class Facts(
    val supportedAbis: List<String>,      // Build.SUPPORTED_ABIS, preferred first
    val abis64: List<String>,             // Build.SUPPORTED_64_BIT_ABIS
    val osArch: String,                   // System.getProperty("os.arch")
    val is64BitProcess: Boolean,          // android.os.Process.is64Bit()
    val pageSize: Long,                   // Os.sysconf(_SC_PAGESIZE)
    val sdkInt: Int,
    val androidRelease: String,
    val kernelRelease: String,            // Os.uname().release
    val lib: LibFacts,
    val firmware: FirmwareFacts,
    val filesDirLength: Int,              // length of the longest path the arguments file will name
    val freeBytes: Long,                  // usable bytes in the app's files dir
    val storeBudgetMb: Long,
    val totalMem: Long,
    val availMem: Long,
    val lowRamDevice: Boolean,
    val powerSave: Boolean,
    val notificationsAllowed: Boolean,
    val cpus: Int,
    val abis32: List<String> = emptyList(),   // Build.SUPPORTED_32_BIT_ABIS
)

data class LibFacts(
    val path: String,
    val exists: Boolean,
    val executable: Boolean,
    val size: Long,
    val elf: String,          // "ok" or why not (ElfCheck.read)
    val trailer: Boolean,     // the kernel image is appended ("NUIMAGE1" trailer)
)

data class FirmwareFacts(
    val state: String,        // "installed", "importable", "missing", "damaged"
    val rom: String,
    val detail: String,       // what is missing or damaged; the import's source
    val bytesNeeded: Long,    // for "importable": what the import writes
)

object Checks {
    const val NEWEST_TESTED_SDK = 36
    const val MIN_KERNEL_MAJOR = 4
    const val MIN_KERNEL_MINOR = 17      // MAP_FIXED_NOREPLACE (the nucleus's reservation: the translator)
    const val MIN_KERNEL32_MAJOR = 3
    const val MIN_KERNEL32_MINOR = 17    // memfd_create (native ARM32; hrt_cpu.c emulates MAP_FIXED_NOREPLACE before 4.17)
    const val MIN_SDK = 29
    const val MAX_PATH = 119             // romload.h keeps 120 characters per path
    const val MB = 1L shl 20

    fun evaluate(f: Facts): List<Check> = listOf(
        cpu(f), pageSize(f), android(f), kernel(f), lib(f), firmware(f), paths(f), storage(f), memory(f), power(f),
        notifications(f),
    )

    fun canBoot(list: List<Check>) = list.none { it.level == Level.ERROR }

    private fun check(id: String, title: Int, level: Level, detail: String, fix: Int = 0) = Check(id, tr(title), level, detail, if (fix == 0) "" else tr(fix))

    fun cpu(f: Facts): Check {
        val has64 = "arm64-v8a" in f.abis64
        val primary = f.supportedAbis.firstOrNull() ?: "?"
        fun c(l: Level, detail: String, fix: Int = 0) = check("cpu", R.string.chk_cpu, l, detail, fix)
        return when {
            // a 32-bit-only phone (an armv7 CPU, or 32-bit Android on an arm64 CPU): the 808's code runs natively
            // a 32-bit Linux kernel (uname "armv7l"; an arm64 kernel says "aarch64" or "armv8l", S23 2026-12-02) keeps user space
            // below 0xC0000000, the 32-bit program is linked at 0xD0000000 [inferred: android/hacks.md "32-bit phones"]
            !has64 && primary == "armeabi-v7a" && f.osArch == "armv7l" -> c(Level.ERROR, tr(R.string.cpu_32kernel, f.osArch), R.string.cpu_32kernel_fix)
            !has64 && primary == "armeabi-v7a" -> c(Level.OK, tr(R.string.cpu_32ok, "armeabi-v7a, ${f.osArch}", f.cpus))
            !has64 -> c(Level.ERROR, tr(R.string.cpu_none, f.supportedAbis.joinToString()), R.string.cpu_arm)
            primary != "arm64-v8a" -> c(Level.ERROR, tr(R.string.cpu_bridge, primary), R.string.cpu_arm)
            !f.is64BitProcess -> c(Level.ERROR, tr(R.string.cpu_not64), R.string.fix_reinstall)
            else -> c(Level.OK, tr(R.string.cpu_ok, "arm64-v8a (${f.osArch})", f.cpus))
        }
    }

    fun pageSize(f: Facts): Check = if (f.pageSize == 4096L) check("pagesize", R.string.chk_pages, Level.OK, "4 KB")
        else check("pagesize", R.string.chk_pages, Level.ERROR, tr(R.string.pages_bad, f.pageSize / 1024), R.string.pages_fix)

    fun android(f: Facts): Check = "${f.androidRelease} (API ${f.sdkInt})".let { v -> when {
        f.sdkInt < MIN_SDK -> check("android", R.string.chk_android, Level.ERROR, tr(R.string.android_old, v))
        f.sdkInt > NEWEST_TESTED_SDK -> check("android", R.string.chk_android, Level.WARN, tr(R.string.android_new, v))
        else -> check("android", R.string.chk_android, Level.OK, "Android $v")
    } }

    /** "5.15.123-android14-11-g..." -> (5, 15); null if it does not start with two numbers */
    fun kernelVersion(release: String): Pair<Int, Int>? {
        val m = Regex("""^(\d+)\.(\d+)""").find(release) ?: return null
        return m.groupValues[1].toInt() to m.groupValues[2].toInt()
    }

    fun kernel(f: Facts): Check {
        val v = kernelVersion(f.kernelRelease)
        fun below(maj: Int, min: Int) = v != null && (v.first < maj || (v.first == maj && v.second < min))
        val old = below(MIN_KERNEL_MAJOR, MIN_KERNEL_MINOR)
        val can32 = f.abis32.any { it == "armeabi-v7a" }
        fun c(l: Level, detail: String) = check("kernel", R.string.chk_kernel, l, detail)
        return when {
            v == null -> c(Level.WARN, tr(R.string.kernel_unknown, f.kernelRelease))
            below(MIN_KERNEL32_MAJOR, MIN_KERNEL32_MINOR) -> c(Level.ERROR, tr(R.string.kernel_old, f.kernelRelease, "3.17"))
            old && can32 -> c(Level.OK, tr(R.string.kernel_32, f.kernelRelease))
            old -> c(Level.ERROR, tr(R.string.kernel_old, f.kernelRelease, "4.17"))
            else -> c(Level.OK, f.kernelRelease)
        }
    }

    fun lib(f: Facts): Check {
        val l = f.lib
        val name = java.io.File(l.path).name
        fun c(v: Level, detail: String, fix: Int = 0) = check("lib", R.string.chk_program, v, detail, fix)
        return when {
            !l.exists -> c(Level.ERROR, tr(R.string.lib_missing, name), R.string.lib_missing_fix)
            !l.executable -> c(Level.ERROR, tr(R.string.lib_damaged, name), R.string.fix_reinstall)
            l.elf != "ok" -> c(Level.ERROR, tr(R.string.lib_damaged, name), R.string.fix_reinstall)
            !l.trailer && name != "libsymbian32.so" -> c(Level.ERROR, tr(R.string.lib_damaged, name), R.string.fix_reinstall)
            else -> c(Level.OK, tr(R.string.lib_ok, l.size / MB))
        }
    }

    fun firmware(f: Facts): Check {
        val fw = f.firmware
        fun c(v: Level, detail: String, fix: Int = 0) = check("firmware", R.string.chk_firmware, v, detail, fix)
        return when (fw.state) {
            "installed" -> c(Level.OK, fw.rom)
            "importable" -> c(Level.WARN, if (fw.detail == AssetSource.WHERE) tr(R.string.fw_unpacking) else tr(R.string.fw_waiting, fw.detail))
            "damaged" -> c(Level.ERROR, tr(R.string.fw_incomplete, fw.detail), R.string.fw_add)
            else -> c(Level.ERROR, tr(R.string.fw_none), R.string.fw_add)
        }
    }

    fun paths(f: Facts): Check = if (f.filesDirLength <= MAX_PATH) check("paths", R.string.chk_paths, Level.OK, "${f.filesDirLength} / $MAX_PATH")
        else check("paths", R.string.chk_paths, Level.ERROR, tr(R.string.paths_long, f.filesDirLength, MAX_PATH), R.string.paths_fix)

    fun storage(f: Facts): Check {
        val need = (if (f.firmware.state == "importable") f.firmware.bytesNeeded else 0) + 200 * MB
        val free = f.freeBytes / MB
        fun c(v: Level, detail: String) = check("storage", R.string.chk_storage, v, detail)
        return when {
            f.freeBytes < need -> c(Level.ERROR, tr(R.string.space_low, free, need / MB))
            f.freeBytes < need + f.storeBudgetMb * MB -> c(Level.WARN, tr(R.string.space_short, free))
            else -> c(Level.OK, tr(R.string.space_ok, free))
        }
    }

    fun memory(f: Facts): Check = when {
        f.totalMem in 1 until 2048 * MB -> check("memory", R.string.chk_memory, Level.ERROR, tr(R.string.mem_low, f.totalMem / MB))
        f.lowRamDevice || f.availMem in 1 until 1024 * MB -> check("memory", R.string.chk_memory, Level.WARN, tr(R.string.mem_tight, f.availMem / MB))
        else -> check("memory", R.string.chk_memory, Level.OK, tr(R.string.mem_ok, f.totalMem / MB, f.availMem / MB))
    }

    fun power(f: Facts): Check = if (f.powerSave) check("power", R.string.chk_saver, Level.WARN, tr(R.string.saver_on))
        else check("power", R.string.chk_saver, Level.OK, tr(R.string.off))

    fun notifications(f: Facts): Check = if (f.notificationsAllowed) check("notify", R.string.chk_notify, Level.OK, tr(R.string.notify_ok))
        else check("notify", R.string.chk_notify, Level.INFO, tr(R.string.notify_off))
}

/** the nucleus's refusals: exit status = EXIT_BASE + index (src/hosted/nucleus/nu_check.h, NU_CHECK_*) */
object NucleusCodes {
    const val EXIT_BASE = 100
    val NAMES = arrayOf(
        "ok", "pagesize", "no-pagesz", "no-fp", "reserve", "view", "memfd", "image", "execmem", "thread", "signal", "jit",
        "store",
    )

    fun name(exit: Int): String? = (exit - EXIT_BASE).takeIf { it in 1 until NAMES.size }?.let { NAMES[it] }

    /** what a person reads for a refusal, and what they can do */
    fun explain(name: String): Pair<String, String> {
        val report = tr(R.string.nu_fix_report)
        return when (name) {
            "pagesize" -> tr(R.string.nu_pagesize) to tr(R.string.pages_fix)
            "no-pagesz" -> tr(R.string.nu_start) to tr(R.string.fix_reinstall)
            "no-fp" -> tr(R.string.nu_fp) to tr(R.string.nu_fix_none)
            "reserve" -> tr(R.string.nu_reserve) to tr(R.string.nu_fix_tools)
            "view" -> tr(R.string.nu_view) to report
            "memfd" -> tr(R.string.nu_memfd) to report
            "image" -> tr(R.string.lib_damaged, "NUIMAGE1") to tr(R.string.fix_reinstall)
            "execmem" -> tr(R.string.nu_execmem) to report
            "thread" -> tr(R.string.nu_thread) to report
            "signal" -> tr(R.string.nu_signal) to report
            "jit" -> tr(R.string.nu_jit) to report
            "store" -> tr(R.string.nu_store) to tr(R.string.nu_fix_clear)
            else -> tr(R.string.nu_unknown, name) to report
        }
    }
}
