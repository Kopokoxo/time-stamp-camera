package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.model.AppScreen
import com.example.ui.GeoStampViewModel
import com.example.ui.components.CustomizeSheet
import com.example.ui.components.LocationDetailSheet
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.GalleryStampEditorScreen
import com.example.ui.theme.GeoStampTheme
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GeoStampTheme {
                GeoStampApp()
            }
        }
    }
}

@Composable
private fun GeoStampApp(viewModel: GeoStampViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    fun checkCameraPerm(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun checkLocationPerm(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    var hasCameraPermission by remember { mutableStateOf(checkCameraPerm()) }
    var hasLocationPermission by remember { mutableStateOf(checkLocationPerm()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true || checkCameraPerm()
        hasLocationPermission = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            checkLocationPerm()
        viewModel.onPermissionsState(hasLocationPermission)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importPhotoForStamping(uri)
        }
    }

    val openPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionsState(hasLocationPermission)
        if (!hasCameraPermission || !hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasCameraPermission = checkCameraPerm()
                    hasLocationPermission = checkLocationPerm()
                    viewModel.onPermissionsState(hasLocationPermission)
                    viewModel.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = uiState.currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen_transition"
            ) { screen ->
                when (screen) {
                    AppScreen.Camera -> CameraScreen(
                        uiState = uiState,
                        hasCameraPermission = hasCameraPermission,
                        onRequestPermissions = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.CAMERA,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        onToggleLens = viewModel::toggleCameraLens,
                        onZoomChange = viewModel::setZoomRatio,
                        onCaptureFile = viewModel::handleCapturedPhotoFile,
                        onCaptureError = viewModel::emitMessage,
                        onOpenSettings = { viewModel.openCustomizeSheet(0) },
                        onOpenLocationDetail = viewModel::openLocationSheet,
                        onOpenGallery = { viewModel.navigateTo(AppScreen.Gallery) },
                        onPickGalleryPhoto = openPhotoPicker
                    )
                    AppScreen.Gallery -> GalleryScreen(
                        photos = uiState.galleryPhotos,
                        onBack = { viewModel.navigateTo(AppScreen.Camera) },
                        onPickGalleryPhoto = openPhotoPicker,
                        onDeletePhoto = { viewModel.deletePhoto(it.uri) }
                    )
                    AppScreen.GalleryEditor -> GalleryStampEditorScreen(
                        editorState = uiState.editorState,
                        onBack = viewModel::closeGalleryEditor,
                        onUpdateTimestamp = viewModel::updateEditorTimestamp,
                        onUpdateConfig = viewModel::updateEditorConfig,
                        onUpdateTelemetry = viewModel::updateEditorTelemetry,
                        onApplyManualCoords = viewModel::applyEditorManualCoordinates,
                        onSearchPlaces = viewModel::searchEditorPlaces,
                        onSelectPlace = viewModel::applySearchedPlace,
                        onUseCurrentGps = viewModel::useCurrentGpsInEditor,
                        onSave = viewModel::saveEditedPhoto
                    )
                }
            }
        }
    }

    if (uiState.showCustomizeSheet) {
        CustomizeSheet(
            config = uiState.config,
            flashOption = uiState.flashOption,
            telemetry = uiState.telemetry,
            mapBitmap = uiState.miniMapBitmap,
            isLoadingMap = uiState.isLoadingMap,
            timestampMillis = uiState.currentTimeMillis,
            initialTab = uiState.customizeInitialTab,
            onConfigChange = viewModel::updateConfig,
            onCycleFlash = viewModel::cycleFlash,
            onOpenLocationDetail = viewModel::openLocationSheet,
            onDismiss = viewModel::closeCustomizeSheet
        )
    }

    if (uiState.showLocationSheet) {
        LocationDetailSheet(
            telemetry = uiState.telemetry,
            mapBitmap = uiState.miniMapBitmap,
            mapStyle = uiState.config.mapStyle,
            coordFormat = uiState.config.coordFormat,
            isLoadingMap = uiState.isLoadingMap,
            onRefresh = viewModel::refreshLocationAndMap,
            onNotify = viewModel::emitMessage,
            onDismiss = viewModel::closeLocationSheet
        )
    }
}
