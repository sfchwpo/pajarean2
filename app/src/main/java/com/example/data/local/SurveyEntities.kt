package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "captures",
    indices = [
        Index(value = ["created_at_millis"]),
        Index(value = ["point_code"]),
        Index(value = ["status"])
    ]
)
data class CaptureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "point_code") val pointCode: String = "",
    @ColumnInfo(name = "status") val status: String = CaptureStatus.DRAFT.dbValue,
    @ColumnInfo(name = "original_path") val originalPath: String = "",
    @ColumnInfo(name = "original_uri") val originalUri: String? = null,
    @ColumnInfo(name = "stamped_path") val stampedPath: String? = null,
    @ColumnInfo(name = "stamped_uri") val stampedUri: String? = null,
    @ColumnInfo(name = "image_width") val imageWidth: Int = 0,
    @ColumnInfo(name = "image_height") val imageHeight: Int = 0,
    // Full double-precision WGS84 coordinates
    @ColumnInfo(name = "latitude") val latitude: Double? = null,
    @ColumnInfo(name = "longitude") val longitude: Double? = null,
    @ColumnInfo(name = "gps_accuracy_meters") val gpsAccuracyMeters: Float? = null,
    @ColumnInfo(name = "coord_source") val coordSource: String = CoordSource.NONE.dbValue,
    @ColumnInfo(name = "utm_zone") val utmZone: String = "19H",
    // Detector vs manual counts: manual always wins when non-null
    @ColumnInfo(name = "count_detected") val countDetected: Int = 0,
    @ColumnInfo(name = "count_manual") val countManual: Int? = null,
    @ColumnInfo(name = "notes") val notes: String = ""
)

@Entity(
    tableName = "species_groups",
    foreignKeys = [
        ForeignKey(
            entity = CaptureEntity::class,
            parentColumns = ["id"],
            childColumns = ["capture_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["capture_id"]),
        Index(value = ["capture_id", "sort_order"])
    ]
)
data class SpeciesGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "capture_id") val captureId: Long,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "scientific_name") val scientificName: String? = null,
    @ColumnInfo(name = "is_default_numbered") val isDefaultNumbered: Boolean = true,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)

@Entity(
    tableName = "detection_boxes",
    foreignKeys = [
        ForeignKey(
            entity = CaptureEntity::class,
            parentColumns = ["id"],
            childColumns = ["capture_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SpeciesGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["capture_id"]),
        Index(value = ["group_id"])
    ]
)
data class DetectionBoxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "capture_id") val captureId: Long,
    @ColumnInfo(name = "group_id") val groupId: Long? = null,
    // Normalized [0f..1f] coordinates independent of display scale or EXIF rotation
    @ColumnInfo(name = "left_norm") val leftNorm: Float,
    @ColumnInfo(name = "top_norm") val topNorm: Float,
    @ColumnInfo(name = "right_norm") val rightNorm: Float,
    @ColumnInfo(name = "bottom_norm") val bottomNorm: Float,
    @ColumnInfo(name = "confidence") val confidence: Float = 1.0f,
    @ColumnInfo(name = "is_manual") val isManual: Boolean = false,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recent_species",
    indices = [
        Index(value = ["common_name"], unique = true),
        Index(value = ["last_used_millis"])
    ]
)
data class RecentSpeciesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "common_name") val commonName: String,
    @ColumnInfo(name = "scientific_name") val scientificName: String,
    @ColumnInfo(name = "last_used_millis") val lastUsedMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "use_count") val useCount: Int = 1
)
