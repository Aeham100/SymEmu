// Look.kt: the theme and the language the user chose. Android keeps both per app where it can (the theme since Android 12, the
// language since 13, where it is also in Android's own settings); before that the app keeps them and puts them over the system's
// configuration of every screen. No UI library is needed for either.
package com.symemu.android

import android.app.Activity
import android.app.Application
import android.app.LocaleManager
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import java.util.Locale

enum class Theme(val id: String, val label: Int) { SYSTEM("system", R.string.system_default), LIGHT("light", R.string.theme_light), DARK("dark", R.string.theme_dark) }

object Look {
    /** tag -> the language's own name. res/xml/locales.xml has the same tags (tests/symemu_strings_test.py) */
    val LANGUAGES = linkedMapOf(
        "en" to "English", "ar" to "العربية", "es" to "Español", "fr" to "Français", "de" to "Deutsch", "it" to "Italiano",
        "pt-PT" to "Português", "pt-BR" to "Português (Brasil)", "ru" to "Русский", "tr" to "Türkçe", "fa" to "فارسی", "hi" to "हिन्दी",
        "zh-Hans" to "简体中文", "zh-Hant" to "繁體中文", "ja" to "日本語", "ko" to "한국어", "id" to "Bahasa Indonesia", "vi" to "Tiếng Việt",
        "pl" to "Polski", "uk" to "Українська")

    private fun prefs(c: Context) = c.getSharedPreferences("look", Context.MODE_PRIVATE)
    private val nightByAndroid = Build.VERSION.SDK_INT >= 31
    private val localeByAndroid = Build.VERSION.SDK_INT >= 33

    fun theme(c: Context): Theme = prefs(c).getString("theme", null).let { id -> Theme.entries.find { it.id == id } ?: Theme.SYSTEM }

    fun setTheme(c: Context, t: Theme) {
        prefs(c).edit().putString("theme", t.id).commit()
        applyTheme(c, t)
    }

    private fun applyTheme(c: Context, t: Theme) {
        if (Build.VERSION.SDK_INT >= 31) c.getSystemService(UiModeManager::class.java).setApplicationNightMode(when (t) {
            Theme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO; Theme.LIGHT -> UiModeManager.MODE_NIGHT_NO; Theme.DARK -> UiModeManager.MODE_NIGHT_YES })
    }

    /** the chosen language's tag, "" for the phone's own */
    fun language(c: Context): String =
        if (Build.VERSION.SDK_INT >= 33) c.getSystemService(LocaleManager::class.java).applicationLocales.let { if (it.isEmpty) "" else known(it[0]) }
        else prefs(c).getString("language", "") ?: ""

    fun setLanguage(c: Context, tag: String) {
        prefs(c).edit().putString("language", tag).commit()
        if (Build.VERSION.SDK_INT >= 33) c.getSystemService(LocaleManager::class.java).applicationLocales = if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList(locale(tag))
        else words(c)
    }

    /** for "en" alone some Androids take their test language en-XC, whose texts are full of invisible marks */
    private fun locale(tag: String): Locale = if (tag == "en") Locale.US else Locale.forLanguageTag(tag)

    /** the app's tag for a locale Android gives ("zh-CN" and "zh-Hans-CN" are "zh-Hans") */
    private fun known(l: Locale): String = LANGUAGES.keys.firstOrNull { it == l.toLanguageTag() }
        ?: LANGUAGES.keys.firstOrNull { Locale.forLanguageTag(it).let { k -> k.language == l.language && (k.script.isEmpty() || k.script == l.script) } } ?: l.toLanguageTag()

    /** what the app itself puts over the system's configuration, null when Android does it all */
    fun over(c: Context): Configuration? {
        val t = if (nightByAndroid) Theme.SYSTEM else theme(c)
        val l = if (localeByAndroid) "" else language(c)
        return if (t == Theme.SYSTEM && l.isEmpty()) null else config(t, l)
    }

    /** all that is chosen, for what is not one of the app's screens */
    fun chosen(c: Context) = config(theme(c), language(c))

    private fun config(t: Theme, l: String) = Configuration().apply {
        fontScale = 0f              // not ours to set
        if (t != Theme.SYSTEM) uiMode = if (t == Theme.DARK) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        if (l.isNotEmpty()) { val loc = locale(l); setLocales(LocaleList(loc)); setLayoutDirection(loc) }
    }

    /** changes whenever a screen made earlier no longer looks as chosen */
    fun stamp(c: Context) = theme(c).id + "/" + language(c)

    /** the app's words from here on */
    fun words(c: Context) {
        val app = c.applicationContext ?: c
        val o = over(app)
        use(if (o == null) app.resources else app.createConfigurationContext(o).resources)
        dates(app)
    }

    /** dates and sizes, which Android writes in the process's default language. Before 13 Android sets that back to the system's
     *  whenever it opens a screen, so every screen says it again */
    fun dates(c: Context) {
        if (!localeByAndroid) LocaleList.setDefault(if (language(c).isEmpty()) Resources.getSystem().configuration.locales else LocaleList(locale(language(c))))
    }
    fun use(r: Resources) { Text.lookup = { r.getString(it) } }

    /** the first start of a process: Android may have lost the theme (a restored backup), or learnt languages in an update */
    fun start(c: Context) {
        val p = prefs(c)
        val t = theme(c)
        if (nightByAndroid && t != Theme.SYSTEM) applyTheme(c, t)
        if (localeByAndroid && !p.getBoolean("moved", false)) {
            val l = p.getString("language", "") ?: ""
            p.edit().putBoolean("moved", true).commit()
            if (l.isNotEmpty() && language(c).isEmpty()) setLanguage(c, l)
        }
        words(c)
    }

    /** the old look of a screen, which fades away over the new one */
    var last: Bitmap? = null
    fun remember(a: Activity) {
        val v = a.window.decorView
        last = if (v.width <= 0 || v.height <= 0) null else try { Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) } } catch (e: Throwable) { null }
    }
}

class App : Application() {
    private var ball: BallOutside? = null
    override fun onCreate() { super.onCreate(); Look.start(this); ball = BallOutside(this).also { it.start() } }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); Look.words(this); ball?.turned() }
}

/** every screen: the chosen theme and language, also when they change while it waits behind another one */
abstract class LookActivity : Activity() {
    private var stamp = ""
    private var ball: BallInside? = null

    /** a running phone's picture is on this screen */
    protected open val phoneShows get() = false

    /** the Floating Ball as the settings want it now */
    fun showBall() { (ball ?: BallInside(this).also { ball = it }).refresh(phoneShows) }

    /** the Back key closes the ball's menu first */
    protected fun ballTakes(e: KeyEvent): Boolean {
        if (e.keyCode != KeyEvent.KEYCODE_BACK || ball?.open != true) return false
        if (e.action == KeyEvent.ACTION_UP) ball?.close()
        return true
    }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean = ballTakes(e) || super.dispatchKeyEvent(e)

    /** changes the theme or the language. Newer Androids make the screen again themselves, when anything changes on it */
    fun restyle(f: () -> Unit) {
        Look.remember(this)
        f()
        if (stamp == Look.stamp(this)) { Look.last = null; return }         // chosen again
        window.decorView.postDelayed({ if (!isDestroyed && !isFinishing && stamp != Look.stamp(this)) recreate() }, if (Build.VERSION.SDK_INT >= 31) 400 else 0)
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        Look.over(base)?.let { applyOverrideConfiguration(it) }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        stamp = Look.stamp(this)
        Look.use(resources)
        Look.dates(this)
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); Look.dates(this) }

    override fun onPostCreate(saved: Bundle?) {
        super.onPostCreate(saved)
        val old = Look.last ?: return
        Look.last = null
        val root = window.decorView as? ViewGroup ?: return
        val v = ImageView(this).apply { setImageBitmap(old); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        root.addView(v, ViewGroup.LayoutParams(-1, -1))
        v.animate().alpha(0f).setDuration(280).withEndAction { root.removeView(v) }.start()
    }

    override fun onResume() {
        super.onResume()
        Look.use(resources)
        Look.dates(this)
        if (stamp != Look.stamp(this)) recreate() else showBall()
    }
}
