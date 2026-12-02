package com.lumina.ai.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log

/** Turns Camera2 hardware level numbers into readable text. */
fun hardwareLevelName(level: Int?): String = when (level) {
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
    else -> "UNKNOWN"
}

fun lensFacingName(facing: Int?): String = when (facing) {
    CameraCharacteristics.LENS_FACING_BACK -> "BACK"
    CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
    CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNAL"
    else -> "UNKNOWN"
}

/** Builds a plain-text report of what each camera on this phone really exposes. */
object CameraDiagnostics {
    private const val TAG = "LuminaDiagnostics"

    fun report(context: Context): String {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val sb = StringBuilder()
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        val ids = try { manager.cameraIdList } catch (e: Exception) {
            return sb.append("Could not list cameras: ${e.message}").toString()
        }
        for (id in ids) {
            try {
                val c = manager.getCameraCharacteristics(id)
                sb.appendLine()
                sb.appendLine("Camera $id: ${lensFacingName(c.get(CameraCharacteristics.LENS_FACING))}")
                sb.appendLine("  Sensor orientation: ${c.get(CameraCharacteristics.SENSOR_ORIENTATION)}")
                sb.appendLine("  Hardware level: ${hardwareLevelName(c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL))}")
                sb.appendLine("  Flash: ${c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)}")
                val af = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                sb.appendLine("  Autofocus: ${af != null && af.any { it != CameraMetadata.CONTROL_AF_MODE_OFF }}")
                sb.appendLine("  Exposure comp range: ${c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)}")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    sb.appendLine("  Zoom ratio range: ${c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)}")
                } else {
                    sb.appendLine("  Max digital zoom: ${c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)}")
                }
                val caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                val raw = caps?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true
                sb.appendLine("  RAW (DNG) capability: $raw")
                val sizes = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    ?.getOutputSizes(ImageFormat.JPEG)
                    ?.sortedByDescending { it.width.toLong() * it.height }
                    ?.take(3)
                sb.appendLine("  Largest JPEG sizes: ${sizes?.joinToString { "${it.width}x${it.height}" } ?: "unknown"}")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val profiles = c.get(CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES)
                    sb.appendLine("  Dynamic range profiles: ${profiles?.supportedProfiles ?: "not exposed"}")
                } else {
                    sb.appendLine("  Dynamic range profiles: not exposed on this Android version")
                }
            } catch (e: Exception) {
                sb.appendLine("Camera $id: error reading characteristics (${e.message})")
            }
        }
        return sb.toString().also { Log.i(TAG, it) }
    }
}
