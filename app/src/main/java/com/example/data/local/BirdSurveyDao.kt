package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BirdSurveyDao {

    // Drafts pinned to top, then newest capture date/time and sampling point code
    @Transaction
    @Query(
        """
        SELECT * FROM captures
        ORDER BY
            CASE WHEN status = 'draft' THEN 0 ELSE 1 END ASC,
            created_at_millis DESC,
            point_code ASC
        """
    )
    fun observeAllCapturesWithDetails(): Flow<List<CaptureWithDetails>>

    @Transaction
    @Query("SELECT * FROM captures WHERE id = :captureId")
    fun observeCaptureWithDetails(captureId: Long): Flow<CaptureWithDetails?>

    @Transaction
    @Query("SELECT * FROM captures WHERE id = :captureId")
    suspend fun getCaptureWithDetails(captureId: Long): CaptureWithDetails?

    @Query("SELECT COUNT(*) FROM captures")
    fun observeTotalCaptureCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM captures WHERE status = 'draft'")
    fun observeDraftCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM detection_boxes WHERE is_deleted = 0")
    fun observeActiveBoxCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCapture(capture: CaptureEntity): Long

    @Update
    suspend fun updateCapture(capture: CaptureEntity)

    @Query("DELETE FROM captures WHERE id = :captureId")
    suspend fun deleteCaptureById(captureId: Long)

    @Query("UPDATE captures SET point_code = :pointCode, updated_at_millis = :updatedAt WHERE id = :captureId")
    suspend fun updatePointCode(captureId: Long, pointCode: String, updatedAt: Long)

    @Query("UPDATE captures SET count_manual = :manualCount, updated_at_millis = :updatedAt WHERE id = :captureId")
    suspend fun updateManualCount(captureId: Long, manualCount: Int?, updatedAt: Long)

    @Query(
        """
        UPDATE captures
        SET latitude = :lat,
            longitude = :lon,
            gps_accuracy_meters = :accuracyMeters,
            coord_source = :coordSource,
            utm_zone = :utmZone,
            updated_at_millis = :updatedAt
        WHERE id = :captureId
        """
    )
    suspend fun updateCoordinates(
        captureId: Long,
        lat: Double?,
        lon: Double?,
        accuracyMeters: Float?,
        coordSource: String,
        utmZone: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE captures
        SET status = :status,
            stamped_path = :stampedPath,
            stamped_uri = :stampedUri,
            updated_at_millis = :updatedAt
        WHERE id = :captureId
        """
    )
    suspend fun markCaptureStatus(
        captureId: Long,
        status: String,
        stampedPath: String?,
        stampedUri: String?,
        updatedAt: Long
    )

    // Species groups
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: SpeciesGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<SpeciesGroupEntity>): List<Long>

    @Update
    suspend fun updateGroup(group: SpeciesGroupEntity)

    @Query("SELECT * FROM species_groups WHERE capture_id = :captureId ORDER BY sort_order ASC")
    suspend fun getGroupsForCapture(captureId: Long): List<SpeciesGroupEntity>

    @Query("DELETE FROM species_groups WHERE id = :groupId")
    suspend fun deleteGroupById(groupId: Long)

    // Detection boxes
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBox(box: DetectionBoxEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBoxes(boxes: List<DetectionBoxEntity>): List<Long>

    @Query("SELECT * FROM detection_boxes WHERE capture_id = :captureId")
    suspend fun getBoxesForCapture(captureId: Long): List<DetectionBoxEntity>

    @Query("UPDATE detection_boxes SET is_deleted = :isDeleted WHERE id = :boxId")
    suspend fun setBoxDeleted(boxId: Long, isDeleted: Boolean)

    @Query("UPDATE detection_boxes SET group_id = :groupId WHERE id IN (:boxIds)")
    suspend fun assignBoxesToGroup(boxIds: List<Long>, groupId: Long)

    // Recent species
    @Query("SELECT * FROM recent_species ORDER BY last_used_millis DESC LIMIT :limit")
    fun observeRecentSpecies(limit: Int = 10): Flow<List<RecentSpeciesEntity>>

    @Query("SELECT * FROM recent_species WHERE common_name = :commonName LIMIT 1")
    suspend fun getRecentSpeciesByName(commonName: String): RecentSpeciesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentSpecies(species: RecentSpeciesEntity)

    @Query("DELETE FROM recent_species")
    suspend fun clearRecentSpecies()
}
