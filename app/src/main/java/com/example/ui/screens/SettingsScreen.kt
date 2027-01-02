package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CoordinateFormat
import com.example.data.local.DetectionSensitivity
import com.example.data.local.ThemeMode
import com.example.data.local.UtmZoneMode
import com.example.data.settings.SurveySettings
import com.example.ui.theme.AtkinsonHyperlegible
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SurveySettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onStickyPointChange: (String) -> Unit,
    onSensitivityChange: (DetectionSensitivity) -> Unit,
    onCoordFormatChange: (CoordinateFormat) -> Unit,
    onUtmZoneModeChange: (UtmZoneMode) -> Unit,
    onShowCoordsChange: (Boolean) -> Unit,
    onGpsThresholdChange: (Int) -> Unit,
    onDrawBoxesChange: (Boolean) -> Unit,
    onJpegQualityChange: (Int) -> Unit,
    onResetDefaults: () -> Unit,
    onExportCsv: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                }
                Text(text = "Ajustes", style = MaterialTheme.typography.headlineMedium)
            }
        }

        item {
            SettingsCard(title = "Apariencia en terreno") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.displayLabel) },
                            modifier = Modifier.testTag("theme_mode_${mode.storageKey}")
                        )
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Punto de muestreo fijo") {
                OutlinedTextField(
                    value = settings.stickyPointCode,
                    onValueChange = onStickyPointChange,
                    label = { Text("Código por defecto (ej: PMF-03)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sticky_point_input")
                )
                Text(
                    text = "Se recuerda entre capturas hasta cambiarlo en Cámara o Revisión.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SettingsCard(title = "Sensibilidad de detección") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetectionSensitivity.entries.forEach { option ->
                        FilterChip(
                            selected = settings.detectionSensitivity == option,
                            onClick = { onSensitivityChange(option) },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("sensitivity_${option.storageKey}")
                        )
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Datos") {
                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier.fillMaxWidth().testTag("export_csv_button")
                ) { Text("Exportar capturas (CSV)") }
            }
        }

        item {
            TextButton(
                onClick = { advanced = !advanced },
                modifier = Modifier.fillMaxWidth().testTag("advanced_toggle")
            ) { Text(if (advanced) "Ocultar avanzado" else "Avanzado (coordenadas, sello, calidad)") }
        }

        if (advanced) {
        item {
            SettingsCard(title = "Coordenadas y zona UTM") {
                Text(
                    text = "Formato de visualización",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CoordinateFormat.entries.forEach { format ->
                        FilterChip(
                            selected = settings.coordinateFormat == format,
                            onClick = { onCoordFormatChange(format) },
                            label = { Text(format.displayLabel) },
                            modifier = Modifier.testTag("format_${format.storageKey}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Proyección zona UTM",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UtmZoneMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.utmZoneMode == mode,
                            onClick = { onUtmZoneModeChange(mode) },
                            label = { Text(mode.displayLabel) },
                            modifier = Modifier.testTag("utm_mode_${mode.storageKey}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Umbral de alerta GPS ámbar",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "±${settings.gpsAmberThresholdMeters} m",
                        fontFamily = AtkinsonHyperlegible,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = settings.gpsAmberThresholdMeters.toFloat(),
                    onValueChange = { onGpsThresholdChange(it.roundToInt()) },
                    valueRange = 10f..100f,
                    steps = 17,
                    modifier = Modifier.testTag("gps_threshold_slider")
                )
            }
        }

        item {
            SettingsCard(title = "Salida de imagen sellada") {
                SwitchRow(
                    title = "Incluir coordenadas en banda superior",
                    subtitle = "Se omite de la copia sellada cuando está desactivado",
                    checked = settings.showCoordinatesInStamp,
                    onCheckedChange = onShowCoordsChange,
                    testTag = "toggle_show_coords"
                )
                SwitchRow(
                    title = "Dibujar cajas en la foto sellada",
                    subtitle = "Desactivado por defecto para un registro limpio",
                    checked = settings.drawBoxesOnStamp,
                    onCheckedChange = onDrawBoxesChange,
                    testTag = "toggle_draw_boxes"
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calidad JPEG sellada",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${settings.jpegQuality}%",
                        fontFamily = AtkinsonHyperlegible,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Slider(
                    value = settings.jpegQuality.toFloat(),
                    onValueChange = { onJpegQualityChange(it.roundToInt()) },
                    valueRange = 70f..100f,
                    steps = 5,
                    modifier = Modifier.testTag("jpeg_quality_slider")
                )
            }
        }

        item {
            OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_settings_button")
            ) {
                Text("Restablecer valores por defecto")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
