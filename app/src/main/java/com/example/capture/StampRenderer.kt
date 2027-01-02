package com.example.capture

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.data.geo.UtmConverter
import com.example.data.local.CoordinateFormat
import com.example.data.local.UtmZoneMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StampBox(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class StampInfo(
    val capturedAtMillis: Long,
    val pointCode: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val total: Int,
    val showCoordinates: Boolean,
    val coordinateFormat: CoordinateFormat,
    val utmZoneMode: UtmZoneMode,
    val boxes: List<StampBox> = emptyList(),
    val drawBoxes: Boolean = false
)

object StampText {
    fun topLines(info: StampInfo): List<String> {
        val date = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date(info.capturedAtMillis))
        val time = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date(info.capturedAtMillis))
        val point = info.pointCode.trim().ifEmpty { "—" }
        val lines = mutableListOf("$date  $time  Punto: $point")
        if (info.showCoordinates && info.latitude != null && info.longitude != null) {
            lines += UtmConverter.formatCoordinate(
                latitude = info.latitude,
                longitude = info.longitude,
                format = info.coordinateFormat,
                zoneMode = info.utmZoneMode,
                accuracyMeters = info.accuracyMeters
            )
        }
        return lines
    }

    fun bottomLine(total: Int): String = "Aves: $total"
}

/** Draws the stamp directly on the photo (translucent strips at top and bottom); the output keeps the photo's size. */
object StampRenderer {
    fun render(photo: Bitmap, info: StampInfo): Bitmap {
        val w = photo.width
        val h = photo.height
        val textSize = (w * 0.035f).coerceAtLeast(18f)
        val pad = textSize * 0.6f
        val lineH = textSize * 1.25f

        val top = StampText.topLines(info)
        val bottom = StampText.bottomLine(info.total)
        val topH = pad * 2 + lineH * top.size
        val bottomH = pad * 2 + lineH

        val out = photo.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)

        if (info.drawBoxes) {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; color = Color.YELLOW; strokeWidth = (w * 0.003f).coerceAtLeast(2f)
            }
            info.boxes.forEach {
                canvas.drawRect(it.left * w, it.top * h, it.right * w, it.bottom * h, stroke)
            }
        }

        val band = Paint().apply { color = Color.argb(150, 0, 0, 0) }
        canvas.drawRect(0f, 0f, w.toFloat(), topH, band)
        canvas.drawRect(0f, h - bottomH, w.toFloat(), h.toFloat(), band)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; this.textSize = textSize; typeface = Typeface.MONOSPACE
        }
        top.forEachIndexed { i, line ->
            canvas.drawText(line, pad, pad + lineH * (i + 1) - (lineH - textSize) / 2f - textSize * 0.2f, paint)
        }
        canvas.drawText(bottom, pad, h - bottomH + pad + textSize, paint.apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        return out
    }
}
