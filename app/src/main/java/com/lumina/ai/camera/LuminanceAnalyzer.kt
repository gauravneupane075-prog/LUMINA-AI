package com.lumina.ai.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

/** Light preview analysis: about 2 checks per second, always closes the frame. */
class LuminanceAnalyzer(private val onLighting: (Lighting) -> Unit) : ImageAnalysis.Analyzer {
    private val smoother = LightingSmoother()
    private var lastRun = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastRun < 500) return
            lastRun = now
            val plane = image.planes[0]
            val stats = computeLumaStats(
                plane.buffer, image.width, image.height, plane.rowStride, plane.pixelStride
            ) ?: return
            onLighting(smoother.update(classifyLighting(stats)))
        } catch (_: Exception) {
            // Analysis must never crash the camera.
        } finally {
            image.close()
        }
    }
}
