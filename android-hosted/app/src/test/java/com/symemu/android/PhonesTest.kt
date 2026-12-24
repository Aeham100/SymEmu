package com.symemu.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhonesTest : Words() {
    /** the home screen shows only phones an engine runs, and each says what is known and where its package is made */
    @Test fun theHomeScreensPhones() {
        val l = Phones.SHOWN.map { Phones.find(it) }
        assertTrue(l.all { it != null }); assertEquals(11, l.size)
        for (m in l.filterNotNull()) { assertTrue(m.name, m.proof.short.isNotEmpty() && m.way.isNotEmpty()); assertEquals(m.name, m.core == Core.EKA1, m.way == tr(R.string.builder)) }
        assertEquals(setOf("nokia-5230-rm588", "nokia-n97-rm505"), l.filterNotNull().filter { it.proof == Proof.DRAFT }.map { it.id }.toSet())
    }

    @Test fun catalogue() {
        assertEquals(Phones.all.size, Phones.all.map { it.id }.toSet().size)
        assertEquals(Phones.all.size, Phones.all.map { it.name }.toSet().size)
        assertEquals(1, Phones.all.count { it.core == Core.HOSTED })
        assertEquals(listOf(Phones.OPEN), Phones.all.filter { !it.needsFirmware }.map { it.id })
        for (m in Phones.all) assertTrue(m.id, m.width in 176..800 && m.height in 200..640 && m.name.startsWith(m.maker) || m.id == Phones.OPEN)
        // a draft says what is wrong with it; only a run on an Android device makes a phone "Runs on Android"
        for (m in Phones.all.filter { it.proof == Proof.DRAFT }) assertTrue(m.id, m.note.isNotEmpty())
        assertEquals(listOf(Phones.N808), Phones.all.filter { it.proof == Proof.ANDROID }.map { it.id })
    }

    @Test fun saveStatesOnlyWhereTheEngineCan() {
        assertTrue(Phones.find("nokia-n95-8gb-rm320")!!.saveStates)
        for (id in listOf("ngage", "nokia-n8-rm596", Phones.N808)) assertFalse(id, Phones.find(id)!!.saveStates)
    }

    @Test fun numericKeypadKeepsItsColumns() {
        val rows = KeypadLayout.rows(Pad.NUMERIC, setOf("1", "3", "5", "star", "lsk"))
        assertEquals(listOf(listOf("lsk", "", ""), listOf("1", "", "3"), listOf("", "5", ""), listOf("star", "", "")), rows.map { r -> r.map { it.name } })
    }

    @Test fun keyboardsCloseUp() {
        val rows = KeypadLayout.rows(Pad.QWERTY, setOf("q", "e", "star", "1", "enter"))
        assertEquals(listOf(listOf("1", "star"), listOf("q", "e"), listOf("enter")), rows.map { r -> r.map { it.name } })
        assertTrue(KeypadLayout.rows(Pad.QWERTY, emptySet()).isEmpty())
        assertEquals(listOf("esc", "tab", "left", "up", "right", "down"), KeypadLayout.rows(Pad.QWERTY, KeypadLayout.PC_KEYS.keys)[0].map { it.name })
        assertEquals(listOf("power" to "Power", "volup" to "Volume up"), KeypadLayout.extras(setOf("volup", "power", "q")))
    }
}
