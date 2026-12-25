package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import com.example.model.MapStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

class StreetMapTileRepository(context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val tileMemoryCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val tileDiskDir = File(context.cacheDir, "street_tiles").apply { mkdirs() }

    /**
     * Fetches and stitches a centered street map bitmap for the exact (lat, lon, zoom).
     * Never throws; returns a clean styled fallback vector street map bitmap if offline.
     */
    suspend fun getMiniMapBitmap(
        latitude: Double,
        longitude: Double,
        zoom: Int,
        style: MapStyle,
        outputSizePx: Int = 360
    ): Bitmap = withContext(Dispatchers.IO) {
        val safeZoom = zoom.coerceIn(12, 18)
        val n = 2.0.pow(safeZoom.toDouble())
        val latRad = Math.toRadians(latitude.coerceIn(-85.0511, 85.0511))
        val exactTileX = ((longitude + 180.0) / 360.0) * n
        val exactTileY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

        val centerTileX = floor(exactTileX).toInt()
        val centerTileY = floor(exactTileY).toInt()
        val fracX = (exactTileX - centerTileX).toFloat()
        val fracY = (exactTileY - centerTileY).toFloat()

        val tileSize = 256
        val stitched = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(stitched)

        // Draw crisp styled street-grid base first so any missing tile still looks polished
        drawFallbackStreetGrid(canvas, outputSizePx.toFloat(), style)

        val tileCoords = mutableListOf<Pair<Int, Int>>()
        for (dy in -1..1) {
            for (dx in -1..1) {
                tileCoords.add(centerTileX + dx to centerTileY + dy)
            }
        }

        val tiles = coroutineScope {
            tileCoords.map { (tx, ty) ->
                async {
                    val wrappedX = ((tx % n.toInt()) + n.toInt()) % n.toInt()
                    val bmp = if (ty in 0 until n.toInt()) {
                        fetchTile(style, safeZoom, wrappedX, ty)
                    } else null
                    Triple(tx - centerTileX, ty - centerTileY, bmp)
                }
            }.awaitAll()
        }

        val half = outputSizePx / 2f
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for ((dx, dy, bmp) in tiles) {
            if (bmp != null) {
                val left = half - (fracX * tileSize) + dx * tileSize
                val top = half - (fracY * tileSize) + dy * tileSize
                val dst = RectF(left, top, left + tileSize, top + tileSize)
                canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, tilePaint)
            }
        }

        stitched
    }

    private fun fetchTile(style: MapStyle, z: Int, x: Int, y: Int): Bitmap? {
        val key = "${style.id}_${z}_${x}_${y}"
        tileMemoryCache.get(key)?.let { return it }

        val diskFile = File(tileDiskDir, "$key.png")
        if (diskFile.exists() && diskFile.length() > 100L) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                tileMemoryCache.put(key, bmp)
                return bmp
            }
        }

        val url = style.tileUrlTemplate
            .replace("{z}", z.toString())
            .replace("{x}", x.toString())
            .replace("{y}", y.toString())

        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "GeoStampCam-Android/1.0 (contact: geostampcam@app.local)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                tileMemoryCache.put(key, decoded)
                runCatching {
                    FileOutputStream(diskFile).use { it.write(bytes) }
                }
                decoded
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawFallbackStreetGrid(canvas: Canvas, size: Float, style: MapStyle) {
        val bg = if (style.isDark) Color.parseColor("#18202B") else Color.parseColor("#F1EFE9")
        val park = if (style.isDark) Color.parseColor("#1E3028") else Color.parseColor("#CFE8C6")
        val water = if (style.isDark) Color.parseColor("#132A3E") else Color.parseColor("#AAD3DF")
        val roadMajor = if (style.isDark) Color.parseColor("#354152") else Color.parseColor("#FFFFFF")
        val roadYellow = if (style.isDark) Color.parseColor("#4D5666") else Color.parseColor("#FBE094")
        val roadMinor = if (style.isDark) Color.parseColor("#25303F") else Color.parseColor("#E3E0D8")

        canvas.drawColor(bg)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Park block
        paint.color = park
        canvas.drawRoundRect(RectF(size * 0.08f, size * 0.12f, size * 0.38f, size * 0.42f), 12f, 12f, paint)
        // Water strip
        paint.color = water
        val waterPath = Path().apply {
            moveTo(size * 0.72f, 0f)
            quadTo(size * 0.65f, size * 0.45f, size * 0.90f, size)
            lineTo(size, size)
            lineTo(size, 0f)
            close()
        }
        canvas.drawPath(waterPath, paint)

        // Minor streets
        paint.style = Paint.Style.STROKE
        paint.color = roadMinor
        paint.strokeWidth = size * 0.02f
        for (i in 1..4) {
            val pos = size * i / 5f
            canvas.drawLine(0f, pos, size, pos * 0.96f, paint)
            canvas.drawLine(pos, 0f, pos * 1.04f, size, paint)
        }

        // Major arterial road
        paint.color = roadMajor
        paint.strokeWidth = size * 0.048f
        canvas.drawLine(0f, size * 0.56f, size, size * 0.42f, paint)
        canvas.drawLine(size * 0.48f, 0f, size * 0.52f, size, paint)

        // Highlight highway like Google Street Map
        paint.color = roadYellow
        paint.strokeWidth = size * 0.032f
        canvas.drawLine(0f, size * 0.56f, size, size * 0.42f, paint)
        paint.style = Paint.Style.FILL
    }
}
