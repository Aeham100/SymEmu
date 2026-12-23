// Keypad.kt: the on-screen keys. KeypadLayout is the pure part (unit-tested): which keys a phone's keypad has, row by row.
// A key is named after what it does ("lsk", "call", "5"); the phone package says which QEMU key that is. Keys the phone
// does not have leave a gap in the numeric block (so that the digits stay where fingers expect them) and close up elsewhere.
package com.symemu.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.graphics.Rect

data class PadKey(val name: String, val label: String, val sub: String = "", val weight: Float = 1f, val spoken: String = label)

object KeypadLayout {
    private val LSK = PadKey("lsk", "—", spoken = "Left softkey")
    private val RSK = PadKey("rsk", "—", spoken = "Right softkey")
    private val UP = PadKey("up", "▲", spoken = "Up")
    private val DOWN = PadKey("down", "▼", spoken = "Down")
    private val LEFT = PadKey("left", "◀", spoken = "Left")
    private val RIGHT = PadKey("right", "▶", spoken = "Right")
    private val OK = PadKey("ok", "●", spoken = "Select")
    private val CALL = PadKey("call", "Call")
    private val END = PadKey("end", "End")
    private val MENU = PadKey("menu", "Menu")
    private val EDIT = PadKey("edit", "Edit", "abc")
    private val CLEAR = PadKey("clear", "C", spoken = "Clear")
    private val GAP = PadKey("", "")

    private val DIGITS = listOf(
        listOf(PadKey("1", "1"), PadKey("2", "2", "abc"), PadKey("3", "3", "def")),
        listOf(PadKey("4", "4", "ghi"), PadKey("5", "5", "jkl"), PadKey("6", "6", "mno")),
        listOf(PadKey("7", "7", "pqrs"), PadKey("8", "8", "tuv"), PadKey("9", "9", "wxyz")),
        listOf(PadKey("star", "*", spoken = "Star"), PadKey("0", "0"), PadKey("hash", "#", spoken = "Hash")),
    )
    private val NUMERIC = listOf(listOf(LSK, UP, RSK), listOf(LEFT, OK, RIGHT), listOf(CALL, DOWN, END), listOf(MENU, EDIT, CLEAR)) + DIGITS

    private fun letters(s: String) = s.map { PadKey(it.toString(), it.toString()) }
    private val QWERTY = listOf(
        listOf(LSK, PadKey("cmd1", "1st", spoken = "Command button 1"), PadKey("cmd2", "2nd", spoken = "Command button 2"),
            PadKey("cmd3", "3rd", spoken = "Command button 3"), PadKey("cmd4", "4th", spoken = "Command button 4"), CALL, MENU, UP, END, RSK),
        listOf(PadKey("esc", "Esc"), PadKey("tab", "Tab"), LEFT, OK, RIGHT, DOWN),
        (1..9).map { PadKey("$it", "$it") } + PadKey("0", "0") + PadKey("star", "*", spoken = "Star") + PadKey("hash", "#", spoken = "Hash"),
        letters("qwertyuiop"),
        letters("asdfghjkl"),
        listOf(PadKey("shift", "⇧", weight = 1.4f, spoken = "Shift")) + letters("zxcvbnm") + PadKey("clear", "⌫", weight = 1.4f, spoken = "Backspace"),
        listOf(PadKey("ctrl", "Ctrl", weight = 1.3f), PadKey("fn", "Fn", weight = 1.3f), PadKey("comma", ","), PadKey("space", "space", weight = 4f),
            PadKey("dot", "."), PadKey("enter", "↵", weight = 1.6f, spoken = "Enter")),
    )
    private val FRONT = listOf(listOf(CALL, MENU, LEFT, UP, OK, DOWN, RIGHT, CLEAR, END))

    /** keys that go into the emulator's menu instead of the keypad */
    val EXTRA = linkedMapOf("power" to "Power", "lock" to "Lock", "volup" to "Volume up", "voldown" to "Volume down", "camera" to "Camera",
        "camera-half" to "Camera (half press)", "multimedia" to "Multimedia", "gallery" to "Gallery", "play" to "Play", "stop" to "Stop",
        "prev" to "Previous track", "next" to "Next track", "music" to "Music", "radio" to "Radio", "side" to "Side key",
        "jogup" to "Jog dial up", "jogdown" to "Jog dial down", "jogpress" to "Jog dial press", "keylock" to "Key lock",
        "app1" to "Application key 1", "app2" to "Application key 2", "app3" to "Application key 3", "app4" to "Application key 4",
        "app5" to "Application key 5", "app6" to "Application key 6", "app7" to "Application key 7", "app8" to "Application key 8")

    fun rows(pad: Pad, has: Set<String>): List<List<PadKey>> = when (pad) {
        Pad.NUMERIC -> NUMERIC.map { r -> r.map { if (it.name in has) it else GAP } }.filter { r -> r.any { it.name.isNotEmpty() } }
        Pad.QWERTY -> QWERTY.map { r -> r.filter { it.name in has } }.filter { it.isNotEmpty() }.let { r ->
            // no phone keys on top: the lone up key joins the other arrows
            if (r.size < 2 || r[0] != listOf(UP) || LEFT !in r[1]) r
            else listOf(r[1].flatMap { if (it == LEFT) listOf(LEFT, UP) else listOf(it) }) + r.drop(2)
        }
        Pad.FRONT -> FRONT.map { r -> r.filter { it.name in has } }.filter { it.isNotEmpty() }
    }

    fun extras(has: Set<String>) = EXTRA.filterKeys { it in has }.toList()

    /** the open-source ROM and the hardware keyboard send plain PC keys */
    val PC_KEYS: Map<String, String> = (('a'..'z') + ('0'..'9')).associate { "$it" to "$it" } + mapOf("up" to "up", "down" to "down",
        "left" to "left", "right" to "right", "space" to "spc", "enter" to "ret", "clear" to "backspace", "shift" to "shift", "ctrl" to "ctrl",
        "esc" to "esc", "tab" to "tab", "comma" to "comma", "dot" to "dot")
}

@SuppressLint("ViewConstructor")
class KeypadView(ctx: Context, private val rows: List<List<PadKey>>, private val haptics: Boolean, private val send: (String, Boolean) -> Unit) : View(ctx) {
    private class Spot(val key: PadKey, val r: RectF)
    private var spots: List<Spot> = emptyList()
    private val held = HashMap<Int, Spot>()                 // finger -> key: two keys at once work (games)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val density = resources.displayMetrics.density

    init { isFocusable = false; contentDescription = "Phone keys" }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        releaseAll()
        val gap = 3 * density
        val rh = h.toFloat() / maxOf(1, rows.size)
        spots = rows.flatMapIndexed { y, r ->
            val total = r.sumOf { it.weight.toDouble() }.toFloat()
            var x = 0f
            r.map { k ->
                val kw = w * k.weight / total
                Spot(k, RectF(x + gap, y * rh + gap, x + kw - gap, (y + 1) * rh - gap)).also { x += kw }
            }
        }.filter { it.key.name.isNotEmpty() }
    }

    override fun onDraw(c: Canvas) {
        for (s in spots) {
            val on = held.containsValue(s)
            fill.color = when {
                on -> 0xFF4CC9B0.toInt()
                s.key.name == "call" -> 0xFF1F5A33.toInt()
                s.key.name == "end" -> 0xFF6B2222.toInt()
                s.key.name.length == 1 -> 0xFF2A3238.toInt()
                else -> 0xFF1D2429.toInt()
            }
            val rad = minOf(s.r.height() * 0.3f, 12 * density)
            c.drawRoundRect(s.r, rad, rad, fill)
            ink.color = if (on) 0xFF06231E.toInt() else 0xFFEAF0F2.toInt()
            if (s.key.name == "call" || s.key.name == "end") { handset(c, s.r, s.key.name == "end", ink.color); continue }
            val sub = s.key.sub.isNotEmpty() && s.r.height() > 34 * density
            val size = minOf(s.r.height() * 0.46f, 20 * density, s.r.width() / maxOf(1.6f, s.key.label.length * 0.68f))
            ink.textSize = size
            c.drawText(s.key.label, s.r.centerX(), s.r.centerY() + size * (if (sub) 0.12f else 0.36f), ink)
            if (sub) {
                ink.textSize = size * 0.52f
                ink.color = if (on) 0xFF06231E.toInt() else 0xFF9FADB3.toInt()
                c.drawText(s.key.sub, s.r.centerX(), s.r.centerY() + size * 0.82f, ink)
            }
        }
    }

    /** a receiver: lifted to call, laid down to end */
    private fun handset(c: Canvas, r: RectF, down: Boolean, color: Int) {
        val s = minOf(r.width(), r.height()) * 0.26f
        val dir = if (down) 1f else -1f
        icon.color = color
        icon.strokeWidth = s * 0.42f
        val p = Path()
        p.moveTo(r.centerX() - s * 1.2f, r.centerY() + dir * s * 0.45f)
        p.quadTo(r.centerX(), r.centerY() - dir * s * 0.75f, r.centerX() + s * 1.2f, r.centerY() + dir * s * 0.45f)
        c.drawPath(p, icon)
    }

    private fun at(x: Float, y: Float) = spots.firstOrNull { val g = 4 * density; x >= it.r.left - g && x < it.r.right + g && y >= it.r.top - g && y < it.r.bottom + g }

    private fun press(finger: Int, s: Spot?) {
        val old = held[finger]
        if (old === s) return
        held.remove(finger)
        if (old != null && !held.containsValue(old)) send(old.key.name, false)
        if (s != null) {
            val fresh = !held.containsValue(s)
            held[finger] = s
            if (fresh) {
                send(s.key.name, true)
                if (haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
        }
        invalidate()
    }

    fun releaseAll() { for (f in held.keys.toList()) press(f, null) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> e.actionIndex.let { press(e.getPointerId(it), at(e.getX(it), e.getY(it))) }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {      // sliding over the arrows works like a joystick
                val s = at(e.getX(i), e.getY(i)) ?: continue
                if (held[e.getPointerId(i)]?.key?.name in ARROWS && s.key.name in ARROWS) press(e.getPointerId(i), s)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> press(e.getPointerId(e.actionIndex), null)
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    override fun onDetachedFromWindow() { releaseAll(); super.onDetachedFromWindow() }

    // TalkBack: every key is a button of its own
    private val a11y = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(id: Int): AccessibilityNodeInfo? {
            if (id == HOST_VIEW_ID) return AccessibilityNodeInfo.obtain(this@KeypadView).also { n ->
                onInitializeAccessibilityNodeInfo(n); for (i in spots.indices) n.addChild(this@KeypadView, i)
            }
            val s = spots.getOrNull(id) ?: return null
            val o = IntArray(2).also { getLocationOnScreen(it) }
            return AccessibilityNodeInfo.obtain(this@KeypadView, id).apply {
                setParent(this@KeypadView)
                packageName = context.packageName
                className = "android.widget.Button"
                contentDescription = s.key.spoken
                val r = Rect().also { s.r.round(it) }
                @Suppress("DEPRECATION") setBoundsInParent(r)
                r.offset(o[0], o[1])
                setBoundsInScreen(r)
                isEnabled = true
                isVisibleToUser = true
                isClickable = true
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            }
        }
        override fun performAction(id: Int, action: Int, args: Bundle?): Boolean {
            val s = spots.getOrNull(id) ?: return false
            if (action != AccessibilityNodeInfo.ACTION_CLICK) return false
            send(s.key.name, true)
            postDelayed({ send(s.key.name, false) }, 120)
            return true
        }
    }
    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = a11y

    private companion object { val ARROWS = setOf("up", "down", "left", "right") }
}
