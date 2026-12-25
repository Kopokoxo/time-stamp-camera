package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeocodedPlace
import com.example.data.LocationTracker
import com.example.data.MediaGalleryRepository
import com.example.data.PhotoImportHelper
import com.example.data.PhotoStampRenderer
import com.example.data.StampPreferencesRepository
import com.example.data.StreetMapTileRepository
import com.example.model.AppScreen
import com.example.model.CapturedPhoto
import com.example.model.FlashOption
import com.example.model.GpsTelemetry
import com.example.model.StampConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class GalleryEditorState(
    val sourceFile: File? = null,
    val imageAspectRatio: Float = 0.75f,
    val originalExifDateMillis: Long? = null,
    val customTimestampMillis: Long = System.currentTimeMillis(),
    val customTelemetry: GpsTelemetry = GpsTelemetry(hasPermission = true),
    val editorConfig: StampConfig = StampConfig(),
    val editorMapBitmap: Bitmap? = null,
    val isLoadingEditorMap: Boolean = false,
    val isSearchingPlaces: Boolean = false,
    val searchResults: List<GeocodedPlace> = emptyList(),
    val isSaving: Boolean = false
)

data class CameraUiState(
    val currentScreen: AppScreen = AppScreen.Camera,
    val config: StampConfig = StampConfig(),
    val telemetry: GpsTelemetry = GpsTelemetry(),
    val currentTimeMillis: Long = System.currentTimeMillis(),
    val miniMapBitmap: Bitmap? = null,
    val isLoadingMap: Boolean = false,
    val isFrontCamera: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,
    val zoomRatio: Float = 1f,
    val isCapturing: Boolean = false,
    val galleryPhotos: List<CapturedPhoto> = emptyList(),
    val showCustomizeSheet: Boolean = false,
    val showLocationSheet: Boolean = false,
    val customizeInitialTab: Int = 0,
    val editorState: GalleryEditorState = GalleryEditorState()
)

class GeoStampViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = StampPreferencesRepository(application)
    private val locationTracker = LocationTracker(application)
    private val mapRepo = StreetMapTileRepository(application)
    private val renderer = PhotoStampRenderer(application)
    private val galleryRepo = MediaGalleryRepository(application)
    private val importHelper = PhotoImportHelper(application)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var lastMapLat: Double? = null
    private var lastMapLon: Double? = null
    private var lastMapZoom: Int? = null
    private var lastMapStyleId: String? = null
    private var mapFetchJob: Job? = null
    private var editorMapFetchJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.configFlow.collectLatest { saved ->
                _uiState.update { it.copy(config = saved) }
                maybeRefreshMiniMap()
            }
        }
        viewModelScope.launch {
            locationTracker.telemetry.collectLatest { tel ->
                _uiState.update { it.copy(telemetry = tel) }
                maybeRefreshMiniMap()
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _uiState.update { it.copy(currentTimeMillis = System.currentTimeMillis()) }
                delay(1000L)
            }
        }
        refreshGallery()
    }

    fun onPermissionsState(hasLocationPermission: Boolean) {
        locationTracker.startLocationUpdates(hasLocationPermission)
        locationTracker.startCompass()
    }

    fun onResume() {
        locationTracker.startCompass()
        val hasPerm = _uiState.value.telemetry.hasPermission
        if (hasPerm) locationTracker.startLocationUpdates(true)
        refreshGallery()
    }

    fun onPause() {
        locationTracker.stopCompass()
        locationTracker.stopLocationUpdates()
    }

    fun updateConfig(transform: (StampConfig) -> StampConfig) {
        val next = transform(_uiState.value.config)
        _uiState.update { it.copy(config = next) }
        viewModelScope.launch { prefsRepo.saveConfig(next) }
        maybeRefreshMiniMap(forceIfStyleChanged = true)
    }

    fun refreshLocationAndMap() {
        locationTracker.refreshAddressNow()
        lastMapLat = null
        maybeRefreshMiniMap(force = true)
    }

    private fun maybeRefreshMiniMap(force: Boolean = false, forceIfStyleChanged: Boolean = false) {
        val state = _uiState.value
        val lat = state.telemetry.latitude ?: return
        val lon = state.telemetry.longitude ?: return
        val zoom = state.config.mapZoom
        val style = state.config.mapStyle

        val styleChanged = lastMapStyleId != style.id || lastMapZoom != zoom
        val movedEnough = lastMapLat == null || lastMapLon == null ||
            abs(lat - (lastMapLat ?: 0.0)) > 0.00018 ||
            abs(lon - (lastMapLon ?: 0.0)) > 0.00018

        if (!force && !(forceIfStyleChanged && styleChanged) && !styleChanged && !movedEnough) {
            return
        }

        lastMapLat = lat
        lastMapLon = lon
        lastMapZoom = zoom
        lastMapStyleId = style.id

        mapFetchJob?.cancel()
        mapFetchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMap = true) }
            val bmp = mapRepo.getMiniMapBitmap(
                latitude = lat,
                longitude = lon,
                zoom = zoom,
                style = style,
                outputSizePx = 360
            )
            _uiState.update { it.copy(miniMapBitmap = bmp, isLoadingMap = false) }
        }
    }

    fun toggleCameraLens() {
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera, zoomRatio = 1f) }
    }

    fun cycleFlash() {
        _uiState.update { state ->
            val next = when (state.flashOption) {
                FlashOption.OFF -> FlashOption.AUTO
                FlashOption.AUTO -> FlashOption.ON
                FlashOption.ON -> FlashOption.OFF
            }
            state.copy(flashOption = next)
        }
    }

    fun setZoomRatio(zoom: Float) {
        _uiState.update { it.copy(zoomRatio = zoom.coerceIn(0.5f, 8f)) }
    }

    fun handleCapturedPhotoFile(file: File, isFrontCamera: Boolean) {
        val snapshot = _uiState.value
        val captureTime = System.currentTimeMillis()
        viewModelScope.launch {
            _uiState.update { it.copy(isCapturing = true) }
            val uri = renderer.stampAndSavePhoto(
                sourceFile = file,
                isFrontCamera = isFrontCamera,
                config = snapshot.config,
                telemetry = snapshot.telemetry,
                mapBitmap = snapshot.miniMapBitmap,
                capturedAtMillis = captureTime,
                cropToAspectRatio = true,
                deleteSourceAfter = true
            )
            _uiState.update { it.copy(isCapturing = false) }
            if (uri != null) {
                val incremented = snapshot.config.copy(nextIndexNumber = snapshot.config.nextIndexNumber + 1)
                _uiState.update { it.copy(config = incremented) }
                prefsRepo.saveConfig(incremented)
                _events.tryEmit("Foto #${snapshot.config.nextIndexNumber} tersimpan di GeoStampCam")
                refreshGallery()
            } else {
                _events.tryEmit("Gagal menyimpan foto")
            }
        }
    }

    // --- Gallery Photo Timestamp Editor ---

    fun importPhotoForStamping(uri: Uri) {
        viewModelScope.launch {
            val meta = importHelper.copyUriAndReadMetadata(uri)
            if (meta == null) {
                _events.tryEmit("Gagal membuka foto dari galeri")
                return@launch
            }

            val aspectRatio = withContext(Dispatchers.IO) {
                readOrientedAspectRatio(meta.tempFile)
            }

            val snapshot = _uiState.value
            val initialTime = meta.dateTakenMillis ?: System.currentTimeMillis()
            val hasExifLoc = meta.latitude != null && meta.longitude != null
            val initialTel = if (hasExifLoc) {
                GpsTelemetry(
                    latitude = meta.latitude,
                    longitude = meta.longitude,
                    altitudeMeters = meta.altitudeMeters ?: snapshot.telemetry.altitudeMeters,
                    speedMps = 0f,
                    headingDegrees = snapshot.telemetry.headingDegrees,
                    hasPermission = true,
                    isGpsEnabled = true
                )
            } else {
                snapshot.telemetry.copy(hasPermission = true)
            }

            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.GalleryEditor,
                    editorState = GalleryEditorState(
                        sourceFile = meta.tempFile,
                        imageAspectRatio = aspectRatio,
                        originalExifDateMillis = meta.dateTakenMillis,
                        customTimestampMillis = initialTime,
                        customTelemetry = initialTel,
                        editorConfig = snapshot.config,
                        editorMapBitmap = if (!hasExifLoc) snapshot.miniMapBitmap else null,
                        searchResults = emptyList()
                    )
                )
            }

            val lat = initialTel.latitude
            val lon = initialTel.longitude
            if (lat != null && lon != null) {
                refreshEditorMap(lat, lon)
                if (hasExifLoc || initialTel.addressLines.isEmpty()) {
                    reverseGeocodeEditorCoords(lat, lon)
                }
            }
        }
    }

    fun updateEditorTimestamp(millis: Long) {
        _uiState.update {
            it.copy(editorState = it.editorState.copy(customTimestampMillis = millis))
        }
    }

    fun updateEditorConfig(transform: (StampConfig) -> StampConfig) {
        val prev = _uiState.value.editorState.editorConfig
        val next = transform(prev)
        _uiState.update {
            it.copy(editorState = it.editorState.copy(editorConfig = next))
        }
        if (prev.mapStyle != next.mapStyle || prev.mapZoom != next.mapZoom) {
            val tel = _uiState.value.editorState.customTelemetry
            if (tel.latitude != null && tel.longitude != null) {
                refreshEditorMap(tel.latitude, tel.longitude)
            }
        }
    }

    fun updateEditorTelemetry(transform: (GpsTelemetry) -> GpsTelemetry) {
        _uiState.update {
            it.copy(
                editorState = it.editorState.copy(
                    customTelemetry = transform(it.editorState.customTelemetry)
                )
            )
        }
    }

    fun applyEditorManualCoordinates(lat: Double, lon: Double) {
        val safeLat = lat.coerceIn(-85.0, 85.0)
        val safeLon = lon.coerceIn(-180.0, 180.0)
        _uiState.update {
            it.copy(
                editorState = it.editorState.copy(
                    customTelemetry = it.editorState.customTelemetry.copy(
                        latitude = safeLat,
                        longitude = safeLon,
                        hasPermission = true
                    ),
                    searchResults = emptyList()
                )
            )
        }
        refreshEditorMap(safeLat, safeLon)
        reverseGeocodeEditorCoords(safeLat, safeLon)
    }

    fun searchEditorPlaces(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(editorState = it.editorState.copy(isSearchingPlaces = true)) }
            val results = importHelper.searchPlaces(query)
            _uiState.update {
                it.copy(
                    editorState = it.editorState.copy(
                        isSearchingPlaces = false,
                        searchResults = results
                    )
                )
            }
            if (results.isEmpty()) {
                _events.tryEmit("Lokasi tidak ditemukan")
            }
        }
    }

    fun applySearchedPlace(place: GeocodedPlace) {
        _uiState.update {
            it.copy(
                editorState = it.editorState.copy(
                    customTelemetry = it.editorState.customTelemetry.copy(
                        latitude = place.latitude,
                        longitude = place.longitude,
                        addressLine = place.addressLine,
                        addressLines = place.addressLines,
                        subArea = place.subArea,
                        hasPermission = true
                    ),
                    searchResults = emptyList()
                )
            )
        }
        refreshEditorMap(place.latitude, place.longitude)
    }

    fun useCurrentGpsInEditor() {
        val current = _uiState.value.telemetry
        if (!current.hasLocation) {
            _events.tryEmit("Sinyal GPS saat ini belum terkunci")
            return
        }
        _uiState.update {
            it.copy(
                editorState = it.editorState.copy(
                    customTelemetry = current.copy(hasPermission = true),
                    editorMapBitmap = _uiState.value.miniMapBitmap,
                    searchResults = emptyList()
                )
            )
        }
        val lat = current.latitude!!
        val lon = current.longitude!!
        refreshEditorMap(lat, lon)
    }

    private fun refreshEditorMap(lat: Double, lon: Double) {
        val cfg = _uiState.value.editorState.editorConfig
        editorMapFetchJob?.cancel()
        editorMapFetchJob = viewModelScope.launch {
            _uiState.update { it.copy(editorState = it.editorState.copy(isLoadingEditorMap = true)) }
            val bmp = mapRepo.getMiniMapBitmap(
                latitude = lat,
                longitude = lon,
                zoom = cfg.mapZoom,
                style = cfg.mapStyle,
                outputSizePx = 360
            )
            _uiState.update {
                it.copy(editorState = it.editorState.copy(editorMapBitmap = bmp, isLoadingEditorMap = false))
            }
        }
    }

    private fun reverseGeocodeEditorCoords(lat: Double, lon: Double) {
        viewModelScope.launch {
            val place = importHelper.reverseGeocode(lat, lon) ?: return@launch
            _uiState.update {
                it.copy(
                    editorState = it.editorState.copy(
                        customTelemetry = it.editorState.customTelemetry.copy(
                            addressLine = place.addressLine,
                            addressLines = place.addressLines,
                            subArea = place.subArea
                        )
                    )
                )
            }
        }
    }

    fun saveEditedPhoto() {
        val ed = _uiState.value.editorState
        val srcFile = ed.sourceFile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(editorState = it.editorState.copy(isSaving = true)) }
            val uri = renderer.stampAndSavePhoto(
                sourceFile = srcFile,
                isFrontCamera = false,
                config = ed.editorConfig,
                telemetry = ed.customTelemetry,
                mapBitmap = ed.editorMapBitmap,
                capturedAtMillis = ed.customTimestampMillis,
                cropToAspectRatio = false,
                deleteSourceAfter = false
            )
            if (uri != null) {
                val incremented = _uiState.value.config.copy(
                    nextIndexNumber = ed.editorConfig.nextIndexNumber + 1
                )
                _uiState.update {
                    it.copy(
                        config = incremented,
                        editorState = it.editorState.copy(
                            isSaving = false,
                            editorConfig = it.editorState.editorConfig.copy(
                                nextIndexNumber = ed.editorConfig.nextIndexNumber + 1
                            )
                        )
                    )
                }
                prefsRepo.saveConfig(incremented)
                _events.tryEmit("Foto timestamp tersimpan di Pictures/GeoStampCam")
                refreshGallery()
            } else {
                _uiState.update { it.copy(editorState = it.editorState.copy(isSaving = false)) }
                _events.tryEmit("Gagal menyimpan foto")
            }
        }
    }

    fun closeGalleryEditor() {
        _uiState.value.editorState.sourceFile?.let { file ->
            runCatching { file.delete() }
        }
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.Camera,
                editorState = GalleryEditorState()
            )
        }
    }

    private fun readOrientedAspectRatio(file: File): Float {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return 0.75f
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val swapped = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270
        val w = if (swapped) opts.outHeight else opts.outWidth
        val h = if (swapped) opts.outWidth else opts.outHeight
        return (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.2f)
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
        if (screen == AppScreen.Gallery) {
            refreshGallery()
        }
    }

    fun openCustomizeSheet(tabIndex: Int = 0) {
        _uiState.update { it.copy(showCustomizeSheet = true, customizeInitialTab = tabIndex) }
    }

    fun closeCustomizeSheet() {
        _uiState.update { it.copy(showCustomizeSheet = false) }
    }

    fun openLocationSheet() {
        _uiState.update { it.copy(showLocationSheet = true) }
    }

    fun closeLocationSheet() {
        _uiState.update { it.copy(showLocationSheet = false) }
    }

    fun refreshGallery() {
        viewModelScope.launch {
            val photos = galleryRepo.loadCapturedPhotos()
            _uiState.update { it.copy(galleryPhotos = photos) }
        }
    }

    fun deletePhoto(uri: Uri) {
        viewModelScope.launch {
            val deleted = galleryRepo.deletePhoto(uri)
            if (deleted) {
                _events.tryEmit("Foto dihapus")
                refreshGallery()
            } else {
                _events.tryEmit("Gagal menghapus foto")
            }
        }
    }
}
