package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocationTracker
import com.example.data.MediaGalleryRepository
import com.example.data.PhotoStampRenderer
import com.example.data.StampPreferencesRepository
import com.example.data.StreetMapTileRepository
import com.example.model.AppScreen
import com.example.model.CapturedPhoto
import com.example.model.FlashOption
import com.example.model.GpsTelemetry
import com.example.model.StampConfig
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
import java.io.File
import kotlin.math.abs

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
    val customizeInitialTab: Int = 0
)

class GeoStampViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = StampPreferencesRepository(application)
    private val locationTracker = LocationTracker(application)
    private val mapRepo = StreetMapTileRepository(application)
    private val renderer = PhotoStampRenderer(application)
    private val galleryRepo = MediaGalleryRepository(application)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var lastMapLat: Double? = null
    private var lastMapLon: Double? = null
    private var lastMapZoom: Int? = null
    private var lastMapStyleId: String? = null
    private var mapFetchJob: Job? = null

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

    fun setCapturing(capturing: Boolean) {
        _uiState.update { it.copy(isCapturing = capturing) }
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
                capturedAtMillis = captureTime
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
