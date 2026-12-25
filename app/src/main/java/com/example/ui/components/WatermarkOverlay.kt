package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GpsTelemetry
import com.example.model.MapSize
import com.example.model.StampConfig
import com.example.model.WatermarkBackdrop
import com.example.model.WatermarkPosition

/**
 * Full viewfinder watermark composition matching the reference photo:
 * - Top-Left: Translucent circular CompassDial (N/E/S/W + cyan needle)
 * - Bottom-Left: Semi-transparent Google Street-style mini-map flush to corner
 * - Bottom-Right: Right-aligned multi-line white text with crisp shadow (no dark box by default)
 */
@Composable
fun WatermarkOverlay(
    config: StampConfig,
    telemetry: GpsTelemetry,
    mapBitmap: Bitmap?,
    isLoadingMap: Boolean,
    timestampMillis: Long,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false,
    onMapClick: (() -> Unit)? = null,
    onTextClick: (() -> Unit)? = null
) {
    val hasDarkText = config.textColor.argb == 0xFF12161E.toInt()
    val mainTextColor = config.textColor.composeColor
    val isRightAligned = config.position == WatermarkPosition.BOTTOM_RIGHT ||
        config.position == WatermarkPosition.TOP_RIGHT
    val textAlign = if (isRightAligned) TextAlign.End else TextAlign.Start
    val columnHorizontal = if (isRightAligned) Alignment.End else Alignment.Start

    val showShadow = config.backdrop == WatermarkBackdrop.SHADOW
    val shadow = if (showShadow) {
        Shadow(
            color = if (hasDarkText) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.90f),
            offset = Offset(1f, 1.5f),
            blurRadius = 4f
        )
    } else null

    val shape = RoundedCornerShape(8.dp)
    val hasBoxPadding = config.backdrop == WatermarkBackdrop.TRANSLUCENT || config.backdrop == WatermarkBackdrop.SOLID
    val textBoxModifier = when (config.backdrop) {
        WatermarkBackdrop.TRANSLUCENT -> Modifier
            .clip(shape)
            .background(if (hasDarkText) Color(0xC6F5F7FA) else Color(0x880A0E16))
            .border(
                width = 0.6.dp,
                color = if (hasDarkText) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.22f),
                shape = shape
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
        WatermarkBackdrop.SOLID -> Modifier
            .clip(shape)
            .background(if (hasDarkText) Color(0xFFF5F7FA) else Color(0xFF11161F))
            .padding(horizontal = 8.dp, vertical = 6.dp)
        WatermarkBackdrop.SHADOW, WatermarkBackdrop.NONE -> Modifier
    }

    val fontFamily = config.font.composeFamily
    val scale = config.fontSizeScale * if (compactPreview) 0.78f else 1f
    val mapDp = when {
        compactPreview && config.mapSize != MapSize.HIDDEN -> 76.dp
        config.mapSize == MapSize.SMALL -> 88.dp
        config.mapSize == MapSize.MEDIUM -> 114.dp
        else -> 0.dp
    }

    val lines = buildStampLines(config, telemetry, timestampMillis)

    val textStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (11.5f * scale).sp,
        lineHeight = (14.5f * scale).sp,
        color = mainTextColor,
        shadow = shadow,
        textAlign = textAlign
    )

    if (compactPreview) {
        // Compact preview inside Settings sheet showing mini-map on left & stacked text on right
        Box(modifier = modifier.fillMaxWidth()) {
            if (config.showCompassDial) {
                CompassDial(
                    headingDegrees = telemetry.headingDegrees,
                    size = 42.dp,
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }
            if (config.mapSize != MapSize.HIDDEN) {
                MiniMapCard(
                    mapBitmap = mapBitmap,
                    mapStyle = config.mapStyle,
                    headingDegrees = telemetry.headingDegrees,
                    isLoading = isLoadingMap,
                    hasLocation = telemetry.hasLocation,
                    size = mapDp,
                    mapAlpha = config.mapAlpha,
                    onClick = onMapClick,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = if (config.mapSize != MapSize.HIDDEN) mapDp + 8.dp else 0.dp)
                    .then(textBoxModifier),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                lines.forEachIndexed { idx, line ->
                    Text(
                        text = line,
                        style = textStyle.copy(
                            fontWeight = if (idx == 0 && config.showTimestamp) FontWeight.Medium else FontWeight.Normal
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }

    // Full Viewfinder Overlay
    Box(modifier = modifier.fillMaxSize()) {
        // Top-Left Translucent Compass Dial
        if (config.showCompassDial) {
            CompassDial(
                headingDegrees = telemetry.headingDegrees,
                size = 72.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = 8.dp)
            )
        }

        // Bottom-Left (or opposite corner) Semi-Transparent Street Map
        val mapAlign = if (isRightAligned) {
            if (config.position == WatermarkPosition.BOTTOM_RIGHT) Alignment.BottomStart else Alignment.TopStart
        } else {
            if (config.position == WatermarkPosition.BOTTOM_LEFT) Alignment.BottomEnd else Alignment.TopEnd
        }

        if (config.mapSize != MapSize.HIDDEN) {
            MiniMapCard(
                mapBitmap = mapBitmap,
                mapStyle = config.mapStyle,
                headingDegrees = telemetry.headingDegrees,
                isLoading = isLoadingMap,
                hasLocation = telemetry.hasLocation,
                size = mapDp,
                mapAlpha = config.mapAlpha,
                onClick = onMapClick,
                modifier = Modifier
                    .align(mapAlign)
                    .padding(0.dp)
            )
        }

        // Stacked Description right beside the map (flush to opposite bottom/top corner)
        val textAlignInBox = when (config.position) {
            WatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
            WatermarkPosition.BOTTOM_LEFT -> Alignment.BottomStart
            WatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
            WatermarkPosition.TOP_LEFT -> Alignment.TopStart
        }
        val sideClearance = if (config.mapSize != MapSize.HIDDEN) mapDp + 8.dp else 0.dp
        val paddingMod = if (isRightAligned) {
            Modifier.padding(start = sideClearance, end = if (hasBoxPadding) 8.dp else 10.dp, bottom = if (hasBoxPadding) 8.dp else 8.dp, top = 8.dp)
        } else {
            Modifier.padding(end = sideClearance, start = if (hasBoxPadding) 8.dp else 10.dp, bottom = if (hasBoxPadding) 8.dp else 8.dp, top = 8.dp)
        }

        if (lines.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(textAlignInBox)
                    .then(paddingMod)
                    .then(textBoxModifier)
                    .then(if (onTextClick != null) Modifier.clickable(onClick = onTextClick) else Modifier),
                horizontalAlignment = columnHorizontal,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                lines.forEachIndexed { idx, line ->
                    Text(
                        text = line,
                        style = textStyle.copy(
                            fontWeight = if (idx == 0 && config.showTimestamp) FontWeight.Medium else FontWeight.Normal
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun buildStampLines(
    config: StampConfig,
    telemetry: GpsTelemetry,
    timestampMillis: Long
): List<String> = buildList {
    if (config.showTimestamp) {
        add(config.dateFormat.format(timestampMillis, config.showSeconds))
    }
    if (config.showCoordinates) {
        add(telemetry.formatCoordinates(config.coordFormat))
    }
    if (config.showCompass) {
        add(telemetry.formatHeading())
    }
    if (config.showAddress) {
        val stacked = telemetry.addressLines
        when {
            stacked.isNotEmpty() -> addAll(stacked)
            telemetry.addressLine.isNotBlank() -> {
                addAll(telemetry.addressLine.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(5))
            }
            !telemetry.hasPermission -> add("Aktifkan izin lokasi GPS")
            !telemetry.hasLocation -> add("Mengambil alamat GPS…")
            else -> add("Memuat alamat…")
        }
    }
    if (config.showAltitude) {
        val altText = telemetry.formatAltitude() ?: "—"
        add("Altitude:$altText")
    }
    if (config.showSpeed) {
        val spdText = telemetry.formatSpeed() ?: "0.0km/h"
        add("Speed:$spdText")
    }
    if (config.showAccuracy) {
        telemetry.formatAccuracy()?.let { add("Accuracy:$it") }
    }
    if (config.showIndexNumber) {
        add("Index number: ${config.nextIndexNumber}")
    }
    if (config.customNote.isNotBlank()) {
        add(config.customNote.trim())
    }
}
