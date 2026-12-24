// Settings.kt: what the user chose, for both processes (each reads the file when a phone starts)
package com.symemu.android

import android.content.Context

class Settings(ctx: Context) {
    // the running phone's process and the app's both write them: read the file again when the other one changed it
    @Suppress("DEPRECATION")
    private val p = ctx.applicationContext.getSharedPreferences("settings", Context.MODE_MULTI_PROCESS)

    private fun flag(k: String, d: Boolean) = p.getBoolean(k, d)
    private fun set(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()

    var sound get() = flag("sound", true); set(v) = set("sound", v)
    var sharpPixels get() = flag("sharp", true); set(v) = set("sharp", v)
    var haptics get() = flag("haptics", true); set(v) = set("haptics", v)
    var showSpeed get() = flag("speed", false); set(v) = set("speed", v)
    var showKeys get() = flag("keys", true); set(v) = set("keys", v)
    var autoSave get() = flag("autosave", true); set(v) = set("autosave", v)
    var pauseInBackground get() = flag("pause", true); set(v) = set("pause", v)
    /** the keypad's share of the screen in portrait, percent */
    var keypadSize: Int get() = p.getInt("keypad", 42).coerceIn(30, 60); set(v) = p.edit().putInt("keypad", v).apply()
    /** QEMU's memory for translated code, MB */
    var codeCache: Int get() = p.getInt("cache", 256).takeIf { it in CACHES } ?: 256; set(v) = p.edit().putInt("cache", v).apply()
    var lastPhone: String? get() = p.getString("last", null); set(v) = p.edit().putString("last", v).apply()

    /** when a phone was started last, 0: never (or before this was kept) */
    fun usedAt(id: String) = p.getLong("used_$id", 0)
    fun used(id: String) { p.edit().putString("last", id).putLong("used_$id", System.currentTimeMillis()).apply() }

    companion object {
        val KEYPAD_SIZES = listOf(34 to R.string.small, 42 to R.string.medium, 50 to R.string.large)
        val CACHES = listOf(128, 256, 512)
    }
}
