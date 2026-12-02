package com.lumina.ai.camera

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.Manifest
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CamMode { PHOTO, VIDEO }

/** 75 -> "01:15". */
fun formatElapsed(totalSeconds: Long): String {
    val s = if (totalSeconds < 0) 0 else totalSeconds
    return "%02d:%02d".format(s / 60, s % 60)
}

fun qualityName(q: Quality): String = when (q) {
    Quality.UHD -> "4K"
    Quality.FHD -> "1080p"
    Quality.HD -> "720p"
    Quality.SD -> "480p"
    else -> q.toString()
}

fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

/** Starts a recording. Original clip is saved first; no effects are applied to it. */
fun startVideo(
    context: Context,
    videoCapture: VideoCapture<Recorder>,
    withAudio: Boolean,
    listener: (VideoRecordEvent) -> Unit
): Recording {
    val output = videoCapture.output
    val name = "LUMINA_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    val prepared = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LuminaAI")
        }
        output.prepareRecording(
            context,
            MediaStoreOutputOptions.Builder(
                context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(values).build()
        )
    } else {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "LuminaAI"
        )
        dir.mkdirs()
        output.prepareRecording(
            context, FileOutputOptions.Builder(File(dir, "$name.mp4")).build()
        )
    }
    val configured = if (withAudio && hasAudioPermission(context)) prepared.withAudioEnabled() else prepared
    return configured.start(ContextCompat.getMainExecutor(context)) { listener(it) }
}

/** Older Android needs a manual gallery refresh after saving a plain file. */
fun scanVideoIfNeeded(context: Context, path: String?) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && path != null) {
        MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("video/mp4"), null)
    }
}
