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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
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
    onOpenSettings: () -> Unit,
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
    var editingPoint by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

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
            nowMillis = System.currentTimeMillis()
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

        // Top: live stamp preview (same text that is burned into the photo) + settings
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            val fixNow = fix
            val amber = fixNow != null && fixNow.accuracyMeters > settings.gpsAmberThresholdMeters
            val dot = when {
                !hasLocation || fixNow == null -> GpsGrey
                amber -> GpsAmber
                else -> GpsGreen
            }
            val lines = StampText.topLines(
                StampInfo(
                    capturedAtMillis = nowMillis,
                    pointCode = pointCode.orEmpty(),
                    latitude = fixNow?.latitude,
                    longitude = fixNow?.longitude,
                    accuracyMeters = fixNow?.accuracyMeters,
                    total = 0,
                    showCoordinates = true,
                    coordinateFormat = settings.coordinateFormat,
                    utmZoneMode = settings.utmZoneMode
                )
            )
            Column(
                Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x99000000))
                    .clickable { editingPoint = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("point_code_field"),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                lines.forEach { Text(it, color = Color.White, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace) }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("gps_chip")) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        when {
                            !hasLocation -> "GPS sin permiso"
                            fixNow == null -> "Buscando GPS…"
                            else -> "GPS ±${fixNow.accuracyMeters.toInt()} m"
                        },
                        color = Color.White, style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0x99000000)).testTag("settings_button")
            ) { Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = Color.White) }
        }

        if (editingPoint) {
            var draft by remember { mutableStateOf(pointCode.orEmpty()) }
            AlertDialog(
                onDismissRequest = { editingPoint = false },
                title = { Text("Código de punto") },
                text = {
                    OutlinedTextField(
                        value = draft, onValueChange = { draft = it }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.onPointCodeChange(draft); editingPoint = false }) { Text("Listo") }
                },
                dismissButton = { TextButton(onClick = { editingPoint = false }) { Text("Cancelar") } }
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
