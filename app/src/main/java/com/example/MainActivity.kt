package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.capture.CaptureFlow
import com.example.capture.CaptureViewModel
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AvesCountTheme
import com.example.ui.viewmodel.FoundationViewModel

/** The app is the camera: it opens straight into capture, with settings one tap away. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as AvesCountApp).container
        setContent {
            AvesCountTheme {
                val vm: FoundationViewModel = viewModel(
                    factory = FoundationViewModel.Factory(appContainer)
                )
                val captureVm: CaptureViewModel = viewModel(
                    factory = CaptureViewModel.Factory(application, appContainer)
                )
                var showSettings by rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    CaptureFlow(
                        viewModel = captureVm,
                        onExit = { finish() },
                        onOpenSettings = { showSettings = true }
                    )
                    if (showSettings) SettingsHost(vm, onClose = { showSettings = false })
                }
            }
        }
    }
}

@Composable
private fun SettingsHost(viewModel: FoundationViewModel, onClose: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(statusBanner) {
        statusBanner?.let { snackbar.showSnackbar(it); viewModel.clearStatusBanner() }
    }
    BackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SettingsScreen(
            settings = settings,
            onThemeModeChange = viewModel::setThemeMode,
            onStickyPointChange = viewModel::setStickyPointCode,
            onSensitivityChange = viewModel::setSensitivity,
            onCoordFormatChange = viewModel::setCoordinateFormat,
            onUtmZoneModeChange = viewModel::setUtmZoneMode,
            onShowCoordsChange = viewModel::setShowCoordinatesInStamp,
            onGpsThresholdChange = viewModel::setGpsAmberThresholdMeters,
            onDrawBoxesChange = viewModel::setDrawBoxesOnStamp,
            onJpegQualityChange = viewModel::setJpegQuality,
            onResetDefaults = viewModel::resetSettings,
            onExportCsv = {
                viewModel.shareCsvExport { intent ->
                    context.startActivity(Intent.createChooser(intent, "Exportar CSV"))
                }
            },
            onBack = onClose
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
