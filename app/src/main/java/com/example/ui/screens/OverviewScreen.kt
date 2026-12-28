package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.geo.UtmConverter
import com.example.data.settings.SurveySettings
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OfflineGreen
import com.example.ui.theme.Pine700
import com.example.ui.theme.Pine800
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("overview_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeroBanner()
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "SQLite Captures",
                    value = totalCaptures.toString(),
                    caption = "$draftCount drafts pending",
                    icon = Icons.Rounded.Storage,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onJumpToDatabase,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_captures_card")
                )
                MetricTile(
                    label = "Active Boxes",
                    value = activeBoxCount.toString(),
                    caption = "$catalogSize species JSON",
                    icon = Icons.Rounded.LocationOn,
                    accent = AmberSignal,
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
                    label = "UTM / Format",
                    value = settings.coordinateFormat.storageKey.uppercase(Locale.ROOT),
                    caption = settings.utmZoneMode.displayLabel,
                    icon = Icons.Rounded.Tune,
                    accent = OfflineGreen,
                    onClick = onJumpToSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_settings_card")
                )
                MetricTile(
                    label = "JPEG Stamp",
                    value = "${settings.jpegQuality}%",
                    caption = "±${settings.gpsAmberThresholdMeters} m alert",
                    icon = Icons.Rounded.FolderOpen,
                    accent = MaterialTheme.colorScheme.primary,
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

        item {
            Step1ChecklistCard()
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun HeroBanner() {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Pine800,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, Pine700),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = Color(0x332D8A68),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Offline privacy indicator",
                                tint = Color(0xFF96E3C3),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "OFFLINE • ZERO INTERNET",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5F5E7)
                            )
                        }
                    }

                    Text(
                        text = "STEP 1",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberSignal
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art_1798482871665),
                        contentDescription = "AvesCount emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "AvesCount",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFF5F3ED)
                        )
                        Text(
                            text = "Android Field Bird Survey Foundation",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC2D4CC)
                        )
                    }
                }

                Text(
                    text = "SQLite (Room) schema, DataStore settings provider, offline WGS84→UTM projection, and scoped MediaStore EXIF helper are ready for Step 2 (Camera & Detection).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFDCE7E2)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    caption: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    text = "Stamp Band Live Preview",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (showBoxes) "BOXES ON" else "BOXES OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (showBoxes) AmberSignal else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            ) {
                // Top black band
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$dateTimeLine   Punto $pointCode",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    if (showCoords) {
                        Text(
                            text = coordLine,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = Color(0xFFE0E0E0)
                        )
                    }
                }

                // Untouched central frame mock canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7f)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Flat solid sky band
                        drawRect(
                            color = Color(0xFF3A5C57),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height * 0.58f)
                        )
                        // Flat solid water band
                        drawRect(
                            color = Color(0xFF284742),
                            topLeft = Offset(0f, size.height * 0.58f),
                            size = Size(size.width, size.height * 0.42f)
                        )
                        // Horizon line
                        drawLine(
                            color = Color(0x55FFFFFF),
                            start = Offset(0f, size.height * 0.58f),
                            end = Offset(size.width, size.height * 0.58f),
                            strokeWidth = 2f
                        )
                        // Three subtle bird silhouettes
                        val birds = listOf(
                            Offset(size.width * 0.24f, size.height * 0.52f),
                            Offset(size.width * 0.49f, size.height * 0.47f),
                            Offset(size.width * 0.72f, size.height * 0.55f)
                        )
                        birds.forEach { center ->
                            drawCircle(
                                color = Color(0xFF0E1715),
                                radius = size.minDimension * 0.08f,
                                center = center
                            )
                            drawOval(
                                color = Color(0xFF0E1715),
                                topLeft = Offset(center.x - size.minDimension * 0.14f, center.y),
                                size = Size(size.minDimension * 0.28f, size.minDimension * 0.11f)
                            )
                            if (showBoxes) {
                                drawRoundRect(
                                    color = AmberSignal,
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
                        text = "Photo untouched inside bands",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xCCFFFFFF),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }

                // Bottom black band
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tagua común – 2",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Sin asignar – 1",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = Color(0xFFD0D0D0)
                    )
                    Text(
                        text = "Total: 3",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AmberSignal
                    )
                }
            }
        }
    }
}

@Composable
private fun Step1ChecklistCard() {
    val modules = listOf(
        "SQLite Schema & Repository" to "captures, species_groups, detection_boxes, recent_species (Room + Flow)",
        "Settings Provider" to "DataStore Preferences + StateFlow (UTM, sensitivity, GPS alert, point code)",
        "MediaStore & EXIF Helper" to "Scoped storage Originals/Stamped, IS_PENDING atomic commit, FileProvider CSV",
        "Regional Species JSON" to "Offline accent-insensitive search & recent-picks ordering"
    )
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Step 1 Foundation Modules",
                style = MaterialTheme.typography.titleMedium
            )
            modules.forEach { (title, subtitle) ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Ready",
                        tint = OfflineGreen,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
