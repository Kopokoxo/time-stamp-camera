package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Translucent dark-ring compass dial matching the classic Timestamp Camera top-left style:
 * dark gray bezel, bold white N/E/S/W letters rotating with heading, bright cyan pointer needle pointing up.
 */
@Composable
fun CompassDial(
    headingDegrees: Float,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension / 2f
        val ringWidth = outerR * 0.28f
        val ringRadius = outerR - ringWidth / 2f

        // Subtle translucent inner glass tint
        drawCircle(
            color = Color(0x28000000),
            radius = outerR - ringWidth,
            center = Offset(cx, cy)
        )

        // Dark gray translucent bezel ring
        drawCircle(
            color = Color(0xB82E3238),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = ringWidth)
        )

        // Rotating N, E, S, W cardinal letters inside the ring
        rotate(degrees = -headingDegrees, pivot = Offset(cx, cy)) {
            val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = ringWidth * 0.80f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val fm = textPaint.fontMetrics
            val yOffset = -(fm.ascent + fm.descent) / 2f

            val drawCardinal = { label: String, angleDeg: Float ->
                val canvas = drawContext.canvas.nativeCanvas
                canvas.save()
                canvas.rotate(angleDeg, cx, cy)
                canvas.drawText(label, cx, cy - ringRadius + yOffset, textPaint)
                canvas.restore()
            }

            drawCardinal("N", 0f)
            drawCardinal("E", 90f)
            drawCardinal("S", 180f)
            drawCardinal("W", 270f)
        }

        // Fixed cyan pointer needle pointing straight up (heading direction)
        val innerR = outerR - ringWidth
        val needleBaseY = cy + innerR * 0.34f
        val needleTipY = cy - innerR * 0.90f
        val needleHalfW = outerR * 0.088f
        val needlePath = Path().apply {
            moveTo(cx, needleTipY)
            lineTo(cx - needleHalfW, needleBaseY)
            lineTo(cx + needleHalfW, needleBaseY)
            close()
        }
        drawPath(needlePath, color = Color(0xFF00B8E6))
    }
}
