package com.lumina.ai.camera

import java.nio.ByteBuffer

/** Rough brightness measurements from one camera frame (Y = brightness plane, 0..255). */
data class LumaStats(
    val mean: Float,
    val p5: Int,
    val p95: Int,
    val shadowClip: Float,
    val highlightClip: Float
)

enum class Lighting(val label: String) {
    UNKNOWN("Analyzing"),
    LOW_LIGHT("Low light"),
    BALANCED("Balanced light"),
    BRIGHT("Bright"),
    HIGH_CONTRAST("High contrast")
}

/** Samples every [step]-th pixel so it stays cheap on old phones. Returns null if there is no data. */
fun computeLumaStats(
    y: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int, step: Int = 8
): LumaStats? {
    val hist = IntArray(256)
    var count = 0
    var sum = 0L
    var row = 0
    while (row < height) {
        var col = 0
        while (col < width) {
            val idx = row * rowStride + col * pixelStride
            if (idx < y.limit()) {
                val v = y.get(idx).toInt() and 0xFF
                hist[v]++
                sum += v
                count++
            }
            col += step
        }
        row += step
    }
    if (count == 0) return null
    fun percentile(p: Float): Int {
        val target = (count * p).toInt()
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc > target) return i
        }
        return 255
    }
    var shadow = 0
    var highlight = 0
    for (i in 0..8) shadow += hist[i]
    for (i in 247..255) highlight += hist[i]
    return LumaStats(
        mean = sum.toFloat() / count,
        p5 = percentile(0.05f),
        p95 = percentile(0.95f),
        shadowClip = shadow.toFloat() / count,
        highlightClip = highlight.toFloat() / count
    )
}

/** Simple, explainable estimate of the lighting. This is a status label only; it changes no camera setting. */
fun classifyLighting(s: LumaStats): Lighting = when {
    s.mean < 45f -> Lighting.LOW_LIGHT
    s.shadowClip > 0.12f && s.highlightClip > 0.12f -> Lighting.HIGH_CONTRAST
    s.mean > 150f -> Lighting.BRIGHT
    else -> Lighting.BALANCED
}

/** Only changes the shown lighting after [required] frames in a row agree, so the label does not flicker. */
class LightingSmoother(private val required: Int = 4) {
    var current: Lighting = Lighting.UNKNOWN
        private set
    private var candidate: Lighting = Lighting.UNKNOWN
    private var streak = 0

    fun update(next: Lighting): Lighting {
        if (next == current) {
            streak = 0
            candidate = next
            return current
        }
        if (next == candidate) streak++ else { candidate = next; streak = 1 }
        if (streak >= required) {
            current = next
            streak = 0
        }
        return current
    }
}
