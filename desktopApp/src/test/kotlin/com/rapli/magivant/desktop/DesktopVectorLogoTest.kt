package com.rapli.magivant.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DesktopVectorLogoTest {
    @Test
    fun loadsAndroidVectorXmlAsImageVector() {
        val vector = loadMagivantLogoVector()
        assertNotNull(vector)
        vector!!
        assertEquals(512f, vector.viewportWidth)
        assertEquals(512f, vector.viewportHeight)
        assertEquals(10, vector.root.size)
    }

    @Test
    fun loadsAndroidVectorXmlAsWindowIconPainter() {
        val painter = loadMagivantWindowIconPainter()
        assertNotNull(painter)
    }
}
