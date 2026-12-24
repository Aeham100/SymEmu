// Ball.kt: what the user chose for the Floating Ball, and where it may be. Pure Kotlin (unit-tested); BallView.kt draws it.
package com.symemu.android

import org.json.JSONObject
import java.io.File
import java.io.IOException

enum class BallIcon(val label: Int, val image: Int) {
    PHONE(R.string.phone, R.drawable.ic_running), RING(R.string.icon_ring, R.drawable.ic_ball), HOME(R.string.home, R.drawable.ic_home)
}

/** a place of the ball: how far along the free width and height it is, 0 to 1. So it stays on the screen whatever its size */
data class Spot(val x: Float, val y: Float) {
    /** its left upper corner, with `room` for it between the system bars */
    fun left(room: Box, size: Int) = room.left + ((room.width - size).coerceAtLeast(0) * x + 0.5f).toInt()
    fun top(room: Box, size: Int) = room.top + ((room.height - size).coerceAtLeast(0) * y + 0.5f).toInt()

    companion object {
        fun of(left: Int, top: Int, room: Box, size: Int) = Spot(part(left - room.left, room.width - size), part(top - room.top, room.height - size))
        private fun part(n: Int, of: Int) = if (of <= 0) 0f else (n.toFloat() / of).coerceIn(0f, 1f)
    }
}

data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) { val width get() = right - left; val height get() = bottom - top }

data class Ball(
    val on: Boolean = true,
    val icon: BallIcon = BallIcon.PHONE,
    val size: Int = 52,                     // dp
    val opacity: Int = 80,                  // percent
    val vibrate: Boolean = true,
    val inPhone: Boolean = true,            // also over a running phone's screen
    val outside: Boolean = false,           // also over other apps: needs Android's permission
    /** goes to the nearer edge when it is let go */
    val edge: Boolean = true,
    val tall: Spot = TALL, val wide: Spot = WIDE,
    /** the user chose the upright place. Until then it is on the side where the language's lines end, so it covers less */
    val placed: Boolean = false,
) {
    fun spot(isWide: Boolean, rtl: Boolean = false) = if (isWide) wide else if (rtl && !placed) tall.copy(x = 1f - tall.x) else tall

    /** the ball was let go here */
    fun moved(isWide: Boolean, to: Spot): Ball {
        val s = if (edge) to.copy(x = if (to.x < 0.5f) 0f else 1f) else to
        return if (isWide) copy(wide = s) else copy(tall = s, placed = true)
    }

    fun toEdge(right: Boolean) = (if (right) 1f else 0f).let { copy(edge = true, tall = tall.copy(x = it), wide = wide.copy(x = it), placed = true) }
    fun reset() = copy(edge = true, tall = TALL, wide = WIDE, placed = false)

    fun json(): String = JSONObject().put("on", on).put("icon", icon.name).put("size", size).put("opacity", opacity).put("vibrate", vibrate)
        .put("in_phone", inPhone).put("outside", outside).put("edge", edge).put("tall_x", tall.x.toDouble()).put("tall_y", tall.y.toDouble())
        .put("wide_x", wide.x.toDouble()).put("wide_y", wide.y.toDouble()).put("placed", placed).toString(1)

    companion object {
        val SIZES = listOf(46 to R.string.small, 52 to R.string.medium, 64 to R.string.large)
        val OPACITIES = listOf(100, 80, 60, 40)
        /** upright: at the right edge, beside a heading of the first screen, above the keys of a running phone; lying: at the left edge, where the keys are not */
        val TALL = Spot(1f, 0.27f)
        val WIDE = Spot(0f, 0.6f)

        fun parse(s: String): Ball = try {
            val o = JSONObject(s); val d = Ball()
            fun at(n: String, d: Float) = o.optDouble(n, d.toDouble()).toFloat().let { if (it in 0f..1f) it else d }
            Ball(o.optBoolean("on", d.on), BallIcon.entries.find { it.name == o.optString("icon") } ?: d.icon, o.optInt("size", d.size).coerceIn(SIZES.first().first, SIZES.last().first),
                o.optInt("opacity", d.opacity).coerceIn(OPACITIES.last(), 100), o.optBoolean("vibrate", d.vibrate), o.optBoolean("in_phone", d.inPhone), o.optBoolean("outside", d.outside),
                o.optBoolean("edge", d.edge), Spot(at("tall_x", TALL.x), at("tall_y", TALL.y)), Spot(at("wide_x", WIDE.x), at("wide_y", WIDE.y)), o.optBoolean("placed", d.placed))
        } catch (e: Exception) { Ball() }
    }
}

/** a file and not Android's preferences: the app's process and the running phone's both read and write it, and each has to see
 *  what the other one wrote */
class BallFile(dir: File) {
    private val file = File(dir, "ball.json")
    fun read(): Ball = try { Ball.parse(file.readText()) } catch (e: IOException) { Ball() }

    @Synchronized fun change(f: (Ball) -> Ball): Ball {
        val b = f(read())
        try {
            val t = File(file.path + ".new")
            t.writeText(b.json())
            t.renameTo(file)
        } catch (e: IOException) { }            // a full disk: the ball works, its place is forgotten
        return b
    }
}
