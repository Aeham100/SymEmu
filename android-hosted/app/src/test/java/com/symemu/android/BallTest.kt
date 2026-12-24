package com.symemu.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BallTest {
    private val upright = Box(0, 48, 720, 1380); private val lying = Box(96, 0, 1480, 672)          // between Android's bars
    private fun dir() = File.createTempFile("ball", "").let { it.delete(); it.mkdirs(); it }

    @Test fun itStaysOnTheScreen() {
        for (room in listOf(upright, lying, Box(0, 0, 200, 90), Box(0, 0, 0, 0))) for (size in listOf(92, 104, 128)) for (x in listOf(0f, 0.3f, 1f)) for (y in listOf(0f, 0.45f, 1f)) {
            val s = Spot(x, y); val l = s.left(room, size); val t = s.top(room, size)
            assertTrue("$room $size $s", l >= room.left && t >= room.top && (l + size <= room.right || room.width < size) && (t + size <= room.bottom || room.height < size))
            if (room.width > 300 && room.height > 300) { val b = Spot.of(l, t, room, size); assertEquals(x, b.x, 0.002f); assertEquals(y, b.y, 0.002f) }
        }
        assertEquals(Spot(0f, 1f), Spot.of(-500, 9000, upright, 104))               // dragged beyond the edges
    }

    @Test fun eachOrientationHasItsPlace() {
        val b = Ball().moved(false, Spot(0.2f, 0.1f))
        assertEquals(Spot(0f, 0.1f), b.tall); assertEquals(Ball.WIDE, b.wide)       // to the nearer edge; lying it is where it was
        assertEquals(Spot(1f, 0.9f), b.moved(true, Spot(0.6f, 0.9f)).wide)
        assertEquals(Spot(0.6f, 0.9f), b.copy(edge = false).moved(true, Spot(0.6f, 0.9f)).wide)
        assertEquals(1f, b.toEdge(right = true).tall.x); assertEquals(0.1f, b.toEdge(right = true).tall.y)
        b.copy(edge = false, opacity = 40).reset().let { assertEquals(Ball.TALL, it.tall); assertEquals(Ball.WIDE, it.wide); assertTrue(it.edge); assertEquals(40, it.opacity) }
    }

    /** Arabic and Persian lines start at the right: the first place is at the left there, and only that one */
    @Test fun fromRightToLeft() {
        val b = Ball()
        assertEquals(Spot(0f, Ball.TALL.y), b.spot(false, rtl = true)); assertEquals(Ball.TALL, b.spot(false)); assertEquals(Ball.WIDE, b.spot(true, rtl = true))
        assertEquals(1f, b.toEdge(right = true).spot(false, rtl = true).x)          // chosen: as chosen
        assertEquals(Spot(1f, 0.5f), b.moved(false, Spot(0.9f, 0.5f)).spot(false, rtl = true))
        assertEquals(0f, b.moved(true, Spot(0.9f, 0.5f)).spot(false, rtl = true).x)
        assertEquals(0f, b.toEdge(right = true).reset().spot(false, rtl = true).x)
    }

    /** a running phone's keys take the lower 42 (at most 50) percent upright, and the right part of a lying screen */
    @Test fun theFirstPlaceIsNotOnThePhonesKeys() {
        for (size in Ball.SIZES.map { it.first * 2 }) {
            assertTrue(Ball.TALL.top(upright, size) + size <= 1480 * 0.55)
            assertTrue(Ball.WIDE.left(lying, size) + size < 1480 * 0.45)
        }
    }

    @Test fun everythingIsRemembered() {
        val d = dir()
        try {
            val f = BallFile(d)
            assertEquals(Ball(), f.read())
            assertFalse("over other apps only when the user wants it", f.read().outside)
            val b = Ball(false, BallIcon.RING, 64, 60, false, false, true, false, Spot(0.25f, 0.5f), Spot(0.75f, 1f), true)
            f.change { b }
            assertEquals(b, BallFile(d).read())                                     // as the other process does
            f.change { it.copy(on = true) }; assertEquals(b.copy(on = true), BallFile(d).read())
            for (bad in listOf("", "[]", "{", "{\"size\":\"x\",\"tall_x\":7,\"icon\":\"NONE\"}")) { File(d, "ball.json").writeText(bad); assertEquals(Ball(), f.read()) }
            File(d, "ball.json").writeText("{\"size\":900,\"opacity\":0}"); f.read().let { assertEquals(64, it.size); assertEquals(40, it.opacity) }
        } finally { d.deleteRecursively() }
    }

    @Test fun theMenuHasEveryEntry() =
        assertEquals(listOf("HOME", "START", "BUILDER", "DEVICES", "SETTINGS", "CLOSE"), BallItem.entries.map { it.name })
}
