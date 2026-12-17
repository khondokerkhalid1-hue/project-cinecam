package com.cinecam.app

import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executor

@Composable
fun CineCamScreen(hasPermissions: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var targetZoom by remember { mutableFloatStateOf(2f) }
    var delaySeconds by remember { mutableIntStateOf(4) }
    var durationSeconds by remember { mutableIntStateOf(10) }
    var zoomTask by remember { mutableStateOf(false) }
    val executor: Executor = remember { ContextCompat.getMainExecutor(context) }

    LaunchedEffect(hasPermissions) {
        if (!hasPermissions) return@LaunchedEffect
        val provider = cameraProviderFuture.get()
        val preview = Preview.Builder().build()
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
            .build()
        val capture = VideoCapture.withOutput(recorder)
        val previewView = PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        preview.setSurfaceProvider(previewView.surfaceProvider)
        try {
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                capture
            )
            videoCapture = capture
            // PreviewView is supplied below by the AndroidView instance.
            status = "Camera ready"
        } catch (e: Exception) {
            status = "Camera unavailable: ${e.localizedMessage ?: "unknown error"}"
        }
    }

    // Apply the initial zoom whenever camera is bound.
    LaunchedEffect(camera) {
        camera?.cameraControl?.setZoomRatio(1f)
    }

    // The automation clock starts after recording begins. Once the target is
    // reached, this coroutine exits; recording remains active.
    LaunchedEffect(zoomTask, camera) {
        if (!zoomTask) return@LaunchedEffect
        val control = camera?.cameraControl ?: return@LaunchedEffect
        val start = System.nanoTime()
        val delayMs = delaySeconds * 1000L
        val durationMs = durationSeconds.coerceAtLeast(1) * 1000L
        while (true) {
            val elapsed = (System.nanoTime() - start) / 1_000_000L
            if (elapsed < delayMs) {
                control.setZoomRatio(1f)
            } else {
                val p = ((elapsed - delayMs).toFloat() / durationMs).coerceIn(0f, 1f)
                val eased = 3f * p * p - 2f * p * p * p
                val ratio = 1f + (targetZoom - 1f) * eased
                control.setZoomRatio(ratio)
                zoom = ratio
                if (p >= 1f) {
                    zoom = targetZoom
                    zoomTask = false
                    break
                }
            }
            delay(33)
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF101214))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CINECAM", color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(status, color = Color(0xFFB8C3CC))
            Text(if (isRecording) "● REC" else "STANDBY",
                color = if (isRecording) Color.Red else Color.LightGray)
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
            if (hasPermissions) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { view ->
                            view.scaleType = PreviewView.ScaleType.FILL_CENTER
                            cameraProviderFuture.get().unbindAll()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(view.surfaceProvider)
                            }
                            val recorder = Recorder.Builder()
                                .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                                .build()
                            val capture = VideoCapture.withOutput(recorder)
                            try {
                                camera = cameraProviderFuture.get().bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture
                                )
                                videoCapture = capture
                                status = "Camera ready"
                            } catch (e: Exception) {
                                status = "Camera error: ${e.localizedMessage}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Camera and microphone permissions are required.", color = Color.White,
                    modifier = Modifier.align(Alignment.Center))
            }
            Text(
                "${"%.2f".format(Locale.US, zoom)}x",
                color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color(0x99000000), RoundedCornerShape(8.dp)).padding(8.dp)
            )
        }

        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Target zoom", color = Color.White, modifier = Modifier.weight(1f))
                Text("${"%.1f".format(Locale.US, targetZoom)}x", color = Color.White)
            }
            Slider(
                value = targetZoom,
                onValueChange = { targetZoom = it },
                valueRange = 1f..5f,
                enabled = !isRecording
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Delay: ${delaySeconds}s", color = Color.LightGray)
                    Slider(
                        value = delaySeconds.toFloat(),
                        onValueChange = { delaySeconds = it.toInt() },
                        valueRange = 0f..20f,
                        enabled = !isRecording
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("Zoom duration: ${durationSeconds}s", color = Color.LightGray)
                    Slider(
                        value = durationSeconds.toFloat(),
                        onValueChange = { durationSeconds = it.toInt().coerceAtLeast(1) },
                        valueRange = 1f..30f,
                        enabled = !isRecording
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    enabled = hasPermissions && !isRecording && videoCapture != null,
                    onClick = {
                        val capture = videoCapture ?: return@Button
                        val name = "CineCam_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                            if (Build.VERSION.SDK_INT >= 29) {
                                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CineCam")
                            }
                        }
                        val output = MediaStoreOutputOptions.Builder(
                            context.contentResolver,
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        ).setContentValues(values).build()
                        recording = capture.output.prepareRecording(context, output)
                            .withAudioEnabled()
                            .start(executor) { event ->
                                when (event) {
                                    is VideoRecordEvent.Start -> {
                                        isRecording = true
                                        status = "Recording"
                                        zoom = 1f
                                        zoomTask = true
                                    }
                                    is VideoRecordEvent.Finalize -> {
                                        isRecording = false
                                        zoomTask = false
                                        status = if (event.hasError()) "Recording error" else "Saved to Movies/CineCam"
                                    }
                                }
                            }
                    }
                ) { Text("● Record") }

                OutlinedButton(
                    enabled = isRecording,
                    onClick = {
                        recording?.stop()
                        recording = null
                        zoomTask = false
                    }
                ) { Text("Stop") }
            }
            Text(
                "Prototype: CameraX video + timed smooth zoom. Advanced RAW, manual sensor controls and grading are not implemented in this build.",
                color = Color(0xFF9AA4AD),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
