package com.symemu.android

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TextTest {
    private val before = Text.lookup
    @Before fun words() { Text.lookup = { if (it == 1) "تعذّر تشغيل %1\$s" else "%1\$s cannot start" } }
    @After fun back() { Text.lookup = before }

    @Test fun `a latin name in an arabic sentence keeps its own order`() {
        assertEquals("تعذّر تشغيل \u2066808 PureView\u2069", tr(1, "808 PureView"))
        assertEquals("تعذّر تشغيل 35%", tr(1, "35%"))
        assertEquals("تعذّر تشغيل ملف", tr(1, "ملف"))
        assertEquals("تعذّر تشغيل 7", tr(1, 7))
        assertEquals("808 PureView cannot start", tr(2, "808 PureView"))
    }
}
