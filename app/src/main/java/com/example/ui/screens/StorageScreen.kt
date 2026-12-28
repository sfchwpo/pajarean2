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
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OfflineGreen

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
                    text = "MediaStore & EXIF",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Android scoped storage (API $apiLevel) • Zero gallery permissions on API 29+",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            PathCard(
                title = "Untouched Originals",
                relativePath = mediaStoreHelper.originalsRelativePath,
                detail = "Raw camera/picker bytes saved immediately as draft before detection runs."
            )
        }

        item {
            PathCard(
                title = "Stamped Copies (EXIF)",
                relativePath = mediaStoreHelper.stampedRelativePath,
                detail = "Full-resolution JPEG (${settings.jpegQuality}%) with black top/bottom bands. EXIF written to seekable temp file prior to IS_PENDING MediaStore commit."
            )
        }

        item {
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Manifest privacy status",
                            tint = OfflineGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Manifest Permission Audit",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    AuditRow("android.permission.INTERNET", "REMOVED (tools:node=\"remove\")")
                    AuditRow("ACCESS_NETWORK_STATE", "REMOVED (tools:node=\"remove\")")
                    AuditRow("READ_MEDIA_IMAGES / READ_EXTERNAL", "NOT DECLARED (Photo Picker)")
                    AuditRow("WRITE_EXTERNAL_STORAGE", "maxSdkVersion=28 fallback only")
                    AuditRow("EXIF Tags Written", "DateTime, GPS Lat/Lon, Description")
                }
            }
        }

        item {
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationSearching,
                            contentDescription = "Offline UTM projection",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Offline WGS84 → UTM Check",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Reference WGS84: -33.047238, -71.612688 (Central Chile)",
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
                                text = "Zone 18 (Fixed): ${zone18.formatForStamp()}",
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Zone 19 (Default): ${zone19.formatForStamp()}",
                                fontFamily = JetBrainsMono,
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    contentDescription = "MediaStore folder",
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
                    fontFamily = JetBrainsMono,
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
            fontFamily = JetBrainsMono,
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = OfflineGreen
        )
    }
}
