package com.mudita.chess.gameplay.design

import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val HATCH_STEP = 3.dp

/**
 * Thin black diagonal lines on white: a dark square that is not black, so a black piece and a
 * white one are both drawn on it as they are on a light square.
 *
 * Built from a small tile of whole pixels, black or white and nothing between, because an e-ink
 * panel draws the grays of a smoothed line as a blur.
 */
internal fun Modifier.hatched(): Modifier = composed {
    val density = LocalDensity.current
    val brush = remember(density) {
        val step = with(density) { HATCH_STEP.toPx() }.roundToInt().coerceAtLeast(MIN_STEP_PX)
        ShaderBrush(ImageShader(hatchTile(step), TileMode.Repeated, TileMode.Repeated))
    }
    background(brush)
}

private const val MIN_STEP_PX = 3

private fun hatchTile(step: Int): ImageBitmap {
    val line = (step / 4f).roundToInt().coerceAtLeast(1)
    val tile = ImageBitmap(step, step)
    val canvas = Canvas(tile)
    val paint = Paint().apply { isAntiAlias = false }
    for (y in 0 until step) {
        for (x in 0 until step) {
            paint.color = if ((x + y) % step < line) Color.Black else Color.White
            canvas.drawRect(Rect(x.toFloat(), y.toFloat(), x + 1f, y + 1f), paint)
        }
    }
    return tile
}
