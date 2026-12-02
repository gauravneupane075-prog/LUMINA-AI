package com.lumina.ai.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticsNamesTest {
    @Test fun hardwareLevels() {
        assertEquals("FULL", hardwareLevelName(CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL))
        assertEquals("LIMITED", hardwareLevelName(CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED))
        assertEquals("UNKNOWN", hardwareLevelName(null))
    }

    @Test fun lensFacing() {
        assertEquals("BACK", lensFacingName(CameraCharacteristics.LENS_FACING_BACK))
        assertEquals("FRONT", lensFacingName(CameraCharacteristics.LENS_FACING_FRONT))
        assertEquals("UNKNOWN", lensFacingName(null))
    }
}
