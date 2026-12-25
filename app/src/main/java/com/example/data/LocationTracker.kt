package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.view.Display
import android.view.Surface
import com.example.model.GpsTelemetry
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

class LocationTracker(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    private val _telemetry = MutableStateFlow(GpsTelemetry())
    val telemetry: StateFlow<GpsTelemetry> = _telemetry.asStateFlow()

    private var isTrackingLocation = false
    private var isTrackingCompass = false
    private var lastGeocodedLat: Double? = null
    private var lastGeocodedLon: Double? = null

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val gravityValues = FloatArray(3)
    private val magnetValues = FloatArray(3)
    private var hasGravity = false
    private var hasMagnet = false
    private var smoothedHeading = 0f

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleNewLocation(location)
        }
    }

    private val fallbackListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleNewLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {
            updateGpsEnabledState()
        }

        override fun onProviderDisabled(provider: String) {
            updateGpsEnabledState()
        }
    }

    private val compassListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    emitHeadingFromMatrix()
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, gravityValues, 0, 3)
                    hasGravity = true
                    if (hasMagnet && SensorManager.getRotationMatrix(rotationMatrix, null, gravityValues, magnetValues)) {
                        emitHeadingFromMatrix()
                    }
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, magnetValues, 0, 3)
                    hasMagnet = true
                    if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravityValues, magnetValues)) {
                        emitHeadingFromMatrix()
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private fun emitHeadingFromMatrix() {
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val (axisX, axisY) = when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
        var diff = rawDeg - smoothedHeading
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        if (abs(diff) > 0.6f) {
            smoothedHeading = (smoothedHeading + diff * 0.22f + 360f) % 360f
            _telemetry.update { it.copy(headingDegrees = smoothedHeading) }
        }
    }

    fun startCompass() {
        if (isTrackingCompass) return
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationSensor != null) {
            sensorManager.registerListener(compassListener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                sensorManager.registerListener(compassListener, it, SensorManager.SENSOR_DELAY_UI)
            }
            sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let {
                sensorManager.registerListener(compassListener, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
        isTrackingCompass = true
    }

    fun stopCompass() {
        if (!isTrackingCompass) return
        sensorManager.unregisterListener(compassListener)
        isTrackingCompass = false
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates(hasPermission: Boolean) {
        updateGpsEnabledState()
        _telemetry.update { it.copy(hasPermission = hasPermission) }
        if (!hasPermission || isTrackingLocation) return

        isTrackingLocation = true
        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleNewLocation(loc)
            }
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
                .setMinUpdateIntervalMillis(1200L)
                .setMinUpdateDistanceMeters(1.5f)
                .build()
            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
        } catch (_: Throwable) {
            // Fallback to framework LocationManager below
        }

        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                    if (!_telemetry.value.hasLocation) handleNewLocation(it)
                }
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2500L,
                    2f,
                    fallbackListener,
                    Looper.getMainLooper()
                )
            } else if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    4000L,
                    5f,
                    fallbackListener,
                    Looper.getMainLooper()
                )
            }
        } catch (_: Throwable) {
            // Provider unavailable
        }
    }

    fun stopLocationUpdates() {
        if (!isTrackingLocation) return
        isTrackingLocation = false
        try {
            fusedClient.removeLocationUpdates(fusedCallback)
        } catch (_: Throwable) {
        }
        try {
            locationManager.removeUpdates(fallbackListener)
        } catch (_: Throwable) {
        }
    }

    fun refreshAddressNow() {
        val current = _telemetry.value
        val lat = current.latitude ?: return
        val lon = current.longitude ?: return
        lastGeocodedLat = null
        lastGeocodedLon = null
        resolveAddress(lat, lon)
    }

    private fun updateGpsEnabledState() {
        val enabled = try {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (_: Throwable) {
            false
        }
        _telemetry.update { it.copy(isGpsEnabled = enabled) }
    }

    private fun handleNewLocation(location: Location) {
        _telemetry.update {
            it.copy(
                latitude = location.latitude,
                longitude = location.longitude,
                altitudeMeters = if (location.hasAltitude()) location.altitude else it.altitudeMeters,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else it.accuracyMeters,
                speedMps = if (location.hasSpeed()) location.speed else 0f,
                lastUpdatedMillis = System.currentTimeMillis(),
                isGpsEnabled = true
            )
        }

        val prevLat = lastGeocodedLat
        val prevLon = lastGeocodedLon
        val shouldGeocode = if (prevLat == null || prevLon == null) {
            true
        } else {
            val results = FloatArray(1)
            Location.distanceBetween(prevLat, prevLon, location.latitude, location.longitude, results)
            results[0] >= 25f
        }

        if (shouldGeocode) {
            resolveAddress(location.latitude, location.longitude)
        }
    }

    private fun resolveAddress(lat: Double, lon: Double) {
        lastGeocodedLat = lat
        lastGeocodedLon = lon
        _telemetry.update { it.copy(isResolvingAddress = true) }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                geocode(lat, lon)
            }
            _telemetry.update {
                it.copy(
                    addressLine = result?.first ?: it.addressLine.ifEmpty { "Alamat belum tersedia" },
                    addressLines = result?.second ?: it.addressLines,
                    subArea = result?.third ?: it.subArea,
                    isResolvingAddress = false
                )
            }
        }
    }

    private suspend fun geocode(lat: Double, lon: Double): Triple<String, List<String>, String>? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale("id", "ID"))
        return try {
            val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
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

            address?.let { addr ->
                val street = listOfNotNull(
                    addr.subThoroughfare?.takeIf(String::isNotBlank),
                    addr.thoroughfare?.takeIf(String::isNotBlank)
                ).joinToString(" ").ifBlank {
                    addr.featureName?.takeIf { it.isNotBlank() && it != addr.adminArea && it != addr.subAdminArea } ?: ""
                }
                val stacked = buildList {
                    if (street.isNotBlank()) add(street)
                    addr.subLocality?.takeIf(String::isNotBlank)?.let { add(it) }
                    addr.locality?.takeIf(String::isNotBlank)?.let { if (it !in this) add(it) }
                    addr.subAdminArea?.takeIf(String::isNotBlank)?.let { if (it !in this) add(it) }
                    addr.adminArea?.takeIf(String::isNotBlank)?.let { if (it !in this) add(it) }
                }
                val fullLine = (0..addr.maxAddressLineIndex)
                    .mapNotNull { idx -> addr.getAddressLine(idx)?.takeIf(String::isNotBlank) }
                    .joinToString(", ")
                    .ifBlank { stacked.joinToString(", ") }
                val finalLines = if (stacked.isNotEmpty()) stacked else fullLine.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val area = listOfNotNull(addr.subLocality, addr.locality ?: addr.subAdminArea)
                    .distinct()
                    .joinToString(", ")
                Triple(fullLine, finalLines, area)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
