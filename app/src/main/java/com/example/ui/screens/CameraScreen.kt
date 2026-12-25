package com.example.ui.screens

import android.content.Context
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.model.FlashOption
import com.example.ui.CameraUiState
import com.example.ui.components.WatermarkOverlay
import com.example.ui.theme.AmberGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SoftGray
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    uiState: CameraUiState,
    hasCameraPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleLens: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onCaptureFile: (File, Boolean) -> Unit,
    onCaptureError: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLocationDetail: () -> Unit,
    onOpenGallery: () -> Unit,
    onPickGalleryPhoto: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(hasCameraPermission, uiState.isFrontCamera) {
        if (!hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(uiState.flashOption.toCameraXMode())
                    .build()

                val selector = if (uiState.isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.unbindAll()
                val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                activeCamera = cam
                imageCapture = capture
                cameraError = null
                cam.cameraInfo.zoomState.value?.let { z ->
                    minZoom = z.minZoomRatio
                    maxZoom = z.maxZoomRatio
                }
            } catch (_: Throwable) {
                cameraError = "Kamera tidak tersedia pada perangkat ini"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
        }
    }

    LaunchedEffect(uiState.flashOption, imageCapture) {
        imageCapture?.flashMode = uiState.flashOption.toCameraXMode()
    }

    LaunchedEffect(uiState.zoomRatio, activeCamera) {
        activeCamera?.cameraControl?.setZoomRatio(uiState.zoomRatio.coerceIn(minZoom, maxZoom))
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900L)
            focusPoint = null
        }
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(110L)
            showShutterFlash = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Viewfinder occupies nearly the entire screen, clean like Timestamp Camera APK
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                val ratio = uiState.config.aspectRatio.portraitRatio
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .background(Color(0xFF10151E))
                        .pointerInput(hasCameraPermission, activeCamera) {
                            detectTapGestures { offset ->
                                focusPoint = offset
                                val cam = activeCamera ?: return@detectTapGestures
                                val factory = previewView.meteringPointFactory
                                val point = factory.createPoint(offset.x, offset.y)
                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                runCatching { cam.cameraControl.startFocusAndMetering(action) }
                            }
                        }
                        .pointerInput(minZoom, maxZoom) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    onZoomChange((uiState.zoomRatio * zoom).coerceIn(minZoom, maxZoom))
                                }
                            }
                        }
                ) {
                    if (hasCameraPermission && cameraError == null) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CameraFallbackState(
                            hasPermission = hasCameraPermission,
                            errorMessage = cameraError,
                            onRequestPermissions = onRequestPermissions
                        )
                    }

                    if (uiState.config.showGrid) {
                        RuleOfThirdsGrid(modifier = Modifier.fillMaxSize())
                    }

                    // Tap-to-focus reticle
                    focusPoint?.let { pt ->
                        val density = LocalDensity.current
                        val halfPx = with(density) { 28.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset((pt.x - halfPx).roundToInt(), (pt.y - halfPx).roundToInt())
                                }
                                .size(56.dp)
                                .border(1.8.dp, AmberGold, RoundedCornerShape(10.dp))
                        )
                    }

                    // Reference-style full overlay:
                    // Top-Left Compass Dial + Bottom-Left translucent Street Map + Bottom-Right stacked white text
                    WatermarkOverlay(
                        config = uiState.config,
                        telemetry = uiState.telemetry,
                        mapBitmap = uiState.miniMapBitmap,
                        isLoadingMap = uiState.isLoadingMap,
                        timestampMillis = uiState.currentTimeMillis,
                        onMapClick = onOpenLocationDetail,
                        onTextClick = onOpenSettings,
                        modifier = Modifier.fillMaxSize()
                    )

                    // ONLY 1 single gear icon button for ALL settings & customization
                    Surface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = GlassPanel,
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, GlassBorder),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(48.dp)
                            .testTag("settings_gear_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Pengaturan kamera dan timestamp",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showShutterFlash,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.72f))
                        )
                    }
                }
            }

            // Dedicated button to add timestamp to an existing gallery photo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = onPickGalleryPhoto,
                    shape = CircleShape,
                    color = GlassPanel,
                    border = androidx.compose.foundation.BorderStroke(0.9.dp, GlassBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("stamp_gallery_photo_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Tambah timestamp foto dari galeri",
                            tint = AmberGold,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Stamp Foto Galeri",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Minimal bottom shutter dock
            ShutterDock(
                latestPhotoUri = uiState.galleryPhotos.firstOrNull()?.uri?.toString(),
                isCapturing = uiState.isCapturing,
                onOpenGallery = onOpenGallery,
                onShutter = {
                    if (!hasCameraPermission) {
                        onRequestPermissions()
                        return@ShutterDock
                    }
                    val capture = imageCapture
                    if (capture == null) {
                        onCaptureError("Kamera belum siap")
                        return@ShutterDock
                    }
                    showShutterFlash = true
                    capturePhotoToTempFile(
                        context = context,
                        imageCapture = capture,
                        isFront = uiState.isFrontCamera,
                        onSuccess = onCaptureFile,
                        onError = onCaptureError
                    )
                },
                onFlipCamera = onToggleLens,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            )
        }
    }
}

@Composable
private fun ShutterDock(
    latestPhotoUri: String?,
    isCapturing: Boolean,
    onOpenGallery: () -> Unit,
    onShutter: () -> Unit,
    onFlipCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isCapturing) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 450f),
        label = "shutter_scale"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onOpenGallery,
            shape = CircleShape,
            color = Color(0xFF1C222D),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
            modifier = Modifier
                .size(54.dp)
                .testTag("gallery_button")
        ) {
            if (latestPhotoUri != null) {
                AsyncImage(
                    model = latestPhotoUri,
                    contentDescription = "Buka galeri foto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "Buka galeri foto",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(80.dp)
                .scale(scale)
                .clip(CircleShape)
                .border(4.dp, Color.White, CircleShape)
                .padding(6.dp)
                .clip(CircleShape)
                .background(if (isCapturing) AmberGold else Color.White)
                .clickable(enabled = !isCapturing, onClick = onShutter)
                .testTag("shutter_button"),
            contentAlignment = Alignment.Center
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = ObsidianBg,
                    strokeWidth = 3.dp
                )
            }
        }

        Surface(
            onClick = onFlipCamera,
            shape = CircleShape,
            color = Color(0xFF1C222D),
            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .size(54.dp)
                .testTag("flip_camera_button")
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = "Ganti kamera depan atau belakang",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun RuleOfThirdsGrid(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val lineColor = Color.White.copy(alpha = 0.28f)
        val stroke = 1.dp.toPx()
        drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke)
        drawLine(lineColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), stroke)
        drawLine(lineColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke)
        drawLine(lineColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), stroke)
    }
}

@Composable
private fun CameraFallbackState(
    hasPermission: Boolean,
    errorMessage: String?,
    onRequestPermissions: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = AmberGold.copy(alpha = 0.14f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = errorMessage ?: "Aktifkan Kamera & GPS",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (errorMessage != null) {
                "Pastikan perangkat memiliki kamera aktif lalu buka ulang aplikasi."
            } else {
                "Izin dibutuhkan agar pratinjau kamera, peta street view, dan koordinat GPS bekerja otomatis."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = SoftGray,
            textAlign = TextAlign.Center
        )
        if (!hasPermission) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRequestPermissions,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("grant_permissions_button")
            ) {
                Text("Izinkan Sekarang", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun FlashOption.toCameraXMode(): Int = when (this) {
    FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
    FlashOption.ON -> ImageCapture.FLASH_MODE_ON
    FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
}

private fun capturePhotoToTempFile(
    context: Context,
    imageCapture: ImageCapture,
    isFront: Boolean,
    onSuccess: (File, Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val file = File(context.cacheDir, "raw_${System.currentTimeMillis()}.jpg")
    val options = ImageCapture.OutputFileOptions.Builder(file).build()
    imageCapture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onSuccess(file, isFront)
            }

            override fun onError(exception: ImageCaptureException) {
                onError("Gagal mengambil foto: ${exception.message ?: "Error kamera"}")
            }
        }
    )
}
