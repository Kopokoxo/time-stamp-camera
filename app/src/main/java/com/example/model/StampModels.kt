package com.example.model

import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.WatermarkFontOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class WatermarkPosition(val id: String, val label: String) {
    BOTTOM_LEFT("bottom_left", "Kiri Bawah"),
    BOTTOM_RIGHT("bottom_right", "Kanan Bawah"),
    TOP_LEFT("top_left", "Kiri Atas"),
    TOP_RIGHT("top_right", "Kanan Atas");

    companion object {
        fun fromId(id: String): WatermarkPosition =
            entries.find { it.id == id } ?: BOTTOM_LEFT
    }
}

enum class WatermarkBackdrop(val id: String, val label: String) {
    SHADOW("shadow", "Bayangan"),
    TRANSLUCENT("translucent", "Kaca Gelap"),
    SOLID("solid", "Solid"),
    NONE("none", "Polos");

    companion object {
        fun fromId(id: String): WatermarkBackdrop =
            entries.find { it.id == id } ?: SHADOW
    }
}

enum class StampColorOption(val id: String, val label: String, val argb: Int) {
    WHITE("white", "Putih", 0xFFFFFFFF.toInt()),
    AMBER("amber", "Emas", 0xFFFFD166.toInt()),
    CYAN("cyan", "Biru Langit", 0xFF7BDFF2.toInt()),
    MINT("mint", "Hijau Mint", 0xFF6FFFE9.toInt()),
    CREAM("cream", "Krem", 0xFFFFF3E0.toInt()),
    DARK("dark", "Hitam", 0xFF12161E.toInt());

    val composeColor: Color get() = Color(argb)

    companion object {
        fun fromId(id: String): StampColorOption =
            entries.find { it.id == id } ?: WHITE
    }
}

enum class CoordFormat(val id: String, val label: String) {
    DECIMAL("decimal", "Desimal"),
    DMS("dms", "DMS (° ' \")");

    companion object {
        fun fromId(id: String): CoordFormat =
            entries.find { it.id == id } ?: DECIMAL
    }
}

enum class DateFormatOption(val id: String, val label: String, val patternWithSec: String, val patternNoSec: String) {
    ID_MEDIUM("id_medium", "25 Des 2026 09.20.25", "dd MMM yyyy HH.mm.ss", "dd MMM yyyy HH.mm"),
    ID_FULL("id_full", "Jumat, 25 Des 2026", "EEEE, dd MMM yyyy HH.mm.ss", "EEEE, dd MMM yyyy HH.mm"),
    NUMERIC("numeric", "25/12/2026", "dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm"),
    ISO("iso", "2026-12-25", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm");

    fun format(timestampMillis: Long, showSeconds: Boolean): String {
        val pattern = if (showSeconds) patternWithSec else patternNoSec
        val locale = Locale("id", "ID")
        return SimpleDateFormat(pattern, locale).format(Date(timestampMillis))
    }

    companion object {
        fun fromId(id: String): DateFormatOption =
            entries.find { it.id == id } ?: ID_MEDIUM
    }
}

enum class MapStyle(
    val id: String,
    val label: String,
    val badgeText: String,
    val tileUrlTemplate: String,
    val isDark: Boolean
) {
    STREET_VIEW(
        id = "street_view",
        label = "Google Street",
        badgeText = "STREET",
        tileUrlTemplate = "https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}@2x.png",
        isDark = false
    ),
    OSM_CLASSIC(
        id = "osm_classic",
        label = "OSM Klasik",
        badgeText = "PETA",
        tileUrlTemplate = "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
        isDark = false
    ),
    DARK_STREET(
        id = "dark_street",
        label = "Mode Gelap",
        badgeText = "MALAM",
        tileUrlTemplate = "https://basemaps.cartocdn.com/dark_all/{z}/{x}/{y}@2x.png",
        isDark = true
    );

    companion object {
        fun fromId(id: String): MapStyle =
            entries.find { it.id == id } ?: STREET_VIEW
    }
}

enum class MapSize(val id: String, val label: String, val previewDp: Int, val photoRatio: Float) {
    SMALL("small", "Kecil", 84, 0.21f),
    MEDIUM("medium", "Sedang", 104, 0.26f),
    HIDDEN("hidden", "Sembunyi", 0, 0f);

    companion object {
        fun fromId(id: String): MapSize =
            entries.find { it.id == id } ?: SMALL
    }
}

enum class CameraAspectRatio(val id: String, val label: String, val widthWeight: Float, val heightWeight: Float) {
    RATIO_4_3("4:3", "4:3", 3f, 4f),
    RATIO_16_9("16:9", "16:9", 9f, 16f),
    RATIO_1_1("1:1", "1:1", 1f, 1f);

    val portraitRatio: Float get() = widthWeight / heightWeight

    companion object {
        fun fromId(id: String): CameraAspectRatio =
            entries.find { it.id == id } ?: RATIO_4_3
    }
}

enum class FlashOption(val label: String) {
    OFF("Mati"),
    ON("Aktif"),
    AUTO("Oto")
}

data class StampConfig(
    val font: WatermarkFontOption = WatermarkFontOption.PLUS_JAKARTA,
    val fontSizeScale: Float = 0.96f, // 0.75f .. 1.45f
    val textColor: StampColorOption = StampColorOption.WHITE,
    val backdrop: WatermarkBackdrop = WatermarkBackdrop.SHADOW,
    val position: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
    val mapStyle: MapStyle = MapStyle.STREET_VIEW,
    val mapSize: MapSize = MapSize.MEDIUM,
    val mapZoom: Int = 16,
    val mapAlpha: Float = 0.78f,
    val coordFormat: CoordFormat = CoordFormat.DMS,
    val dateFormat: DateFormatOption = DateFormatOption.ID_MEDIUM,
    val showSeconds: Boolean = true,
    val showTimestamp: Boolean = true,
    val showCoordinates: Boolean = true,
    val showAddress: Boolean = true,
    val showAltitude: Boolean = true,
    val showCompass: Boolean = true,
    val showCompassDial: Boolean = true,
    val showSpeed: Boolean = true,
    val showAccuracy: Boolean = false,
    val showIndexNumber: Boolean = true,
    val nextIndexNumber: Int = 1,
    val showAppBadge: Boolean = false,
    val customNote: String = "",
    val showGrid: Boolean = false,
    val aspectRatio: CameraAspectRatio = CameraAspectRatio.RATIO_4_3
)

data class GpsTelemetry(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val headingDegrees: Float = 0f,
    val addressLine: String = "",
    val addressLines: List<String> = emptyList(),
    val subArea: String = "",
    val isResolvingAddress: Boolean = false,
    val hasPermission: Boolean = false,
    val isGpsEnabled: Boolean = true,
    val lastUpdatedMillis: Long = 0L
) {
    val hasLocation: Boolean get() = latitude != null && longitude != null

    fun formatCoordinates(format: CoordFormat): String {
        val lat = latitude ?: return "Menunggu GPS…"
        val lon = longitude ?: return "Menunggu GPS…"
        return when (format) {
            CoordFormat.DECIMAL -> String.format(Locale.US, "%.6f, %.6f", lat, lon)
            CoordFormat.DMS -> "${toDms(lat, isLat = true)} ${toDms(lon, isLat = false)}"
        }
    }

    fun formatHeading(): String {
        val deg = ((headingDegrees % 360f) + 360f) % 360f
        val dir = when (deg) {
            in 22.5f..67.5f -> "NE"
            in 67.5f..112.5f -> "E"
            in 112.5f..157.5f -> "SE"
            in 157.5f..202.5f -> "S"
            in 202.5f..247.5f -> "SW"
            in 247.5f..292.5f -> "W"
            in 292.5f..337.5f -> "NW"
            else -> "N"
        }
        return "${deg.toInt()}° $dir"
    }

    fun formatAltitude(): String? =
        altitudeMeters?.let { String.format(Locale.US, "%.1fmsnm", it) }

    fun formatSpeed(): String? =
        speedMps?.let { String.format(Locale.US, "%.1fkm/h", it * 3.6f) }

    fun formatAccuracy(): String? =
        accuracyMeters?.let { "±${it.toInt()}m" }

    val signalLabel: String
        get() = when {
            !hasPermission -> "Izin GPS Mati"
            !isGpsEnabled -> "GPS Nonaktif"
            !hasLocation -> "Mencari GPS…"
            (accuracyMeters ?: 999f) <= 10f -> "Akurat ±${accuracyMeters?.toInt()}m"
            (accuracyMeters ?: 999f) <= 30f -> "Sedang ±${accuracyMeters?.toInt()}m"
            else -> "Lemah ±${accuracyMeters?.toInt()}m"
        }

    private fun toDms(value: Double, isLat: Boolean): String {
        val absVal = abs(value)
        val degrees = absVal.toInt()
        val minutesFull = (absVal - degrees) * 60.0
        val minutes = minutesFull.toInt()
        val seconds = (minutesFull - minutes) * 60.0
        val cardinal = if (isLat) {
            if (value >= 0) "N" else "S"
        } else {
            if (value >= 0) "E" else "W"
        }
        val secText = String.format(Locale.US, "%05.2f", seconds).replace('.', ',')
        return String.format(Locale.US, "%d°%02d'%s\"%s", degrees, minutes, secText, cardinal)
    }
}

data class CapturedPhoto(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateTakenMillis: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

sealed interface AppScreen {
    data object Camera : AppScreen
    data object Gallery : AppScreen
    data object GalleryEditor : AppScreen
}
