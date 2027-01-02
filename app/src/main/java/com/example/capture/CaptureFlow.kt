package com.example.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Camera -> (processing) -> Review -> stamped save. [onExit] leaves the capture flow. */
@Composable
fun CaptureFlow(
    viewModel: CaptureViewModel,
    onExit: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier) {
    val phase by viewModel.phase.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() }
    }
    BackHandler {
        when (phase) {
            is CapturePhase.Review -> viewModel.discardReview()
            is CapturePhase.Camera -> onExit()
            is CapturePhase.Processing -> Unit
        }
    }

    Box(modifier.fillMaxSize()) {
        when (val p = phase) {
            is CapturePhase.Camera -> CameraScreen(viewModel, onOpenSettings)
            is CapturePhase.Review -> ReviewScreen(viewModel)
            is CapturePhase.Processing -> ProcessingOverlay(p.message)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
