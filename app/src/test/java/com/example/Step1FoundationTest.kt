package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.geo.UtmConverter
import com.example.data.local.AvesCountDatabase
import com.example.data.local.CaptureStatus
import com.example.data.local.CoordSource
import com.example.data.local.CoordinateFormat
import com.example.data.local.SpeciesCatalog
import com.example.data.local.UNASSIGNED_GROUP_LABEL
import com.example.data.local.UtmZoneMode
import com.example.data.media.MediaStoreHelper
import com.example.data.repository.BirdSurveyRepository
import com.example.data.repository.BoxDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Step1FoundationTest {

    private lateinit var context: Context
    private lateinit var database: AvesCountDatabase
    private lateinit var catalog: SpeciesCatalog
    private lateinit var repository: BirdSurveyRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = AvesCountDatabase.createInMemory(context)
        catalog = SpeciesCatalog.fromJson(
            """
            [
              {"common_name": "Tagua común", "scientific_name": "Fulica armillata", "group": "Humedales"},
              {"common_name": "Águila mora", "scientific_name": "Geranoaetus melanoleucus", "group": "Rapaces"},
              {"common_name": "Pato jergón grande", "scientific_name": "Anas georgica", "group": "Humedales"}
            ]
            """.trimIndent()
        )
        repository = BirdSurveyRepository(database, database.birdSurveyDao(), catalog)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `draft autosave balances manual override into Sin asignar`() = runBlocking {
        val captureId = repository.createDraftCapture(
            pointCode = "PMF-03",
            originalPath = "Pictures/AvesCount/Originals/ORIG_PMF-03.jpg",
            latitude = -33.047238,
            longitude = -71.612688,
            gpsAccuracyMeters = 4.2f,
            coordSource = CoordSource.GPS,
            utmZone = "19H",
            detectedBoxes = listOf(
                BoxDraft(0.1f, 0.2f, 0.3f, 0.4f, 0.88f),
                BoxDraft(0.4f, 0.2f, 0.6f, 0.4f, 0.72f)
            )
        )

        var detail = repository.observeCapture(captureId).first()
        assertNotNull(detail)
        assertEquals(CaptureStatus.DRAFT, detail!!.statusEnum)
        assertEquals(2, detail.effectiveTotal)
        assertEquals(listOf("Aves: 2"), detail.buildStampBottomLines())

        // Override total to 5 -> 3 unassigned go into "Sin asignar"
        repository.updateManualCount(captureId, 5)
        detail = repository.observeCapture(captureId).first()!!
        assertEquals(5, detail.effectiveTotal)
        assertEquals(3, detail.unassignedCount)
        val unassignedLine = detail.speciesSummary.firstOrNull { it.label == UNASSIGNED_GROUP_LABEL }
        assertNotNull(unassignedLine)
        assertEquals(3, unassignedLine!!.count)
        assertTrue(detail.buildStampBottomLines().contains("Total: 5"))
    }

    @Test
    fun `finalize prunes empty groups and renumbers default groups`() = runBlocking {
        val captureId = repository.createDraftCapture(
            pointCode = "LAG-01",
            originalPath = "Pictures/AvesCount/Originals/ORIG_LAG-01.jpg",
            detectedBoxes = listOf(
                BoxDraft(0.1f, 0.1f, 0.2f, 0.2f),
                BoxDraft(0.3f, 0.3f, 0.4f, 0.4f)
            )
        )
        val initial = repository.observeCapture(captureId).first()!!
        val firstBox = initial.activeBoxes.first()
        val secondBox = initial.activeBoxes.last()

        // Create Especie 2 (empty after leaving boxes in Especie 1) and Especie 3 (gets second box)
        repository.createGroupAndAssign(captureId, emptyList(), "Especie 2", isDefaultNumbered = true)
        repository.createGroupAndAssign(captureId, listOf(secondBox.id), "Especie 3", isDefaultNumbered = true)
        // Soft-delete first box so Especie 1 becomes empty
        repository.softDeleteBox(firstBox.id)

        repository.finalizeCapture(captureId, stampedPath = "Pictures/AvesCount/Stamped/STAMP_LAG-01.jpg")
        val finalized = repository.observeCapture(captureId).first()!!

        assertEquals(CaptureStatus.COMPLETED, finalized.statusEnum)
        assertEquals(1, finalized.groups.size)
        assertEquals("Especie 1", finalized.groups.first().label)
    }

    @Test
    fun `species search is accent insensitive`() {
        val taguaMatches = repository.searchSpeciesSync("tagua")
        assertEquals(1, taguaMatches.size)
        assertEquals("Tagua común", taguaMatches.first().commonName)

        val aguilaMatches = repository.searchSpeciesSync("aguila")
        assertEquals(1, aguilaMatches.size)
        assertEquals("Águila mora", aguilaMatches.first().commonName)
    }

    @Test
    fun `utm converter projects central chile into zone 19H`() {
        val utm19 = UtmConverter.fromWgs84(-33.047238, -71.612688, UtmZoneMode.FIXED_19)
        assertEquals(19, utm19.zoneNumber)
        assertEquals('H', utm19.zoneLetter)
        assertTrue("Expected easting around 256k, got ${utm19.easting}", utm19.easting in 250000.0..265000.0)
        assertTrue("Expected northing around 6340k, got ${utm19.northing}", utm19.northing in 6335000.0..6345000.0)

        val manualLabel = UtmConverter.formatCoordinate(
            latitude = -33.047238,
            longitude = -71.612688,
            format = CoordinateFormat.UTM,
            zoneMode = UtmZoneMode.FIXED_19,
            isManual = true
        )
        assertTrue(manualLabel.contains("Coord. manuales"))
    }

    @Test
    fun `media store helper formats exif dms and sanitized filenames`() {
        val helper = MediaStoreHelper(context)
        val fileName = helper.buildFileName("STAMP", "PMF 03/A", 1700000000000L)
        assertTrue(fileName.startsWith("STAMP_PMF_03_A_"))
        assertTrue(fileName.endsWith(".jpg"))

        val dms = MediaStoreHelper.decimalToExifDms(-33.047238)
        assertTrue(dms.startsWith("33/1,"))
    }

    @Test
    fun `merged manifest contains zero internet permission`() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("Manifest must NOT request INTERNET", "android.permission.INTERNET" in perms)
        assertFalse("Manifest must NOT request READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_IMAGES" in perms)
    }
}
