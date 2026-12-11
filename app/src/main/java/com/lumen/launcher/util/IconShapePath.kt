package com.lumen.launcher.util

import android.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.lumen.launcher.domain.model.IconShape
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object IconShapePath {

    fun buildAndroidPath(shape: IconShape, width: Float, height: Float): Path {
        val path = Path()
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f

        when (shape) {
            IconShape.CIRCLE -> {
                path.addCircle(cx, cy, r, Path.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> {
                val radius = r * 0.44f
                path.addRoundRect(0f, 0f, width, height, radius, radius, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val m = 0.0f
                val k = 0.92f
                path.moveTo(cx, m)
                path.cubicTo(cx + r * k, m, width - m, cy - r * k, width - m, cy)
                path.cubicTo(width - m, cy + r * k, cx + r * k, height - m, cx, height - m)
                path.cubicTo(cx - r * k, height - m, m, cy + r * k, m, cy)
                path.cubicTo(m, cy - r * k, cx - r * k, m, cx, m)
                path.close()
            }
            IconShape.TEARDROP -> {
                val tl = r
                val tr = r
                val bl = r
                val br = r * 0.24f
                path.addRoundRect(
                    0f, 0f, width, height,
                    floatArrayOf(tl, tl, tr, tr, br, br, bl, bl),
                    Path.Direction.CW
                )
            }
            IconShape.HEXAGON -> {
                val corner = r * 0.96f
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60.0 * i) - 90.0)
                    val px = cx + (corner * cos(angle)).toFloat()
                    val py = cy + (corner * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
        }
        return path
    }

    fun toComposeShape(shape: IconShape): Shape = object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density
        ): Outline {
            return Outline.Generic(buildAndroidPath(shape, size.width, size.height).asComposePath())
        }
    }
}
