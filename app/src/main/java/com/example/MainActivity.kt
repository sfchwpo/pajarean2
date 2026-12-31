package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.capture.CaptureFlow
import com.example.capture.CaptureViewModel
import com.example.ui.screens.DatabaseScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StorageScreen
import com.example.ui.theme.AvesCountTheme
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.FoundationTab
import com.example.ui.viewmodel.FoundationViewModel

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
                var capturing by rememberSaveable { mutableStateOf(false) }
                if (capturing) {
                    CaptureFlow(
                        viewModel = captureVm,
                        onExit = { capturing = false },
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                } else {
                    AvesCountFoundationShell(viewModel = vm, onOpenCamera = { capturing = true })
                }
            }
        }
    }
}

@Composable
private fun AvesCountFoundationShell(viewModel: FoundationViewModel, onOpenCamera: () -> Unit) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val captures by viewModel.captures.collectAsStateWithLifecycle()
    val totalCaptures by viewModel.totalCaptures.collectAsStateWithLifecycle()
    val draftCount by viewModel.draftCount.collectAsStateWithLifecycle()
    val activeBoxCount by viewModel.activeBoxCount.collectAsStateWithLifecycle()
    val speciesQuery by viewModel.speciesQuery.collectAsStateWithLifecycle()
    val filteredSpecies by viewModel.filteredSpecies.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val csvPreview by viewModel.csvPreview.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Secondary tabs return cleanly to Overview on system back
    BackHandler(enabled = selectedTab != FoundationTab.OVERVIEW) {
        viewModel.selectTab(FoundationTab.OVERVIEW)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == FoundationTab.OVERVIEW) {
                    ExtendedFloatingActionButton(
                        onClick = onOpenCamera,
                        icon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                        text = { Text("Capturar") },
                        modifier = Modifier.testTag("open_camera_fab")
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.testTag("bottom_nav_bar")
                        ) {
                            FoundationTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == FoundationTab.CAMERA) onOpenCamera() else viewModel.selectTab(tab)
                                    },
                                    icon = { TabIcon(tab, selected) },
                                    alwaysShowLabel = false,
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.testTag("nav_rail")
                    ) {
                        FoundationTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == FoundationTab.CAMERA) onOpenCamera() else viewModel.selectTab(tab)
                                },
                                icon = { TabIcon(tab, selected) },
                                alwaysShowLabel = false,
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                    ) {
                        when (selectedTab) {
                            FoundationTab.OVERVIEW -> OverviewScreen(
                                settings = settings,
                                totalCaptures = totalCaptures,
                                draftCount = draftCount,
                                activeBoxCount = activeBoxCount,
                                catalogSize = viewModel.catalogSize,
                                onJumpToDatabase = { viewModel.selectTab(FoundationTab.DATABASE) },
                                onJumpToSettings = { viewModel.selectTab(FoundationTab.SETTINGS) },
                                onJumpToStorage = { viewModel.selectTab(FoundationTab.STORAGE) }
                            )

                            FoundationTab.CAMERA -> onOpenCamera()

                            FoundationTab.DATABASE -> DatabaseScreen(
                                captures = captures,
                                speciesQuery = speciesQuery,
                                filteredSpecies = filteredSpecies,
                                onQueryChange = viewModel::updateSpeciesQuery,
                                onCreateDraft = viewModel::createSchemaTestDraft,
                                onOverrideTotal = viewModel::applyManualOverride,
                                onFinalize = viewModel::finalizeCapture,
                                onDelete = viewModel::deleteCapture,
                                onPinSpecies = viewModel::recordRecentSpecies,
                                onPreviewCsv = viewModel::previewCsvExport,
                                onShareCsv = {
                                    viewModel.shareCsvExport { intent ->
                                        context.startActivity(
                                            Intent.createChooser(intent, "Exportar CSV")
                                        )
                                    }
                                }
                            )

                            FoundationTab.SETTINGS -> SettingsScreen(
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
                                onResetDefaults = viewModel::resetSettings
                            )

                            FoundationTab.STORAGE -> StorageScreen(
                                mediaStoreHelper = viewModel.mediaStoreHelper,
                                settings = settings
                            )
                        }
                    }
                }
            }
        }
    }

    csvPreview?.let { csv ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCsvPreview,
            title = { Text("Vista Previa CSV") },
            text = {
                Text(
                    text = csv,
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissCsvPreview()
                        viewModel.shareCsvExport { intent ->
                            context.startActivity(Intent.createChooser(intent, "Exportar CSV"))
                        }
                    }
                ) {
                    Text("Compartir")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCsvPreview) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun TabIcon(tab: FoundationTab, selected: Boolean) {
    val icon = when (tab) {
        FoundationTab.OVERVIEW -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        FoundationTab.CAMERA -> Icons.Rounded.CameraAlt
        FoundationTab.DATABASE -> if (selected) Icons.Rounded.Storage else Icons.Outlined.Storage
        FoundationTab.SETTINGS -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
        FoundationTab.STORAGE -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    }
    Icon(imageVector = icon, contentDescription = tab.label)
}
