package com.example.capture

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Where a Fit-scaled image of [imgW]x[imgH] lands inside a [boxW]x[boxH] container (letterboxing). */
data class FittedRect(val left: Float, val top: Float, val width: Float, val height: Float)

fun fitRect(boxW: Float, boxH: Float, imgW: Float, imgH: Float): FittedRect {
    val scale = minOf(boxW / imgW, boxH / imgH)
    val w = imgW * scale
    val h = imgH * scale
    return FittedRect((boxW - w) / 2f, (boxH - h) / 2f, w, h)
}

data class NormBox(val id: Long, val l: Float, val t: Float, val r: Float, val b: Float)

/** Smallest box containing the point (so overlapping boxes stay individually deletable). */
fun hitTest(boxes: List<NormBox>, x: Float, y: Float): NormBox? =
    boxes.filter { x in it.l..it.r && y in it.t..it.b }.minByOrNull { (it.r - it.l) * (it.b - it.t) }

@Composable
fun ReviewScreen(viewModel: CaptureViewModel, modifier: Modifier = Modifier) {
    val detail by viewModel.capture.collectAsStateWithLifecycle()
    val bitmap by viewModel.reviewBitmap.collectAsStateWithLifecycle()
    val bmp = bitmap
    val d = detail

    if (bmp == null || d == null) return

    val boxes = remember(d) { d.activeBoxes.sortedBy { it.id }.map { NormBox(it.id, it.leftNorm, it.topNorm, it.rightNorm, it.bottomNorm) } }
    val imageBitmap = remember(bmp) { bmp.asImageBitmap() }

    Column(modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val density = LocalDensity.current
            val boxW = with(density) { maxWidth.toPx() }
            val boxH = with(density) { maxHeight.toPx() }
            val fitted = fitRect(boxW, boxH, bmp.width.toFloat(), bmp.height.toFloat())

            Image(
                bitmap = imageBitmap,
                contentDescription = "Foto capturada",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            val paint = remember {
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.YELLOW; typeface = Typeface.DEFAULT_BOLD }
            }
            Canvas(
                Modifier.fillMaxSize().testTag("review_overlay")
                    .pointerInput(boxes, fitted) {
                        detectTapGestures(
                            onTap = { p ->
                                val nx = (p.x - fitted.left) / fitted.width
                                val ny = (p.y - fitted.top) / fitted.height
                                hitTest(boxes, nx, ny)?.let { viewModel.deleteBox(it.id) }
                            },
                            onLongPress = { p ->
                                val nx = (p.x - fitted.left) / fitted.width
                                val ny = (p.y - fitted.top) / fitted.height
                                if (nx in 0f..1f && ny in 0f..1f) viewModel.addBoxAt(nx, ny)
                            }
                        )
                    }
            ) {
                paint.textSize = 14.dp.toPx()
                boxes.forEachIndexed { i, b ->
                    val tl = Offset(fitted.left + b.l * fitted.width, fitted.top + b.t * fitted.height)
                    drawRect(
                        color = Color.Yellow, topLeft = tl,
                        size = Size((b.r - b.l) * fitted.width, (b.b - b.t) * fitted.height),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawContext.canvas.nativeCanvas.drawText("${i + 1}", tl.x + 3.dp.toPx(), tl.y + paint.textSize, paint)
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                FilledTonalIconButton(
                    onClick = { viewModel.adjustTotal(-1) },
                    enabled = d.effectiveTotal > 0,
                    modifier = Modifier.size(56.dp).testTag("count_minus")
                ) { Icon(Icons.Default.Remove, contentDescription = "Restar") }
                Text(
                    "${d.effectiveTotal}",
                    style = MaterialTheme.typography.displayMedium,
                    modifier = Modifier.testTag("count_value")
                )
                FilledTonalIconButton(
                    onClick = { viewModel.adjustTotal(1) },
                    modifier = Modifier.size(56.dp).testTag("count_plus")
                ) { Icon(Icons.Default.Add, contentDescription = "Sumar") }
            }
            Text(
                "Aves · toque un cuadro para borrarlo, mantenga para agregar",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = viewModel::discardReview, modifier = Modifier.weight(1f)) { Text("Volver") }
                Button(onClick = viewModel::saveStamped, modifier = Modifier.weight(1f).testTag("save_button")) { Text("Guardar") }
            }
        }
    }
}
