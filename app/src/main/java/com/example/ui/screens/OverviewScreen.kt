package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.geo.UtmConverter
import com.example.data.settings.SurveySettings
import com.example.ui.theme.NightPrimary
import com.example.ui.theme.AtkinsonHyperlegible
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OverviewScreen(
    settings: SurveySettings,
    totalCaptures: Int,
    draftCount: Int,
    activeBoxCount: Int,
    catalogSize: Int,
    onJumpToDatabase: () -> Unit,
    onJumpToSettings: () -> Unit,
    onJumpToStorage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stampDate = remember {
        SimpleDateFormat("dd-MM-yyyy  HH:mm", Locale.ROOT).format(Date())
    }
    val sampleLat = -33.047238
    val sampleLon = -71.612688
    val formattedCoord = remember(settings.coordinateFormat, settings.utmZoneMode) {
        UtmConverter.formatCoordinate(
            latitude = sampleLat,
            longitude = sampleLon,
            format = settings.coordinateFormat,
            zoneMode = settings.utmZoneMode,
            accuracyMeters = 4f
        )
    }
    val draftLabel = if (draftCount == 1) "1 borrador pendiente" else "$draftCount borradores pendientes"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("overview_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Capturas SQLite",
                    value = totalCaptures.toString(),
                    caption = draftLabel,
                    onClick = onJumpToDatabase,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_captures_card")
                )
                MetricTile(
                    label = "Cajas activas",
                    value = activeBoxCount.toString(),
                    caption = "$catalogSize especies locales",
                    onClick = onJumpToDatabase,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_boxes_card")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Formato",
                    value = settings.coordinateFormat.storageKey.uppercase(Locale.ROOT),
                    caption = settings.utmZoneMode.displayLabel,
                    onClick = onJumpToSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_settings_card")
                )
                MetricTile(
                    label = "Sello JPEG",
                    value = "${settings.jpegQuality}%",
                    caption = "Alerta ±${settings.gpsAmberThresholdMeters} m",
                    onClick = onJumpToStorage,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_storage_card")
                )
            }
        }

        item {
            StampBandLivePreview(
                dateTimeLine = stampDate,
                pointCode = settings.stickyPointCode.ifBlank { "PMF-03" },
                coordLine = formattedCoord,
                showCoords = settings.showCoordinatesInStamp,
                showBoxes = settings.drawBoxesOnStamp
            )
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = value,
                fontFamily = AtkinsonHyperlegible,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StampBandLivePreview(
    dateTimeLine: String,
    pointCode: String,
    coordLine: String,
    showCoords: Boolean,
    showBoxes: Boolean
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vista previa del sello",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (showBoxes) "CAJAS SÍ" else "CAJAS NO",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (showBoxes) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            ) {
                // Banda negra superior
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$dateTimeLine   Punto $pointCode",
                        fontFamily = AtkinsonHyperlegible,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    if (showCoords) {
                        Text(
                            text = coordLine,
                            fontFamily = AtkinsonHyperlegible,
                            fontSize = 10.sp,
                            color = Color(0xFFE0E0E0)
                        )
                    }
                }

                // Foto central intacta entre bandas (franjas planas sin degradado)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7f)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            color = Color(0xFF3D6A87),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height * 0.58f)
                        )
                        drawRect(
                            color = Color(0xFF28495F),
                            topLeft = Offset(0f, size.height * 0.58f),
                            size = Size(size.width, size.height * 0.42f)
                        )
                        drawLine(
                            color = Color(0x55FFFFFF),
                            start = Offset(0f, size.height * 0.58f),
                            end = Offset(size.width, size.height * 0.58f),
                            strokeWidth = 2f
                        )
                        val birds = listOf(
                            Offset(size.width * 0.24f, size.height * 0.52f),
                            Offset(size.width * 0.49f, size.height * 0.47f),
                            Offset(size.width * 0.72f, size.height * 0.55f)
                        )
                        birds.forEach { center ->
                            drawCircle(
                                color = Color(0xFF08131B),
                                radius = size.minDimension * 0.08f,
                                center = center
                            )
                            drawOval(
                                color = Color(0xFF08131B),
                                topLeft = Offset(center.x - size.minDimension * 0.14f, center.y),
                                size = Size(size.minDimension * 0.28f, size.minDimension * 0.11f)
                            )
                            if (showBoxes) {
                                drawRoundRect(
                                    color = NightPrimary,
                                    topLeft = Offset(
                                        center.x - size.minDimension * 0.18f,
                                        center.y - size.minDimension * 0.12f
                                    ),
                                    size = Size(size.minDimension * 0.36f, size.minDimension * 0.29f),
                                    cornerRadius = CornerRadius(4f, 4f),
                                    style = Stroke(width = 3f)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Foto sin texto encima",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xCCFFFFFF),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }

                // Banda negra inferior
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tagua común – 2",
                        fontFamily = AtkinsonHyperlegible,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Sin asignar – 1",
                        fontFamily = AtkinsonHyperlegible,
                        fontSize = 11.sp,
                        color = Color(0xFFD0D0D0)
                    )
                    Text(
                        text = "Total: 3",
                        fontFamily = AtkinsonHyperlegible,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NightPrimary
                    )
                }
            }
        }
    }
}
