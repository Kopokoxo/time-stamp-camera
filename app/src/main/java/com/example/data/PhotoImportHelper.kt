package com.example.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume

data class ImportedPhotoMetadata(
    val tempFile: File,
    val dateTakenMillis: Long?,
    val latitude: Double?,
    val longitude: Double?,
    val altitudeMeters: Double?
)

data class GeocodedPlace(
    val displayTitle: String,
    val latitude: Double,
    val longitude: Double,
    val addressLine: String,
    val addressLines: List<String>,
    val subArea: String
)

class PhotoImportHelper(private val context: Context) {

    suspend fun copyUriAndReadMetadata(uri: Uri): ImportedPhotoMetadata? = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "import_${System.currentTimeMillis()}.jpg")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { src ->
                FileOutputStream(tempFile).use { dst -> src.copyTo(dst) }
            }

            var dateMillis: Long? = null
            var lat: Double? = null
            var lon: Double? = null
            var alt: Double? = null

            runCatching {
                val exif = ExifInterface(tempFile.absolutePath)
                val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (!dateStr.isNullOrBlank()) {
                    val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                    dateMillis = fmt.parse(dateStr)?.time
                }

                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    lat = latLong[0].toDouble()
                    lon = latLong[1].toDouble()
                }

                val rawAlt = exif.getAltitude(Double.NaN)
                if (!rawAlt.isNaN()) alt = rawAlt
            }

            ImportedPhotoMetadata(
                tempFile = tempFile,
                dateTakenMillis = dateMillis,
                latitude = lat,
                longitude = lon,
                altitudeMeters = alt
            )
        } catch (_: Throwable) {
            runCatching { tempFile.delete() }
            null
        }
    }

    suspend fun searchPlaces(query: String): List<GeocodedPlace> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || !Geocoder.isPresent()) return@withContext emptyList()
        val geocoder = Geocoder(context, Locale("id", "ID"))
        try {
            val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(trimmed, 5, object : Geocoder.GeocodeListener {
                        override fun onGeocode(results: MutableList<Address>) {
                            if (cont.isActive) cont.resume(results)
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(trimmed, 5) ?: emptyList()
            }
            addresses.mapNotNull { it.toGeocodedPlace() }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun reverseGeocode(lat: Double, lon: Double): GeocodedPlace? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale("id", "ID"))
        try {
            val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(results: MutableList<Address>) {
                            if (cont.isActive) cont.resume(results.firstOrNull())
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            }
            address?.toGeocodedPlace()
        } catch (_: Throwable) {
            null
        }
    }

    private fun Address.toGeocodedPlace(): GeocodedPlace? {
        if (!hasLatitude() || !hasLongitude()) return null
        val street = listOfNotNull(
            subThoroughfare?.takeIf(String::isNotBlank),
            thoroughfare?.takeIf(String::isNotBlank)
        ).joinToString(" ").ifBlank {
            featureName?.takeIf { it.isNotBlank() && it != adminArea && it != subAdminArea } ?: ""
        }
        val stacked = buildList {
            if (street.isNotBlank()) add(street)
            subLocality?.takeIf(String::isNotBlank)?.let { add(it) }
            locality?.takeIf(String::isNotBlank)?.let { if (it !in this) add(it) }
            subAdminArea?.takeIf(String::isNotBlank)?.let { if (it !in this) add(it) }
            adminArea?.takeIf(String::isNotBlank)?.let { if (it !in this) add(it) }
        }
        val fullLine = (0..maxAddressLineIndex)
            .mapNotNull { idx -> getAddressLine(idx)?.takeIf(String::isNotBlank) }
            .joinToString(", ")
            .ifBlank { stacked.joinToString(", ") }
        val finalLines = if (stacked.isNotEmpty()) stacked else fullLine.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val title = listOfNotNull(street.takeIf(String::isNotBlank), subLocality ?: locality, subAdminArea)
            .distinct()
            .joinToString(", ")
            .ifBlank { fullLine.ifBlank { String.format(Locale.US, "%.5f, %.5f", latitude, longitude) } }
        val area = listOfNotNull(subLocality, locality ?: subAdminArea).distinct().joinToString(", ")
        return GeocodedPlace(
            displayTitle = title,
            latitude = latitude,
            longitude = longitude,
            addressLine = fullLine,
            addressLines = finalLines,
            subArea = area
        )
    }
}
