package com.example

import com.example.capture.NormBox
import com.example.capture.StampInfo
import com.example.capture.StampText
import com.example.capture.fitRect
import com.example.capture.hitTest
import com.example.data.local.CoordinateFormat
import com.example.data.local.UtmZoneMode
import com.example.data.location.BestFixSelector
import com.example.data.location.GpsFix
import com.example.detection.DetectionGeometry
import com.example.detection.PxBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Step2CaptureTest {

    @Test
    fun tilesCoverWholeImageWithOverlap() {
        val w = 4000; val h = 3000
        val tiles = DetectionGeometry.planTiles(w, h)
        assertTrue(tiles.all { it.width == 640 && it.height == 640 })
        assertTrue(tiles.all { it.x >= 0 && it.y >= 0 && it.x + it.width <= w && it.y + it.height <= h })
        // every pixel column/row is covered
        val xs = DetectionGeometry.axisOffsets(w)
        assertEquals(0, xs.first()); assertEquals(w - 640, xs.last())
        xs.zipWithNext().forEach { (a, b) -> assertTrue(b - a <= 512) } // 20% overlap => stride <= 512
        assertEquals(xs.size * DetectionGeometry.axisOffsets(h).size, tiles.size)
    }

    @Test
    fun smallImageGivesSingleTile() {
        assertEquals(1, DetectionGeometry.planTiles(500, 400).size)
        assertEquals(1, DetectionGeometry.planTiles(640, 640).size)
    }

    @Test
    fun nmsMergesDuplicatesAtIou05() {
        val a = PxBox(0f, 0f, 100f, 100f, 0.9f)
        val dup = PxBox(5f, 5f, 105f, 105f, 0.6f)      // IoU ~0.82 -> removed
        val apart = PxBox(300f, 300f, 400f, 400f, 0.5f)
        val result = DetectionGeometry.nms(listOf(dup, apart, a))
        assertEquals(2, result.size)
        assertEquals(0.9f, result.first().score, 0f)
    }

    @Test
    fun nestedPartialBoxIsNotCountedAsSecondBird() {
        val whole = PxBox(100f, 100f, 400f, 400f, 0.8f)
        val head = PxBox(150f, 110f, 260f, 200f, 0.6f) // IoU with whole ~0.11, so NMS keeps it
        val merged = DetectionGeometry.suppressContained(DetectionGeometry.nms(listOf(whole, head)))
        assertEquals(1, merged.size)
        assertEquals(whole, merged.single())
    }

    @Test
    fun largerNestedBoxWinsEvenWithLowerScore() {
        val part = PxBox(150f, 110f, 260f, 200f, 0.9f)
        val whole = PxBox(100f, 100f, 400f, 400f, 0.5f)
        assertEquals(listOf(whole), DetectionGeometry.suppressContained(listOf(part, whole)))
    }

    @Test
    fun separateBirdsAreBothKept() {
        val a = PxBox(0f, 0f, 100f, 100f, 0.9f)
        val b = PxBox(500f, 500f, 600f, 600f, 0.8f)
        val touching = PxBox(90f, 0f, 190f, 100f, 0.7f) // overlaps a by 10% of its width
        assertEquals(3, DetectionGeometry.suppressContained(listOf(a, b, touching)).size)
    }

    @Test
    fun tilesOnlyWhenFullFrameEmptyOrHuge() {
        assertEquals(false, DetectionGeometry.shouldTile(1, 4000, 3000))
        assertEquals(true, DetectionGeometry.shouldTile(0, 4000, 3000))
        assertEquals(true, DetectionGeometry.shouldTile(2, 8000, 6000))
    }

    @Test
    fun nmsKeepsBoxesBelowThreshold() {
        val a = PxBox(0f, 0f, 100f, 100f, 0.9f)
        val b = PxBox(60f, 0f, 160f, 100f, 0.8f) // IoU = 40/160 = 0.25
        assertEquals(2, DetectionGeometry.nms(listOf(a, b)).size)
    }

    @Test
    fun bestFixKeepsLowestAccuracyWithinTenSeconds() {
        val s = 1_000_000_000L
        val buf = listOf(
            BestFixSelector.Sample(GpsFix(0.0, 0.0, 3f), 0L),          // 12 s old at now=12s -> dropped
            BestFixSelector.Sample(GpsFix(1.0, 1.0, 9f), 5 * s),
            BestFixSelector.Sample(GpsFix(2.0, 2.0, 6f), 8 * s)
        )
        assertEquals(6f, BestFixSelector.best(buf, 12 * s)!!.accuracyMeters, 0f)
        assertNull(BestFixSelector.best(buf, 30 * s))
    }

    @Test
    fun fitRectLetterboxes() {
        val r = fitRect(1000f, 1000f, 200f, 100f)
        assertEquals(0f, r.left, 0.01f); assertEquals(250f, r.top, 0.01f)
        assertEquals(1000f, r.width, 0.01f); assertEquals(500f, r.height, 0.01f)
    }

    @Test
    fun hitTestPicksSmallestContainingBox() {
        val big = NormBox(1, 0f, 0f, 1f, 1f)
        val small = NormBox(2, 0.4f, 0.4f, 0.6f, 0.6f)
        assertEquals(2L, hitTest(listOf(big, small), 0.5f, 0.5f)!!.id)
        assertEquals(1L, hitTest(listOf(big, small), 0.1f, 0.1f)!!.id)
        assertNull(hitTest(listOf(small), 0.1f, 0.1f))
    }

    @Test
    fun stampTextHasDatePointUtmAndAves() {
        val info = StampInfo(
            capturedAtMillis = 0L, pointCode = "P7", latitude = -33.45, longitude = -70.66,
            accuracyMeters = 5f, total = 12, showCoordinates = true,
            coordinateFormat = CoordinateFormat.UTM, utmZoneMode = UtmZoneMode.FIXED_19
        )
        val top = StampText.topLines(info)
        assertTrue(top[0].contains("Punto: P7"))
        assertTrue(top[1].startsWith("UTM 19"))
        assertEquals("Aves: 12", StampText.bottomLine(12))
        assertEquals(1, StampText.topLines(info.copy(showCoordinates = false)).size)
        assertNotNull(top)
    }
}
