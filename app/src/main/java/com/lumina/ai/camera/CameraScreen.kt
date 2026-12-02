package com.lumina.ai.camera

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.delay

private suspend fun Context.cameraProvider(): ProcessCameraProvider = suspendCoroutine { cont ->
    val future = ProcessCameraProvider.getInstance(this)
    future.addListener({ cont.resume(future.get()) }, ContextCompat.getMainExecutor(this))
}

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    // 1080p preferred for stable video on older phones; falls back to lower quality automatically.
    val videoCapture = remember {
        val selector = QualitySelector.fromOrderedList(
            listOf(Quality.FHD, Quality.HD, Quality.SD),
            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
        )
        VideoCapture.withOutput(Recorder.Builder().setQualitySelector(selector).build())
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var mode by remember { mutableStateOf(CamMode.PHOTO) }
    var hasBack by remember { mutableStateOf(false) }
    var hasFront by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var capturing by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var message by remember { mutableStateOf<String?>(null) }
    var diagnostics by remember { mutableStateOf<String?>(null) }
    var lighting by remember { mutableStateOf(Lighting.UNKNOWN) }
    var analysisActive by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    val isRecording = recording != null

    fun beginRecording(withAudio: Boolean) {
        if (!PhotoSaver.hasEnoughSpace()) {
            message = "Not enough free storage (need 50 MB)."
            return
        }
        try {
            elapsedSec = 0
            recording = startVideo(context, videoCapture, withAudio) { event ->
                when (event) {
                    is VideoRecordEvent.Status ->
                        elapsedSec = event.recordingStats.recordedDurationNanos / 1_000_000_000L
                    is VideoRecordEvent.Finalize -> {
                        recording = null
                        if (event.hasError()) {
                            message = "Video stopped (error ${event.error}). The clip may be incomplete."
                        } else {
                            scanVideoIfNeeded(context, event.outputResults.outputUri.path)
                            message = "Video saved to Movies/LuminaAI"
                        }
                    }
                    else -> Unit
                }
            }
            if (!withAudio || !hasAudioPermission(context)) {
                message = "Recording without sound (microphone not allowed)."
            }
        } catch (e: Exception) {
            recording = null
            message = "Could not start recording: ${e.message}"
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> beginRecording(granted) }

    LaunchedEffect(Unit) {
        val p = context.cameraProvider()
        hasBack = p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
        hasFront = p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        if (!hasBack && hasFront) lensFacing = CameraSelector.LENS_FACING_FRONT
        provider = p
    }

    // (Re)bind whenever the provider is ready, the lens changes, or the mode changes.
    LaunchedEffect(provider, lensFacing, mode) {
        val p = provider ?: return@LaunchedEffect
        try {
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            p.unbindAll()
            val cam: Camera
            if (mode == CamMode.PHOTO) {
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build().also { a ->
                        a.setAnalyzer(analysisExecutor, LuminanceAnalyzer { l ->
                            ContextCompat.getMainExecutor(context).execute { lighting = l }
                        })
                    }
                // Try preview + photo + AI analysis; if this phone cannot do all three, drop the analysis.
                cam = try {
                    analysisActive = true
                    p.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, analysis)
                } catch (e: Exception) {
                    analysisActive = false
                    lighting = Lighting.UNKNOWN
                    p.unbindAll()
                    p.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                }
            } else {
                // Video mode: preview + recording only. Analysis is off so recording never fails because of AI.
                analysisActive = false
                lighting = Lighting.UNKNOWN
                cam = p.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
            }
            camera = cam
            hasFlash = cam.cameraInfo.hasFlashUnit()
            if (!hasFlash) flashOn = false
            val zs = cam.cameraInfo.zoomState.value
            minZoom = zs?.minZoomRatio ?: 1f
            maxZoom = zs?.maxZoomRatio ?: 1f
            zoom = minZoom
            message = null
        } catch (e: Exception) {
            camera = null
            if (mode == CamMode.VIDEO) {
                message = "Video is not supported with this camera setup. Back to Photo."
                mode = CamMode.PHOTO
            } else {
                message = "Camera could not start: ${e.message}"
            }
        }
    }

    // Flash: still-photo flash in Photo mode, torch in Video mode.
    LaunchedEffect(flashOn, hasFlash, mode, camera) {
        val on = flashOn && hasFlash
        imageCapture.flashMode =
            if (on && mode == CamMode.PHOTO) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        camera?.cameraControl?.enableTorch(on && mode == CamMode.VIDEO)
    }

    // Release the camera when this screen leaves composition.
    DisposableEffect(provider) {
        onDispose {
            recording?.stop()
            provider?.unbindAll()
            analysisExecutor.shutdown()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Transparent layer on top that handles tap-to-focus.
        Box(
            Modifier.fillMaxSize().pointerInput(camera) {
                detectTapGestures { offset ->
                    val cam = camera ?: return@detectTapGestures
                    val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                    val action = FocusMeteringAction.Builder(point)
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    if (cam.cameraInfo.isFocusMeteringSupported(action)) {
                        cam.cameraControl.startFocusAndMetering(action)
                        focusPoint = offset
                    }
                }
            }
        )

        focusPoint?.let { p ->
            LaunchedEffect(p) { delay(1200); focusPoint = null }
            Box(
                Modifier
                    .padding(
                        start = with(density) { (p.x.toDp() - 28.dp).coerceAtLeast(0.dp) },
                        top = with(density) { (p.y.toDp() - 28.dp).coerceAtLeast(0.dp) }
                    )
                    .size(56.dp)
                    .border(2.dp, Color.White, CircleShape)
            )
        }

        // Top bar: flash (only if supported), diagnostics.
        Row(
            Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (hasFlash) {
                TextButton(onClick = { flashOn = !flashOn }) {
                    val label = if (mode == CamMode.VIDEO) "Torch" else "Flash"
                    Text(if (flashOn) "$label: ON" else "$label: OFF", color = Color.White)
                }
            } else {
                Text("", Modifier.size(1.dp))
            }
            TextButton(onClick = {
                val cam = camera
                val videoQualities = cam?.let {
                    try {
                        QualitySelector.getSupportedQualities(it.cameraInfo).joinToString { q -> qualityName(q) }
                    } catch (e: Exception) { "unknown" }
                } ?: "camera not active"
                diagnostics = CameraDiagnostics.report(context) +
                    "\nActive camera video qualities (CameraX): $videoQualities"
            }) {
                Text("Info", color = Color.White)
            }
        }

        // Status badge.
        val badge = when {
            isRecording -> "REC  ${formatElapsed(elapsedSec)}"
            mode == CamMode.VIDEO -> "VIDEO · 1080p preferred, auto fallback"
            analysisActive -> "AI AUTO · ${lighting.label}"
            else -> "Basic mode (AI analysis unavailable)"
        }
        Text(
            badge,
            color = if (isRecording) Color(0xFFFF5252) else Color.White,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
                .background(Color(0x88000000), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )

        message?.let {
            Text(
                it,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).background(Color(0xAA000000)).padding(12.dp)
            )
        }

        // Bottom controls.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (maxZoom > minZoom + 0.01f) {
                Text("Zoom ${"%.1f".format(zoom)}x", color = Color.White)
                Slider(
                    value = zoom,
                    onValueChange = {
                        zoom = it
                        camera?.cameraControl?.setZoomRatio(it)
                    },
                    valueRange = minZoom..maxZoom,
                    modifier = Modifier.semantics { contentDescription = "Zoom" }
                )
            }

            // Photo / Video selector.
            Row(horizontalArrangement = Arrangement.Center) {
                TextButton(
                    onClick = { mode = CamMode.PHOTO },
                    enabled = !isRecording && !capturing
                ) {
                    Text(
                        "PHOTO",
                        color = if (mode == CamMode.PHOTO) Color(0xFF4FC3F7) else Color.White
                    )
                }
                TextButton(
                    onClick = { mode = CamMode.VIDEO },
                    enabled = !isRecording && !capturing
                ) {
                    Text(
                        "VIDEO",
                        color = if (mode == CamMode.VIDEO) Color(0xFF4FC3F7) else Color.White
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(88.dp)) // spacer to keep shutter centered
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                capturing -> Color.Gray
                                mode == CamMode.VIDEO -> Color(0xFFD32F2F)
                                else -> Color.White
                            }
                        )
                        .border(
                            3.dp, Color.White,
                            if (isRecording) RoundedCornerShape(12.dp) else CircleShape
                        )
                        .semantics {
                            contentDescription = when {
                                mode == CamMode.PHOTO -> "Take photo"
                                isRecording -> "Stop recording"
                                else -> "Start recording"
                            }
                        }
                        .pointerInput(capturing, camera, mode, recording) {
                            detectTapGestures {
                                if (camera == null) return@detectTapGestures
                                if (mode == CamMode.VIDEO) {
                                    val rec = recording
                                    if (rec != null) {
                                        rec.stop()
                                    } else if (hasAudioPermission(context)) {
                                        beginRecording(true)
                                    } else {
                                        // Ask for the microphone only when recording starts.
                                        audioLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                    }
                                    return@detectTapGestures
                                }
                                if (capturing) return@detectTapGestures
                                if (!PhotoSaver.hasEnoughSpace()) {
                                    message = "Not enough free storage (need 50 MB)."
                                    return@detectTapGestures
                                }
                                capturing = true
                                imageCapture.takePicture(
                                    PhotoSaver.outputOptions(context),
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                                            capturing = false
                                            PhotoSaver.scanIfNeeded(context, r.savedUri?.path)
                                            message = "Saved to Pictures/LuminaAI"
                                        }
                                        override fun onError(e: ImageCaptureException) {
                                            capturing = false
                                            message = "Photo failed: ${e.message}"
                                        }
                                    }
                                )
                            }
                        }
                )
                if (hasBack && hasFront) {
                    TextButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
                                CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                        },
                        enabled = !capturing && !isRecording,
                        modifier = Modifier.size(88.dp)
                    ) { Text("Flip", color = Color.White) }
                } else {
                    Box(Modifier.size(88.dp))
                }
            }
        }
    }

    diagnostics?.let { text ->
        AlertDialog(
            onDismissRequest = { diagnostics = null },
            confirmButton = { TextButton(onClick = { diagnostics = null }) { Text("Close") } },
            title = { Text("Camera diagnostics") },
            text = { LazyColumn { item { Text(text) } } }
        )
    }
}
