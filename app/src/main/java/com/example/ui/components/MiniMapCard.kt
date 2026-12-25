package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MapStyle
import com.example.ui.theme.MapPinRed
import com.example.ui.theme.SkyCyan

@Composable
fun MiniMapCard(
    mapBitmap: Bitmap?,
    mapStyle: MapStyle,
    headingDegrees: Float,
    isLoading: Boolean,
    hasLocation: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    mapAlpha: Float = 0.78f,
    cornerRadius: Dp = 3.dp,
    showBorder: Boolean = false,
    showBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val imageBitmap = remember(mapBitmap) { mapBitmap?.asImageBitmap() }
    val shape = RoundedCornerShape(cornerRadius)

    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else Modifier

    Box(
        modifier = modifier
            .size(size)
            .alpha(mapAlpha)
            .clip(shape)
            .background(if (mapStyle.isDark) Color(0xFF18202B) else Color(0xFFEFECE4))
            .then(
                if (showBorder) Modifier.border(1.dp, Color.White.copy(alpha = 0.85f), shape)
                else Modifier
            )
            .then(clickModifier)
            .testTag("mini_map_card")
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Peta lokasi mini",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val parkColor = if (mapStyle.isDark) Color(0xFF1E3028) else Color(0xFFCFE8C6)
                val waterColor = if (mapStyle.isDark) Color(0xFF132A3E) else Color(0xFFAAD3DF)
                val roadMinor = if (mapStyle.isDark) Color(0xFF283444) else Color(0xFFE2DFD5)
                val roadMajor = if (mapStyle.isDark) Color(0xFF394658) else Color(0xFFFFFFFF)
                val highway = if (mapStyle.isDark) Color(0xFF4F5A6B) else Color(0xFFFBE094)

                drawRect(color = parkColor, topLeft = Offset(w * 0.08f, h * 0.12f), size = Size(w * 0.30f, h * 0.30f))
                val water = Path().apply {
                    moveTo(w * 0.72f, 0f)
                    quadraticTo(w * 0.64f, h * 0.45f, w * 0.90f, h)
                    lineTo(w, h)
                    lineTo(w, 0f)
                    close()
                }
                drawPath(water, color = waterColor)

                for (i in 1..3) {
                    val p = i / 4f
                    drawLine(roadMinor, Offset(0f, h * p), Offset(w, h * (p * 0.95f)), strokeWidth = 2.dp.toPx())
                    drawLine(roadMinor, Offset(w * p, 0f), Offset(w * (p * 1.04f), h), strokeWidth = 2.dp.toPx())
                }
                drawLine(roadMajor, Offset(0f, h * 0.56f), Offset(w, h * 0.42f), strokeWidth = 5.dp.toPx())
                drawLine(roadMajor, Offset(w * 0.48f, 0f), Offset(w * 0.52f, h), strokeWidth = 4.dp.toPx())
                drawLine(highway, Offset(0f, h * 0.56f), Offset(w, h * 0.42f), strokeWidth = 3.dp.toPx())
            }
        }

        // Center Google-style red drop pin
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = (this.size.width * 0.075f).coerceAtLeast(5.dp.toPx())

            drawCircle(
                color = Color.Black.copy(alpha = 0.25f),
                radius = r * 0.65f,
                center = Offset(cx, cy + r * 0.85f)
            )
            val pinPath = Path().apply {
                moveTo(cx, cy + r * 0.9f)
                quadraticTo(cx - r * 1.12f, cy - r * 0.1f, cx - r, cy - r * 0.72f)
                arcTo(Rect(cx - r, cy - r * 1.72f, cx + r, cy + r * 0.28f), 180f, 180f, false)
                quadraticTo(cx + r * 1.12f, cy - r * 0.1f, cx, cy + r * 0.9f)
                close()
            }
            drawPath(pinPath, color = MapPinRed)
            drawPath(pinPath, color = Color.White, style = Stroke(width = 0.9.dp.toPx()))
            drawCircle(color = Color(0xFF7F1D1D), radius = r * 0.34f, center = Offset(cx, cy - r * 0.72f))
        }

        if (isLoading && imageBitmap == null && hasLocation) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(18.dp),
                strokeWidth = 2.dp,
                color = SkyCyan
            )
        }

        // Subtle tiny street attribution label at bottom-left matching reference photo
        if (showBadge || !mapStyle.isDark) {
            Text(
                text = if (showBadge) mapStyle.badgeText else "Street",
                style = TextStyle(
                    color = if (mapStyle.isDark) Color.White.copy(alpha = 0.8f) else Color(0xFF334155),
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    shadow = Shadow(
                        color = if (mapStyle.isDark) Color.Black else Color.White,
                        offset = Offset(0f, 0f),
                        blurRadius = 3f
                    )
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}
