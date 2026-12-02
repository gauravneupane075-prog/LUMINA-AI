package com.lumina.ai.camera

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds the output location so photos land in Pictures/LuminaAI on every Android version. */
object PhotoSaver {
    private const val FOLDER = "LuminaAI"

    private fun fileName(): String =
        "LUMINA_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())

    fun outputOptions(context: Context): ImageCapture.OutputFileOptions {
        val name = fileName()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER")
            }
            ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                FOLDER
            )
            dir.mkdirs()
            ImageCapture.OutputFileOptions.Builder(File(dir, "$name.jpg")).build()
        }
    }

    /** True if at least 50 MB is free, so a photo save does not fail halfway. */
    fun hasEnoughSpace(): Boolean = try {
        StatFs(Environment.getExternalStorageDirectory().path).availableBytes > 50L * 1024 * 1024
    } catch (_: Exception) { true }

    /** Older Android needs a manual gallery refresh after saving to a plain file. */
    fun scanIfNeeded(context: Context, path: String?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && path != null) {
            MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("image/jpeg"), null)
        }
    }
}
