package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.model.CameraAspectRatio
import com.example.model.GpsTelemetry
import com.example.model.MapSize
import com.example.model.StampConfig
import com.example.model.WatermarkBackdrop
import com.example.model.WatermarkPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class PhotoStampRenderer(private val context: Context) {

    suspend fun stampAndSavePhoto(
        sourceFile: File,
        isFrontCamera: Boolean,
        config: StampConfig,
        telemetry: GpsTelemetry,
        mapBitmap: Bitmap?,
        capturedAtMillis: Long,
        cropToAspectRatio: Boolean = true,
        deleteSourceAfter: Boolean = true
    ): Uri? = withContext(Dispatchers.IO) {
        val rawBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return@withContext null
        val oriented = applyExifOrientationAndCrop(
            bitmap = rawBitmap,
            path = sourceFile.absolutePath,
            isFrontCamera = isFrontCamera,
            aspectRatio = config.aspectRatio,
            cropToAspectRatio = cropToAspectRatio
        )
        if (oriented != rawBitmap) rawBitmap.recycle()

        val mutable = oriented.copy(Bitmap.Config.ARGB_8888, true)
        if (mutable != oriented) oriented.recycle()

        val canvas = Canvas(mutable)
        drawWatermark(canvas, mutable.width.toFloat(), mutable.height.toFloat(), config, telemetry, mapBitmap, capturedAtMillis)

        val uri = saveToMediaStore(mutable, capturedAtMillis, telemetry)
        mutable.recycle()
        if (deleteSourceAfter) {
            runCatching { sourceFile.delete() }
        }
        uri
    }

    private fun applyExifOrientationAndCrop(
        bitmap: Bitmap,
        path: String,
        isFrontCamera: Boolean,
        aspectRatio: CameraAspectRatio,
        cropToAspectRatio: Boolean
    ): Bitmap {
        val exif = runCatching { ExifInterface(path) }.getOrNull()
        val orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }
        if (isFrontCamera) {
            matrix.postScale(-1f, 1f)
        }

        val rotated = if (!matrix.isIdentity) {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else bitmap

        if (!cropToAspectRatio) return rotated

        // Crop to selected portrait/landscape aspect ratio matching preview
        val targetRatio = if (rotated.height >= rotated.width) {
            aspectRatio.portraitRatio
        } else {
            1f / aspectRatio.portraitRatio
        }
        val currentRatio = rotated.width.toFloat() / rotated.height.toFloat()
        if (abs(currentRatio - targetRatio) < 0.02f) return rotated

        val cropW: Int
        val cropH: Int
        if (currentRatio > targetRatio) {
            cropH = rotated.height
            cropW = (cropH * targetRatio).toInt().coerceAtMost(rotated.width)
        } else {
            cropW = rotated.width
            cropH = (cropW / targetRatio).toInt().coerceAtMost(rotated.height)
        }
        val x = (rotated.width - cropW) / 2
        val y = (rotated.height - cropH) / 2
        val cropped = Bitmap.createBitmap(rotated, x, y, cropW, cropH)
        if (rotated != bitmap && cropped != rotated) rotated.recycle()
        return cropped
    }

    private fun drawWatermark(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StampConfig,
        telemetry: GpsTelemetry,
        mapBitmap: Bitmap?,
        timestampMillis: Long
    ) {
        val baseDim = min(width, height)

        // 1. Top-Left translucent circular compass dial matching reference photo
        if (config.showCompassDial) {
            val dialSize = baseDim * 0.21f
            val dialMargin = baseDim * 0.018f
            drawCompassDialOnCanvas(
                canvas = canvas,
                cx = dialMargin + dialSize / 2f,
                cy = dialMargin + dialSize / 2f,
                outerR = dialSize / 2f,
                headingDegrees = telemetry.headingDegrees
            )
        }

        val isRightAligned = config.position == WatermarkPosition.BOTTOM_RIGHT ||
            config.position == WatermarkPosition.TOP_RIGHT
        val isBottomAligned = config.position == WatermarkPosition.BOTTOM_LEFT ||
            config.position == WatermarkPosition.BOTTOM_RIGHT

        // 2. Corner semi-transparent Google Street-style mini-map
        val showMap = config.mapSize != MapSize.HIDDEN && (mapBitmap != null || telemetry.hasLocation)
        val mapSizePx = when (config.mapSize) {
            MapSize.SMALL -> baseDim * 0.24f
            MapSize.MEDIUM -> baseDim * 0.30f
            MapSize.HIDDEN -> 0f
        }
        if (showMap) {
            val mapLeft = if (isRightAligned) 0f else width - mapSizePx
            val mapTop = if (isBottomAligned) height - mapSizePx else 0f
            val mapRect = RectF(mapLeft, mapTop, mapLeft + mapSizePx, mapTop + mapSizePx)
            drawMiniMapOnCanvas(canvas, mapRect, mapBitmap, config)
        }

        // 3. Stacked white right-aligned (or left-aligned) description beside the map
        val lines = com.example.ui.components.buildStampLines(config, telemetry, timestampMillis)
        if (lines.isEmpty()) return

        val margin = baseDim * 0.025f
        val hasBox = config.backdrop == WatermarkBackdrop.TRANSLUCENT || config.backdrop == WatermarkBackdrop.SOLID
        val pad = if (hasBox) baseDim * 0.020f else 0f

        val typeface = ResourcesCompat.getFont(context, config.font.fontRes) ?: Typeface.DEFAULT
        val textColor = config.textColor.argb
        val hasDarkText = config.textColor.argb == 0xFF12161E.toInt()
        val shadowColor = if (hasDarkText) Color.argb(215, 255, 255, 255) else Color.argb(225, 0, 0, 0)

        val scale = config.fontSizeScale
        val textSizePx = baseDim * 0.033f * scale
        val showShadow = config.backdrop == WatermarkBackdrop.SHADOW

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = textSizePx
            color = textColor
            if (showShadow) setShadowLayer(textSizePx * 0.16f, textSizePx * 0.04f, textSizePx * 0.05f, shadowColor)
        }

        val maxTextWidth = (width - margin * 2f - pad * 2f - if (showMap) mapSizePx + baseDim * 0.02f else 0f)
            .coerceAtLeast(baseDim * 0.35f)
        val textAlignment = if (isRightAligned) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL

        val lineGap = baseDim * 0.005f
        val layouts = lines.map { text ->
            StaticLayout.Builder.obtain(text, 0, text.length, paint, maxTextWidth.toInt())
                .setAlignment(textAlignment)
                .setMaxLines(1)
                .build()
        }

        val measuredWidth = layouts.maxOfOrNull { layout ->
            var w = 0f
            for (i in 0 until layout.lineCount) w = max(w, layout.getLineWidth(i))
            w
        } ?: 0f
        val blockWidth = measuredWidth.coerceAtMost(maxTextWidth)
        val totalHeight = layouts.sumOf { it.height.toDouble() }.toFloat() +
            (layouts.size - 1).coerceAtLeast(0) * lineGap

        val boxLeft = if (isRightAligned) width - margin - (blockWidth + pad * 2f) else margin
        val boxTop = if (isBottomAligned) height - margin - (totalHeight + pad * 2f) else margin
        val boxRect = RectF(boxLeft, boxTop, boxLeft + blockWidth + pad * 2f, boxTop + totalHeight + pad * 2f)
        val cornerRadius = baseDim * 0.02f

        when (config.backdrop) {
            WatermarkBackdrop.TRANSLUCENT -> {
                canvas.drawRoundRect(boxRect, cornerRadius, cornerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (hasDarkText) Color.argb(190, 245, 247, 250) else Color.argb(145, 10, 14, 22)
                })
                canvas.drawRoundRect(boxRect, cornerRadius, cornerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = baseDim * 0.0025f
                    color = if (hasDarkText) Color.argb(60, 0, 0, 0) else Color.argb(56, 255, 255, 255)
                })
            }
            WatermarkBackdrop.SOLID -> {
                canvas.drawRoundRect(boxRect, cornerRadius, cornerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (hasDarkText) Color.parseColor("#F5F7FA") else Color.parseColor("#11161F")
                })
            }
            WatermarkBackdrop.SHADOW, WatermarkBackdrop.NONE -> Unit
        }

        val textLayoutLeft = if (isRightAligned) {
            boxRect.right - pad - maxTextWidth
        } else {
            boxRect.left + pad
        }
        var cursorY = boxRect.top + pad
        layouts.forEachIndexed { index, layout ->
            canvas.save()
            canvas.translate(textLayoutLeft, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + if (index < layouts.lastIndex) lineGap else 0f
        }
    }

    private fun drawCompassDialOnCanvas(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        headingDegrees: Float
    ) {
        val ringWidth = outerR * 0.28f
        val ringRadius = outerR - ringWidth / 2f

        canvas.drawCircle(cx, cy, outerR - ringWidth, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 0, 0, 0)
        })
        canvas.drawCircle(cx, cy, ringRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = ringWidth
            color = Color.argb(185, 46, 50, 56)
        })

        // Rotating cardinal labels N, E, S, W inside the dark ring
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = ringWidth * 0.80f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val fm = textPaint.fontMetrics
        val yOffset = -(fm.ascent + fm.descent) / 2f

        canvas.save()
        canvas.rotate(-headingDegrees, cx, cy)
        listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f).forEach { (label, angle) ->
            canvas.save()
            canvas.rotate(angle, cx, cy)
            canvas.drawText(label, cx, cy - ringRadius + yOffset, textPaint)
            canvas.restore()
        }
        canvas.restore()

        // Cyan pointer needle pointing straight up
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
        canvas.drawPath(needlePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00B8E6")
        })
    }

    private fun drawMiniMapOnCanvas(
        canvas: Canvas,
        rect: RectF,
        mapBitmap: Bitmap?,
        config: StampConfig
    ) {
        val alphaInt = (config.mapAlpha.coerceIn(0.35f, 1.0f) * 255).toInt()
        val mapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }

        if (mapBitmap != null) {
            canvas.drawBitmap(mapBitmap, null, rect, mapPaint)
        } else {
            canvas.drawRect(rect, Paint().apply {
                color = Color.argb(alphaInt, 239, 236, 228)
            })
        }

        // Center Google-style red drop pin
        val cx = rect.centerX()
        val cy = rect.centerY()
        val pinR = rect.width() * 0.075f
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EA4335")
            alpha = (alphaInt + 40).coerceAtMost(255)
        }
        val pinShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 0, 0, 0) }
        canvas.drawOval(cx - pinR * 0.7f, cy + pinR * 0.7f, cx + pinR * 0.7f, cy + pinR * 1.1f, pinShadow)
        val pinPath = Path().apply {
            moveTo(cx, cy + pinR * 0.9f)
            quadTo(cx - pinR * 1.12f, cy - pinR * 0.1f, cx - pinR, cy - pinR * 0.72f)
            arcTo(RectF(cx - pinR, cy - pinR * 1.72f, cx + pinR, cy + pinR * 0.28f), 180f, 180f, false)
            quadTo(cx + pinR * 1.12f, cy - pinR * 0.1f, cx, cy + pinR * 0.9f)
            close()
        }
        canvas.drawPath(pinPath, pinPaint)
        canvas.drawCircle(cx, cy - pinR * 0.72f, pinR * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F1D1D")
            alpha = (alphaInt + 40).coerceAtMost(255)
        })

        // Tiny Street attribution at bottom-left
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.mapStyle.isDark) Color.argb(205, 255, 255, 255) else Color.argb(220, 51, 65, 85)
            textSize = rect.width() * 0.068f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 0f, 0f, if (config.mapStyle.isDark) Color.BLACK else Color.WHITE)
        }
        canvas.drawText(
            if (config.showAppBadge) config.mapStyle.badgeText else "Street",
            rect.left + rect.width() * 0.03f,
            rect.bottom - rect.width() * 0.03f,
            labelPaint
        )
    }

    private fun saveToMediaStore(
        bitmap: Bitmap,
        timestampMillis: Long,
        telemetry: GpsTelemetry
    ): Uri? {
        val fileName = "GSC_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMillis))}.jpg"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, timestampMillis)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GeoStampCam")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            val out: OutputStream? = resolver.openOutputStream(uri)
            out?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }

            // Attach GPS EXIF tags if available (API 24+ compatible)
            if (telemetry.hasLocation) {
                runCatching {
                    resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                        val exif = ExifInterface(pfd.fileDescriptor)
                        val lat = telemetry.latitude ?: 0.0
                        val lon = telemetry.longitude ?: 0.0
                        exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, decimalToExifDms(lat))
                        exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (lat >= 0) "N" else "S")
                        exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, decimalToExifDms(lon))
                        exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (lon >= 0) "E" else "W")
                        telemetry.altitudeMeters?.let { alt ->
                            val altRational = "${(abs(alt) * 100).toInt()}/100"
                            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, altRational)
                            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, if (alt >= 0) "0" else "1")
                        }
                        exif.saveAttributes()
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publish, null, null)
            }
            uri
        } catch (_: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    private fun decimalToExifDms(value: Double): String {
        val absVal = abs(value)
        val degrees = absVal.toInt()
        val minutesFull = (absVal - degrees) * 60.0
        val minutes = minutesFull.toInt()
        val secondsScaled = ((minutesFull - minutes) * 60.0 * 10000.0).toLong()
        return "$degrees/1,$minutes/1,$secondsScaled/10000"
    }
}
