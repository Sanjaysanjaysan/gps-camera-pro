package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.camera.CameraController
import com.example.camera.CameraHardwareInfo
import com.example.model.CameraLensPreference
import com.example.model.CameraMode
import com.example.model.FlashPreference
import com.example.model.GpsSignalStatus
import com.example.model.PhotoResolutionPreset
import com.example.ui.components.LiveWatermarkOverlay
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.GpsErrorRed
import com.example.ui.theme.GpsLastKnownAmber
import com.example.ui.theme.GpsLockedGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TelemetryMonoSmall
import com.example.util.ShareUtils
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: MainViewModel,
    onOpenGallery: () -> Unit,
    onOpenStampCustomization: () -> Unit,
    onOpenPhotoDetail: (Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val fieldMetadata by viewModel.fieldMetadata.collectAsStateWithLifecycle()
    val latestPhoto by viewModel.latestPhoto.collectAsStateWithLifecycle()
    val projects by viewModel.allProjects.collectAsStateWithLifecycle()
    val isProcessingCapture by viewModel.isProcessingCapture.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var activeLens by remember(settings.defaultCamera) { mutableStateOf(settings.defaultCamera) }
    var activeFlash by remember(settings.flashPreference) { mutableStateOf(settings.flashPreference) }
    var hardwareInfo by remember { mutableStateOf(CameraHardwareInfo()) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var rebindTrigger by remember { mutableStateOf(0) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var focusTapPoint by remember { mutableStateOf<Offset?>(null) }
    var shutterPressed by remember { mutableStateOf(false) }
    var showOverlayPreview by remember { mutableStateOf(true) }
    var showResolutionMenu by remember { mutableStateOf(false) }
    var showGpsSheet by remember { mutableStateOf(false) }
    var showMetadataSheet by remember { mutableStateOf(false) }

    val cameraController = remember { CameraController(context) }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) rebindTrigger++
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.locationManager.refreshLocation()
    }

    // Foreground-only GPS & camera lifecycle management (zero background tracking!)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    hasCameraPermission = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.locationManager.startUpdates()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.locationManager.stopUpdates()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.locationManager.startUpdates()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.locationManager.stopUpdates()
            cameraController.release()
        }
    }

    // Bind real CameraX hardware when permission, lens, or resolution changes
    LaunchedEffect(hasCameraPermission, activeLens, settings.photoResolution, rebindTrigger) {
        if (!hasCameraPermission) return@LaunchedEffect
        cameraError = null
        cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            lens = activeLens,
            flash = activeFlash,
            resolutionPreset = settings.photoResolution,
            onHardwareReady = { info ->
                hardwareInfo = info
                zoomRatio = info.currentZoomRatio
                cameraError = null
            },
            onError = { err ->
                cameraError = err
            }
        )
    }

    LaunchedEffect(activeFlash) {
        cameraController.updateFlashMode(activeFlash)
    }

    // Auto-hide focus reticle after 1.3s
    LaunchedEffect(focusTapPoint) {
        if (focusTapPoint != null) {
            delay(1300L)
            focusTapPoint = null
        }
    }

    LaunchedEffect(shutterPressed) {
        if (shutterPressed) {
            delay(160L)
            shutterPressed = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("camera_screen")
    ) {
        if (!hasCameraPermission) {
            CameraPermissionDeniedView(
                onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = { ShareUtils.openAppSettings(context) }
            )
        } else if (cameraError != null) {
            CameraErrorView(
                errorMessage = cameraError ?: "Camera unavailable",
                onRetry = { rebindTrigger++ },
                onSwitchLens = {
                    activeLens = activeLens.toggle()
                    rebindTrigger++
                }
            )
        } else {
            // 1. Real CameraX PreviewView with tap-to-focus & pinch-to-zoom
            @SuppressLint("ClickableViewAccessibility")
            AndroidView(
                factory = {
                    val scaleDetector = ScaleGestureDetector(
                        context,
                        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                            override fun onScale(detector: ScaleGestureDetector): Boolean {
                                val nextZoom = zoomRatio * detector.scaleFactor
                                zoomRatio = cameraController.setZoomRatio(nextZoom)
                                return true
                            }
                        }
                    )
                    previewView.setOnTouchListener { view, event ->
                        scaleDetector.onTouchEvent(event)
                        if (event.action == MotionEvent.ACTION_UP && !scaleDetector.isInProgress) {
                            cameraController.tapToFocus(previewView, event.x, event.y)
                            focusTapPoint = Offset(event.x, event.y)
                            view.performClick()
                        }
                        true
                    }
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // 2. Live real-time watermark preview aligned over the camera frame
            if (showOverlayPreview) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 112.dp, bottom = 196.dp)
                ) {
                    LiveWatermarkOverlay(
                        location = locationState,
                        metadata = fieldMetadata,
                        settings = settings
                    )
                }
            }

            // 3. Tap-to-focus precision optical reticle
            focusTapPoint?.let { point ->
                val density = LocalDensity.current
                val halfPx = with(density) { 36.dp.toPx() }
                Canvas(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (point.x - halfPx).roundToInt(),
                                (point.y - halfPx).roundToInt()
                            )
                        }
                        .size(72.dp)
                ) {
                    drawCircle(
                        color = CobaltAccent,
                        radius = size.minDimension / 2f - 2.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val tick = 8.dp.toPx()
                    drawLine(CrispWhite, Offset(cx, 0f), Offset(cx, tick), 1.5.dp.toPx())
                    drawLine(CrispWhite, Offset(cx, size.height - tick), Offset(cx, size.height), 1.5.dp.toPx())
                    drawLine(CrispWhite, Offset(0f, cy), Offset(tick, cy), 1.5.dp.toPx())
                    drawLine(CrispWhite, Offset(size.width - tick, cy), Offset(size.width, cy), 1.5.dp.toPx())
                }
            }

            // 4. Top gradient scrim + Optical Instrument HUD Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xD9090B0E), Color(0x88090B0E), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Flash control
                    IconButton(
                        onClick = {
                            activeFlash = activeFlash.next()
                            viewModel.setFlashPreference(activeFlash)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("camera_flash_button")
                    ) {
                        val flashIcon = when (activeFlash) {
                            FlashPreference.AUTO -> Icons.Filled.FlashAuto
                            FlashPreference.ON -> Icons.Filled.FlashOn
                            FlashPreference.OFF -> Icons.Filled.FlashOff
                        }
                        Icon(
                            imageVector = flashIcon,
                            contentDescription = "Flash mode: ${activeFlash.displayName}",
                            tint = if (activeFlash == FlashPreference.ON) GpsLastKnownAmber else CrispWhite
                        )
                    }

                    // Live GPS Status Pill
                    GpsTelemetryPill(
                        status = locationState.status,
                        accuracyText = if (locationState.hasValidCoordinates) {
                            settings.distanceUnit.formatAccuracy(locationState.accuracyMeters)
                        } else null,
                        onClick = { showGpsSheet = true },
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // Resolution selector + Stamp Studio button
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Surface(
                                onClick = { showResolutionMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x99161C24),
                                border = BorderStroke(1.dp, Color(0x66FFFFFF)),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("camera_resolution_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = settings.photoResolution.shortLabel,
                                        style = TelemetryMonoSmall,
                                        color = CrispWhite
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showResolutionMenu,
                                onDismissRequest = { showResolutionMenu = false }
                            ) {
                                PhotoResolutionPreset.entries.forEach { preset ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = preset.displayName,
                                                fontWeight = if (preset == settings.photoResolution) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            viewModel.setPhotoResolution(preset)
                                            showResolutionMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenStampCustomization,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("camera_customize_stamp_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Customize GPS watermark stamp",
                                tint = CrispWhite
                            )
                        }
                    }
                }

                // GPS Warning / Recovery Strip when GPS unavailable, disabled, or low accuracy
                AnimatedVisibility(
                    visible = !locationState.hasValidCoordinates || locationState.isLowAccuracy,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val isNoFix = !locationState.hasValidCoordinates
                    val bannerColor = if (isNoFix) GpsErrorRed else GpsLastKnownAmber
                    val msg = when (locationState.status) {
                        GpsSignalStatus.DISABLED -> "GPS disabled — tap to turn on Location Services"
                        GpsSignalStatus.PERMISSION_DENIED -> "Location off — tap to grant GPS permission"
                        GpsSignalStatus.ACQUIRING -> "Acquiring satellite lock… (captures allowed without fix)"
                        GpsSignalStatus.UNAVAILABLE -> "Location unavailable — photos marked unverified"
                        else -> "Low GPS accuracy (${settings.distanceUnit.formatAccuracy(locationState.accuracyMeters)}) — move outdoors"
                    }
                    Surface(
                        onClick = {
                            when (locationState.status) {
                                GpsSignalStatus.DISABLED -> ShareUtils.openLocationSettings(context)
                                GpsSignalStatus.PERMISSION_DENIED -> locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                                else -> viewModel.locationManager.refreshLocation()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = bannerColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .testTag("camera_gps_warning_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = bannerColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = CrispWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh GPS",
                                tint = CrispWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 5. Zoom ratio floating badge (visible when zoomed or multi-zoom supported)
            if (hardwareInfo.maxZoomRatio > 1.05f) {
                Surface(
                    onClick = {
                        val next = when {
                            zoomRatio < 1.5f -> 2f.coerceAtMost(hardwareInfo.maxZoomRatio)
                            zoomRatio < 3f && hardwareInfo.maxZoomRatio >= 3f -> 3f
                            else -> hardwareInfo.minZoomRatio
                        }
                        zoomRatio = cameraController.setZoomRatio(next)
                    },
                    shape = CircleShape,
                    color = Color(0xAA0D1117),
                    border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 196.dp)
                        .testTag("camera_zoom_pill")
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomRatio),
                        style = TelemetryMonoSmall,
                        color = CrispWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // 6. Bottom Controls Deck: Camera Modes + Quick Field Info + Shutter Row
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC090B0E), Color(0xF5090B0E))
                        )
                    )
                    .padding(top = 12.dp, bottom = 12.dp)
            ) {
                // Quick Field Metadata + Live Stamp Toggle Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showMetadataSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC161C24),
                        border = BorderStroke(1.dp, CobaltAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("camera_field_metadata_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = "Edit project and notes",
                                tint = CobaltAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            val label = buildString {
                                if (fieldMetadata.projectName.isNotBlank()) {
                                    append(fieldMetadata.projectName)
                                    append(" • #")
                                    append(fieldMetadata.photoNumber)
                                } else {
                                    append(settings.activeCameraMode.displayName)
                                    append(" • Add project / site notes")
                                }
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = CrispWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = { showOverlayPreview = !showOverlayPreview },
                        shape = RoundedCornerShape(12.dp),
                        color = if (showOverlayPreview) CobaltAccent.copy(alpha = 0.28f) else Color(0xAA161C24),
                        border = BorderStroke(
                            1.dp,
                            if (showOverlayPreview) CobaltAccent else Color(0x44FFFFFF)
                        ),
                        modifier = Modifier.testTag("camera_toggle_overlay_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = "Toggle watermark overlay preview",
                                tint = CrispWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "HUD",
                                style = TelemetryMonoSmall,
                                color = CrispWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4 Professional Camera Modes Selector
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CameraMode.entries) { mode ->
                        val selected = settings.activeCameraMode == mode
                        Surface(
                            onClick = { viewModel.setCameraMode(mode, applySuggestedTemplate = true) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) CobaltAccent else Color(0x99161C24),
                            border = BorderStroke(
                                1.dp,
                                if (selected) CobaltAccent else Color(0x44FFFFFF)
                            ),
                            modifier = Modifier.testTag("camera_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = CrispWhite,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Shutter Deck: Latest Photo | Animated Shutter | Lens Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Latest Captured Photo Thumbnail
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF161C24))
                            .border(1.5.dp, Color(0x66FFFFFF), RoundedCornerShape(14.dp))
                            .clickable {
                                val latest = latestPhoto
                                if (latest != null) onOpenPhotoDetail(latest.id) else onOpenGallery()
                            }
                            .testTag("camera_latest_photo_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val thumbPath = latestPhoto?.primaryDisplayPath()
                        if (thumbPath != null && File(thumbPath).exists()) {
                            AsyncImage(
                                model = File(thumbPath),
                                contentDescription = "Latest captured photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = "Open photo gallery",
                                tint = CrispWhite.copy(alpha = 0.7f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Precision Animated Shutter Button
                    val shutterScale by animateFloatAsState(
                        targetValue = if (shutterPressed) 0.88f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                        label = "shutter_scale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(78.dp)
                            .scale(shutterScale)
                            .clip(CircleShape)
                            .border(3.5.dp, CrispWhite, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(if (isProcessingCapture) CobaltAccent else CrispWhite)
                            .clickable(enabled = !isProcessingCapture) {
                                shutterPressed = true
                                val tempFile = viewModel.photoProcessor.createTempCaptureFile()
                                cameraController.capturePhoto(
                                    outputFile = tempFile,
                                    onSaved = { savedFile ->
                                        viewModel.processCapturedPhoto(savedFile)
                                    },
                                    onError = { err ->
                                        viewModel.emitMessage(err)
                                    }
                                )
                            }
                            .testTag("camera_shutter_button")
                    ) {
                        if (isProcessingCapture) {
                            CircularProgressIndicator(
                                color = CrispWhite,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(CobaltAccent)
                            )
                        }
                    }

                    // Rear / Front Camera Flip Button
                    val canSwitch = hardwareInfo.hasBackCamera && hardwareInfo.hasFrontCamera
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xBB161C24))
                            .border(1.5.dp, Color(0x55FFFFFF), CircleShape)
                            .clickable(enabled = canSwitch) {
                                activeLens = activeLens.toggle()
                                viewModel.setDefaultCamera(activeLens)
                            }
                            .testTag("camera_switch_lens_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Switch rear and front camera",
                            tint = if (canSwitch) CrispWhite else CrispWhite.copy(alpha = 0.35f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }

    if (showGpsSheet) {
        GpsTelemetryBottomSheet(
            locationState = locationState,
            settings = settings,
            onDismiss = { showGpsSheet = false },
            onRefresh = { viewModel.locationManager.refreshLocation() },
            onRequestLocationPermission = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onOpenLocationSettings = { ShareUtils.openLocationSettings(context) },
            onOpenGoogleMaps = { lat, lng ->
                ShareUtils.openInGoogleMaps(context, lat, lng, locationState.conciseLocationLine())
            }
        )
    }

    if (showMetadataSheet) {
        FieldMetadataBottomSheet(
            metadata = fieldMetadata,
            projects = projects,
            onDismiss = { showMetadataSheet = false },
            onSelectProject = { viewModel.selectActiveProject(it) },
            onUpdateMetadata = { viewModel.updateFieldMetadata(it) }
        )
    }
}

@Composable
private fun GpsTelemetryPill(
    status: GpsSignalStatus,
    accuracyText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (dotColor, icon, label) = when (status) {
        GpsSignalStatus.LOCKED -> Triple(GpsLockedGreen, Icons.Filled.GpsFixed, accuracyText ?: "GPS Locked")
        GpsSignalStatus.LAST_KNOWN -> Triple(GpsLastKnownAmber, Icons.Filled.GpsNotFixed, "Last Fix ${accuracyText.orEmpty()}".trim())
        GpsSignalStatus.ACQUIRING -> Triple(CobaltAccent, Icons.Filled.GpsNotFixed, "Acquiring…")
        GpsSignalStatus.DISABLED -> Triple(GpsErrorRed, Icons.Filled.GpsOff, "GPS Off")
        GpsSignalStatus.PERMISSION_DENIED -> Triple(GpsErrorRed, Icons.Filled.GpsOff, "No Permission")
        GpsSignalStatus.UNAVAILABLE -> Triple(GpsErrorRed, Icons.Filled.GpsOff, "Unavailable")
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xBB0D1117),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.75f)),
        modifier = modifier
            .height(36.dp)
            .testTag("camera_gps_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "GPS signal status",
                tint = dotColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = TelemetryMonoSmall,
                color = CrispWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CameraPermissionDeniedView(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CameraAlt,
                contentDescription = null,
                tint = CobaltAccent,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "Camera Permission Needed",
                style = MaterialTheme.typography.headlineSmall,
                color = CrispWhite
            )
            Text(
                text = "Grant camera access to activate the live HD viewfinder and capture GPS-stamped photos.",
                style = MaterialTheme.typography.bodyMedium,
                color = CrispWhite.copy(alpha = 0.78f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.testTag("camera_grant_permission_button")
                ) {
                    Text("Allow Camera")
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("camera_open_settings_button")
                ) {
                    Text("App Settings")
                }
            }
        }
    }
}

@Composable
private fun CameraErrorView(
    errorMessage: String,
    onRetry: () -> Unit,
    onSwitchLens: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = GpsLastKnownAmber,
                modifier = Modifier.size(52.dp)
            )
            Text(
                text = "Camera Initialization Issue",
                style = MaterialTheme.typography.headlineSmall,
                color = CrispWhite
            )
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = CrispWhite.copy(alpha = 0.8f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("camera_retry_button")
                ) {
                    Text("Retry")
                }
                OutlinedButton(
                    onClick = onSwitchLens,
                    modifier = Modifier.testTag("camera_error_switch_lens_button")
                ) {
                    Text("Switch Lens")
                }
            }
        }
    }
}
