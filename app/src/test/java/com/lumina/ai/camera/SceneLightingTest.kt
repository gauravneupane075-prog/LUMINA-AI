package com.lumina.ai.camera

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SceneLightingTest {
    private fun frame(w: Int, h: Int, f: (Int) -> Int): ByteBuffer {
        val b = ByteArray(w * h) { f(it).toByte() }
        return ByteBuffer.wrap(b)
    }

    private fun stats(buf: ByteBuffer, w: Int, h: Int) = computeLumaStats(buf, w, h, w, 1)!!

    @Test fun darkFrameIsLowLight() {
        val s = stats(frame(64, 64) { 20 }, 64, 64)
        assertEquals(Lighting.LOW_LIGHT, classifyLighting(s))
    }

    @Test fun brightFrameIsBright() {
        val s = stats(frame(64, 64) { 180 }, 64, 64)
        assertEquals(Lighting.BRIGHT, classifyLighting(s))
    }

    @Test fun midFrameIsBalanced() {
        val s = stats(frame(64, 64) { 110 }, 64, 64)
        assertEquals(Lighting.BALANCED, classifyLighting(s))
    }

    @Test fun halfBlackHalfWhiteIsHighContrast() {
        val s = stats(frame(64, 64) { if (it % 64 < 32) 0 else 255 }, 64, 64)
        assertNotNull(s)
        assertEquals(Lighting.HIGH_CONTRAST, classifyLighting(s))
    }

    @Test fun emptyBufferGivesNull() {
        assertEquals(null, computeLumaStats(ByteBuffer.allocate(0), 64, 64, 64, 1))
    }

    @Test fun smootherNeedsFourMatchingFrames() {
        val sm = LightingSmoother(4)
        repeat(3) { assertEquals(Lighting.UNKNOWN, sm.update(Lighting.BRIGHT)) }
        assertEquals(Lighting.BRIGHT, sm.update(Lighting.BRIGHT))
    }

    @Test fun smootherIgnoresSingleFlicker() {
        val sm = LightingSmoother(4)
        repeat(4) { sm.update(Lighting.BALANCED) }
        sm.update(Lighting.LOW_LIGHT)
        assertEquals(Lighting.BALANCED, sm.update(Lighting.BALANCED))
    }
}
