package com.lumina.ai.camera

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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

private suspend fun Context.cameraProvider(): ProcessCameraProvider = suspendCoroutine { cont ->
    val future = ProcessCameraProvider.getInstance(this)
    future.addListener({ cont.resume(future.get()) }, ContextCompat.getMainExecutor(this))
}

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }

    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var hasBack by remember { mutableStateOf(false) }
    var hasFront by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var capturing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var diagnostics by remember { mutableStateOf<String?>(null) }
    var lighting by remember { mutableStateOf(Lighting.UNKNOWN) }
    var analysisActive by remember { mutableStateOf(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    var focusPoint by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }

    LaunchedEffect(Unit) {
        val p = context.cameraProvider()
        hasBack = p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
        hasFront = p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        if (!hasBack && hasFront) lensFacing = CameraSelector.LENS_FACING_FRONT
        provider = p
    }

    // (Re)bind whenever the provider is ready or the lens changes.
    LaunchedEffect(provider, lensFacing) {
        val p = provider ?: return@LaunchedEffect
        try {
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build().also { a ->
                    a.setAnalyzer(analysisExecutor, LuminanceAnalyzer { l ->
                        ContextCompat.getMainExecutor(context).execute { lighting = l }
                    })
                }
            p.unbindAll()
            // Try preview + photo + AI analysis; if this phone cannot do all three, drop the analysis.
            val cam = try {
                analysisActive = true
                p.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, analysis)
            } catch (e: Exception) {
                analysisActive = false
                lighting = Lighting.UNKNOWN
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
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
            message = "Camera could not start: ${e.message}"
        }
    }

    LaunchedEffect(flashOn, hasFlash) {
        imageCapture.flashMode =
            if (flashOn && hasFlash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }

    // Release the camera when this screen leaves composition.
    DisposableEffect(provider) {
        onDispose {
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
            LaunchedEffect(p) { kotlinx.coroutines.delay(1200); focusPoint = null }
            Box(
                Modifier
                    .padding(
                        start = with(androidx.compose.ui.platform.LocalDensity.current) { (p.x.toDp() - 28.dp).coerceAtLeast(0.dp) },
                        top = with(androidx.compose.ui.platform.LocalDensity.current) { (p.y.toDp() - 28.dp).coerceAtLeast(0.dp) }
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
                    Text(if (flashOn) "Flash: ON" else "Flash: OFF", color = Color.White)
                }
            } else {
                Text("", Modifier.size(1.dp))
            }
            TextButton(onClick = { diagnostics = CameraDiagnostics.report(context) }) {
                Text("Info", color = Color.White)
            }
        }

        Text(
            if (analysisActive) "AI AUTO · ${lighting.label}" else "Basic mode (AI analysis unavailable)",
            color = Color.White,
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
                        .background(if (capturing) Color.Gray else Color.White)
                        .semantics { contentDescription = "Take photo" }
                        .pointerInput(capturing, camera) {
                            detectTapGestures {
                                if (capturing || camera == null) return@detectTapGestures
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
                        enabled = !capturing,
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
            text = {
                androidx.compose.foundation.lazy.LazyColumn {
                    item { Text(text) }
                }
            }
        )
    }
}
