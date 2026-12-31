package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.geo.UtmConverter
import com.example.data.local.UtmZoneMode
import com.example.data.media.MediaStoreHelper
import com.example.data.settings.SurveySettings
import com.example.ui.theme.AtkinsonHyperlegible

@Composable
fun StorageScreen(
    mediaStoreHelper: MediaStoreHelper,
    settings: SurveySettings,
    modifier: Modifier = Modifier
) {
    val apiLevel = Build.VERSION.SDK_INT
    val sampleLat = -33.047238
    val sampleLon = -71.612688
    val zone18 = UtmConverter.fromWgs84(sampleLat, sampleLon, UtmZoneMode.FIXED_18)
    val zone19 = UtmConverter.fromWgs84(sampleLat, sampleLon, UtmZoneMode.FIXED_19)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("storage_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Almacenamiento y EXIF",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Almacenamiento seguro Android (API $apiLevel) • Sin permisos de galería en API 29+",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            PathCard(
                title = "Originales intactos",
                relativePath = mediaStoreHelper.originalsRelativePath,
                detail = "Bytes originales guardados al instante como borrador antes de ejecutar la detección."
            )
        }

        item {
            PathCard(
                title = "Copias selladas (EXIF)",
                relativePath = mediaStoreHelper.stampedRelativePath,
                detail = "JPEG a resolución completa (${settings.jpegQuality}%) con bandas negras superior e inferior. EXIF escrito antes de publicar en MediaStore."
            )
        }

        item {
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Estado de permisos del manifiesto",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Auditoría de permisos",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    AuditRow("android.permission.INTERNET", "ELIMINADO (tools:node=\"remove\")")
                    AuditRow("ACCESS_NETWORK_STATE", "ELIMINADO (tools:node=\"remove\")")
                    AuditRow("READ_MEDIA_IMAGES / READ_EXTERNAL", "NO DECLARADO (Selector de fotos)")
                    AuditRow("WRITE_EXTERNAL_STORAGE", "Solo respaldo maxSdkVersion=28")
                    AuditRow("Etiquetas EXIF escritas", "Fecha/hora, GPS Lat/Lon, Descripción")
                }
            }
        }

        item {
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationSearching,
                            contentDescription = "Proyección UTM local",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Prueba local WGS84 → UTM",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Referencia WGS84: -33.047238, -71.612688 (Chile central)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Zona 18 (Fija): ${zone18.formatForStamp()}",
                                fontFamily = AtkinsonHyperlegible,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Zona 19 (Por defecto): ${zone19.formatForStamp()}",
                                fontFamily = AtkinsonHyperlegible,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun PathCard(
    title: String,
    relativePath: String,
    detail: String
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = "Carpeta de MediaStore",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = relativePath,
                    fontFamily = AtkinsonHyperlegible,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuditRow(permission: String, status: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = permission,
            fontFamily = AtkinsonHyperlegible,
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}
