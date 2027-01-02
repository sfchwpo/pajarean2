package com.example.detection

import android.content.Context
import android.graphics.Bitmap
import com.example.data.repository.BoxDraft
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline MediaPipe ObjectDetector (assets/efficientdet_lite0.tflite), "bird" only.
 * Full-frame pass first; 640 px tiles (20% overlap) only as a fallback. Merged with NMS (IoU 0.5)
 * plus nested-box suppression so one bird is not counted twice.
 */
class BirdDetector(private val context: Context) {

    suspend fun detect(bitmap: Bitmap, confidenceThreshold: Float): List<BoxDraft> =
        withContext(Dispatchers.Default) {
            val options = ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET).build())
                .setRunningMode(RunningMode.IMAGE)
                .setCategoryAllowlist(listOf("bird"))
                .setScoreThreshold(confidenceThreshold)
                .setMaxResults(MAX_RESULTS)
                .build()
            val detector = ObjectDetector.createFromOptions(context, options)
            try {
                val w = bitmap.width
                val h = bitmap.height
                val all = mutableListOf<PxBox>()
                // Full-frame pass
                all += run(detector, bitmap, 0, 0)
                // Tile passes only when the full frame found nothing (or the photo is huge): tiling a frame
                // that already has a detection mostly produces partial-bird duplicates.
                val tiles = DetectionGeometry.planTiles(w, h)
                if (tiles.size > 1 && DetectionGeometry.shouldTile(all.size, w, h)) {
                    for (t in tiles) {
                        val crop = Bitmap.createBitmap(bitmap, t.x, t.y, t.width, t.height)
                        try {
                            all += run(detector, crop, t.x, t.y)
                        } finally {
                            if (crop !== bitmap) crop.recycle()
                        }
                    }
                }
                DetectionGeometry.suppressContained(
                    DetectionGeometry.nms(all.map { it.clampTo(w.toFloat(), h.toFloat()) })
                )
                    .filter { it.area > 0f }
                    .sortedWith(compareBy({ it.top }, { it.left }))
                    .map {
                        BoxDraft(
                            leftNorm = it.left / w, topNorm = it.top / h,
                            rightNorm = it.right / w, bottomNorm = it.bottom / h,
                            confidence = it.score, isManual = false
                        )
                    }
            } finally {
                detector.close()
            }
        }

    private fun run(detector: ObjectDetector, bmp: Bitmap, dx: Int, dy: Int): List<PxBox> {
        val result = detector.detect(BitmapImageBuilder(bmp).build())
        return result.detections().mapNotNull { d ->
            val cat = d.categories().firstOrNull() ?: return@mapNotNull null
            if (cat.categoryName() != "bird") return@mapNotNull null
            val r = d.boundingBox()
            PxBox(r.left, r.top, r.right, r.bottom, cat.score()).offset(dx.toFloat(), dy.toFloat())
        }
    }

    companion object {
        const val MODEL_ASSET = "efficientdet_lite0.tflite"
        private const val MAX_RESULTS = 300
    }
}
