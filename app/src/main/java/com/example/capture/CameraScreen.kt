package com.example.capture

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

private val GpsGreen = Color(0xFF2E7D32)
private val GpsAmber = Color(0xFFF9A825)
private val GpsGrey = Color(0xFF616161)

/** Legacy storage write permission is only needed (and only declared) up to API 28. */
private fun requiredPermissions(): Array<String> = buildList {
    add(Manifest.permission.CAMERA)
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (android.os.Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
}.toTypedArray()

@Composable
fun CameraScreen(
    viewModel: CaptureViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pointCode by viewModel.pointCode.collectAsStateWithLifecycle()
    val fix by viewModel.locator.fix.collectAsStateWithLifecycle()

    fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    var hasCamera by remember { mutableStateOf(granted(Manifest.permission.CAMERA)) }
    var hasLocation by remember { mutableStateOf(granted(Manifest.permission.ACCESS_FINE_LOCATION)) }
    var asked by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCamera = result[Manifest.permission.CAMERA] == true || granted(Manifest.permission.CAMERA)
        hasLocation = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    LaunchedEffect(Unit) {
        if (!asked && (!hasCamera || !hasLocation)) {
            asked = true
            permissionLauncher.launch(requiredPermissions())
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onGalleryPicked(uri)
    }

    // GPS lifecycle: listen only while this screen is on-screen, tick so stale fixes expire from the chip.
    DisposableEffect(hasLocation) {
        if (hasLocation) viewModel.locator.start()
        onDispose { viewModel.locator.stop() }
    }
    LaunchedEffect(hasLocation) {
        while (hasLocation) {
            viewModel.locator.currentBest()
            delay(1000)
        }
    }

    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
        }
    }
    DisposableEffect(hasCamera, lifecycleOwner) {
        if (hasCamera) controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        if (hasCamera) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FIT_CENTER
                        this.controller = controller
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Se necesita permiso de cámara", color = Color.White)
                Spacer(Modifier.size(12.dp))
                Button(onClick = {
                    permissionLauncher.launch(requiredPermissions())
                }) { Text("Conceder permisos") }
            }
        }

        // Top: GPS chip + point code
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GpsChip(
                hasPermission = hasLocation,
                accuracy = fix?.accuracyMeters,
                amberThreshold = settings.gpsAmberThresholdMeters
            )
            OutlinedTextField(
                value = pointCode.orEmpty(),
                onValueChange = viewModel::onPointCodeChange,
                label = { Text("Código de punto") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("point_code_field"),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0x99000000), unfocusedContainerColor = Color(0x99000000),
                    focusedLabelColor = Color.White, unfocusedLabelColor = Color.LightGray
                )
            )
        }

        // Bottom: gallery + shutter
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0x99000000)).testTag("gallery_button")
            ) { Icon(Icons.Default.PhotoLibrary, contentDescription = "Galería", tint = Color.White) }

            Box(
                Modifier.size(76.dp).clip(CircleShape).background(Color.White)
                    .padding(6.dp).clip(CircleShape).background(if (hasCamera) Color(0xFFE0E0E0) else Color.Gray)
                    .testTag("shutter_button")
                    .let { m ->
                        if (hasCamera) m.then(Modifier.clickableNoRipple {
                            controller.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        try {
                                            val buf = image.planes[0].buffer
                                            val bytes = ByteArray(buf.remaining()).also { buf.get(it) }
                                            viewModel.onShutter(bytes, image.imageInfo.rotationDegrees)
                                        } finally {
                                            image.close()
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        viewModel.reportError("Error de cámara: ${exception.message}")
                                    }
                                }
                            )
                        }) else m
                    }
            )
            Spacer(Modifier.size(56.dp))
        }
    }
}

@Composable
private fun GpsChip(hasPermission: Boolean, accuracy: Float?, amberThreshold: Int) {
    val (label, color) = when {
        !hasPermission -> "GPS sin permiso" to GpsGrey
        accuracy == null -> "Buscando GPS…" to GpsGrey
        accuracy > amberThreshold -> "GPS ±${accuracy.toInt()} m" to GpsAmber
        else -> "GPS ±${accuracy.toInt()} m" to GpsGreen
    }
    Surface(shape = RoundedCornerShape(50), color = color, modifier = Modifier.testTag("gps_chip")) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (accuracy == null) Icons.Default.GpsOff else Icons.Default.GpsFixed,
                contentDescription = "Estado GPS", tint = Color.White, modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ProcessingOverlay(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = Color.White)
            Text(message, color = Color.White)
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(interactionSource = null, indication = null, onClick = onClick))
