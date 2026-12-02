package com.lumina.ai.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatElapsedTest {
    @Test fun formats() {
        assertEquals("00:00", formatElapsed(0))
        assertEquals("01:15", formatElapsed(75))
        assertEquals("10:00", formatElapsed(600))
        assertEquals("00:00", formatElapsed(-5))
    }
}
