package com.lumen.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Consistent custom-drawn vector icon set with uniform 1.75dp stroke weight and rounded caps/joins.
 */
object LumenVectors {

    @Composable
    fun Search(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val r = this.size.minDimension * 0.30f
            val c = Offset(this.size.width * 0.44f, this.size.height * 0.44f)
            drawCircle(color = tint, radius = r, center = c, style = stroke)
            drawLine(
                color = tint,
                start = Offset(c.x + r * 0.72f, c.y + r * 0.72f),
                end = Offset(this.size.width * 0.84f, this.size.height * 0.84f),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
        }
    }

    /**
     * Dock App Drawer trigger styled as a clean luminous ring with subtle inner center dot.
     */
    @Composable
    fun DrawerRing(tint: Color, accentTint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(color = tint.copy(alpha = 0.88f), radius = this.size.minDimension * 0.40f, center = center, style = stroke)
            drawCircle(color = accentTint, radius = this.size.minDimension * 0.11f, center = center)
        }
    }

    @Composable
    fun GridApps(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val w = this.size.width
            val cell = w * 0.28f
            val gap = w * 0.14f
            val start = w * 0.15f
            for (r in 0..1) {
                for (c in 0..1) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(start + c * (cell + gap), start + r * (cell + gap)),
                        size = Size(cell, cell),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                        style = stroke
                    )
                }
            }
        }
    }

    @Composable
    fun Settings(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(color = tint, radius = this.size.minDimension * 0.16f, center = c, style = stroke)
            drawCircle(color = tint, radius = this.size.minDimension * 0.34f, center = c, style = stroke)
        }
    }

    @Composable
    fun ChevronRight(tint: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            val path = Path().apply {
                moveTo(this@Canvas.size.width * 0.36f, this@Canvas.size.height * 0.24f)
                lineTo(this@Canvas.size.width * 0.66f, this@Canvas.size.height * 0.50f)
                lineTo(this@Canvas.size.width * 0.36f, this@Canvas.size.height * 0.76f)
            }
            drawPath(path, tint, style = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun BackArrow(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            val path = Path().apply {
                moveTo(this@Canvas.size.width * 0.60f, this@Canvas.size.height * 0.24f)
                lineTo(this@Canvas.size.width * 0.32f, this@Canvas.size.height * 0.50f)
                lineTo(this@Canvas.size.width * 0.60f, this@Canvas.size.height * 0.76f)
            }
            drawPath(path, tint, style = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun PlayPause(isPlaying: Boolean, tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size)) {
            if (isPlaying) {
                val barW = this.size.width * 0.16f
                val barH = this.size.height * 0.52f
                val top = this.size.height * 0.24f
                drawRoundRect(tint, Offset(this.size.width * 0.28f, top), Size(barW, barH), CornerRadius(2f))
                drawRoundRect(tint, Offset(this.size.width * 0.56f, top), Size(barW, barH), CornerRadius(2f))
            } else {
                val path = Path().apply {
                    moveTo(this@Canvas.size.width * 0.32f, this@Canvas.size.height * 0.22f)
                    lineTo(this@Canvas.size.width * 0.76f, this@Canvas.size.height * 0.50f)
                    lineTo(this@Canvas.size.width * 0.32f, this@Canvas.size.height * 0.78f)
                    close()
                }
                drawPath(path, tint)
            }
        }
    }
}
