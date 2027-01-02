package com.example.detection

import kotlin.math.max
import kotlin.math.min

/** Pure-Kotlin pixel rectangle (android.graphics.RectF is stubbed on the plain JVM). */
data class PxBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val score: Float = 1f
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val area: Float get() = max(0f, width) * max(0f, height)

    fun offset(dx: Float, dy: Float) = copy(left = left + dx, top = top + dy, right = right + dx, bottom = bottom + dy)

    fun clampTo(w: Float, h: Float) = copy(
        left = left.coerceIn(0f, w), top = top.coerceIn(0f, h),
        right = right.coerceIn(0f, w), bottom = bottom.coerceIn(0f, h)
    )
}

data class Tile(val x: Int, val y: Int, val width: Int, val height: Int)

object DetectionGeometry {
    const val TILE_SIZE = 640
    const val OVERLAP = 0.20f
    const val IOU_THRESHOLD = 0.5f

    /** Fraction of the smaller box that must lie inside another box to count as the same bird. */
    const val CONTAINMENT_THRESHOLD = 0.7f

    /** Photos whose long side exceeds this are always tiled (the model input is only ~320 px). */
    const val LARGE_IMAGE_SIDE = 6000

    /** Tile when the full-frame pass found nothing, or when the photo is huge. */
    fun shouldTile(fullFrameCount: Int, width: Int, height: Int): Boolean =
        fullFrameCount == 0 || max(width, height) > LARGE_IMAGE_SIDE

    /** Share of the smaller box that lies inside the other one (1 = fully nested). */
    fun containment(a: PxBox, b: PxBox): Float {
        val iw = min(a.right, b.right) - max(a.left, b.left)
        val ih = min(a.bottom, b.bottom) - max(a.top, b.top)
        if (iw <= 0f || ih <= 0f) return 0f
        val smaller = min(a.area, b.area)
        return if (smaller <= 0f) 0f else (iw * ih) / smaller
    }

    /**
     * Collapses nested boxes (e.g. a tile box on a bird's head inside the full-frame box of the whole bird),
     * which IoU-based NMS keeps because their IoU is low. The larger box of a nested pair wins.
     */
    fun suppressContained(boxes: List<PxBox>, threshold: Float = CONTAINMENT_THRESHOLD): List<PxBox> {
        val kept = mutableListOf<PxBox>()
        for (b in boxes.sortedByDescending { it.score }) {
            val i = kept.indexOfFirst { containment(it, b) >= threshold }
            when {
                i < 0 -> kept += b
                b.area > kept[i].area -> kept[i] = b
            }
        }
        return kept
    }

    /** Start offsets along one axis; last tile is clamped to dim - tile so edges are always covered. */
    fun axisOffsets(dim: Int, tile: Int = TILE_SIZE, overlap: Float = OVERLAP): List<Int> {
        if (dim <= tile) return listOf(0)
        val stride = max(1, (tile * (1f - overlap)).toInt())
        val out = mutableListOf<Int>()
        var pos = 0
        while (pos + tile < dim) {
            out += pos
            pos += stride
        }
        out += dim - tile
        return out.distinct()
    }

    /** 640 px tiles with 20% overlap. Images smaller than a tile produce a single (smaller) tile. */
    fun planTiles(width: Int, height: Int, tile: Int = TILE_SIZE, overlap: Float = OVERLAP): List<Tile> {
        val xs = axisOffsets(width, tile, overlap)
        val ys = axisOffsets(height, tile, overlap)
        return ys.flatMap { y -> xs.map { x -> Tile(x, y, min(tile, width), min(tile, height)) } }
    }

    fun iou(a: PxBox, b: PxBox): Float {
        val iw = min(a.right, b.right) - max(a.left, b.left)
        val ih = min(a.bottom, b.bottom) - max(a.top, b.top)
        if (iw <= 0f || ih <= 0f) return 0f
        val inter = iw * ih
        val union = a.area + b.area - inter
        return if (union <= 0f) 0f else inter / union
    }

    /** Greedy NMS, highest score first. */
    fun nms(boxes: List<PxBox>, iouThreshold: Float = IOU_THRESHOLD): List<PxBox> {
        val kept = mutableListOf<PxBox>()
        for (b in boxes.sortedByDescending { it.score }) {
            if (kept.none { iou(it, b) > iouThreshold }) kept += b
        }
        return kept
    }
}
