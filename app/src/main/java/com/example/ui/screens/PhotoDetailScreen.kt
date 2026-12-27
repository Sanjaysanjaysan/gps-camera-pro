package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.model.CameraMode
import com.example.model.WatermarkTemplate
import com.example.model.formatDateTime
import com.example.ui.theme.GpsErrorRed
import com.example.ui.theme.GpsLastKnownAmber
import com.example.ui.theme.GpsLockedGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TelemetryMonoSmall
import com.example.ui.theme.TelemetryMonoStyle
import com.example.util.ShareUtils
import com.example.viewmodel.MainViewModel
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoDetailScreen(
    photoId: Long,
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val photo by viewModel.observePhoto(photoId).collectAsStateWithLifecycle(initialValue = null)
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var showOriginal by remember { mutableStateOf(false) }
    var showFullscreenViewer by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Photo Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    photo?.let { item ->
                        IconButton(
                            onClick = {
                                val target = if (showOriginal) item.originalFilePath ?: item.stampedFilePath
                                else item.stampedFilePath ?: item.originalFilePath
                                target?.let { ShareUtils.shareImageFile(context, File(it)) }
                            },
                            modifier = Modifier.testTag("detail_top_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share photo")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_top_delete_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete photo", tint = GpsErrorRed)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val item = photo
        if (item == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Photo not found.")
            }
            return@Scaffold
        }

        val hasStamped = !item.stampedFilePath.isNullOrBlank() && File(item.stampedFilePath).exists()
        val hasOriginal = !item.originalFilePath.isNullOrBlank() && File(item.originalFilePath).exists()
        val activePath = if (showOriginal && hasOriginal) item.originalFilePath else item.stampedFilePath ?: item.originalFilePath

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("photo_detail_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stamped vs Original Toggle
            if (hasStamped && hasOriginal) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    FilterChip(
                        selected = !showOriginal,
                        onClick = { showOriginal = false },
                        label = { Text("Stamped Photo") },
                        modifier = Modifier.testTag("detail_stamped_toggle")
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    FilterChip(
                        selected = showOriginal,
                        onClick = { showOriginal = true },
                        label = { Text("Original Photo") },
                        modifier = Modifier.testTag("detail_original_toggle")
                    )
                }
            }

            // Hero Photo Viewer Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clickable { showFullscreenViewer = true }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activePath != null && File(activePath).exists()) {
                        AsyncImage(
                            model = File(activePath),
                            contentDescription = "Captured GPS photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    IconButton(
                        onClick = { showFullscreenViewer = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xAA090B0E))
                            .testTag("detail_fullscreen_button")
                    ) {
                        Icon(
                            Icons.Filled.Fullscreen,
                            contentDescription = "View full screen",
                            tint = Color.White
                        )
                    }
                }
            }

            // Primary Quick Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        activePath?.let { ShareUtils.shareImageFile(context, File(it)) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }

                if (item.hasVerifiedGps && item.latitude != null && item.longitude != null) {
                    OutlinedButton(
                        onClick = {
                            ShareUtils.openInGoogleMaps(context, item.latitude, item.longitude, item.fullAddress)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_open_maps_button")
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Maps")
                    }
                }
            }

            // Secondary Export & Copy Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = hasOriginal,
                    onClick = { viewModel.exportPhotoToGallery(item.originalFilePath, "Originals") },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_export_original_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export Orig", maxLines = 1)
                }
                OutlinedButton(
                    enabled = hasStamped,
                    onClick = { viewModel.exportPhotoToGallery(item.stampedFilePath, "Stamped") },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_export_stamped_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export Stamp", maxLines = 1)
                }
            }

            // GPS Telemetry & Clickable Google Maps URL Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (item.hasVerifiedGps) Icons.Filled.GpsFixed else Icons.Filled.GpsOff,
                                contentDescription = null,
                                tint = when {
                                    item.hasVerifiedGps && item.isFreshFix -> GpsLockedGreen
                                    item.hasVerifiedGps -> GpsLastKnownAmber
                                    else -> GpsErrorRed
                                }
                            )
                            Text(
                                text = "GPS Location Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (item.hasVerifiedGps && item.latitude != null && item.longitude != null) {
                            TextButton(
                                onClick = {
                                    val coords = String.format(Locale.US, "%.6f, %.6f", item.latitude, item.longitude)
                                    ShareUtils.copyToClipboard(context, "GPS Coordinates", coords)
                                    viewModel.emitMessage("Coordinates copied: $coords")
                                },
                                modifier = Modifier.testTag("detail_copy_coords_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy")
                            }
                        }
                    }

                    HorizontalDivider()

                    if (item.hasVerifiedGps && item.latitude != null && item.longitude != null) {
                        val mapsUrl = ShareUtils.googleMapsUrl(item.latitude, item.longitude)
                        DetailRow("Fix Status", if (item.isFreshFix) "Fresh Verified GPS Fix" else "Last Known Fix")
                        DetailRow("Latitude", String.format(Locale.US, "%.6f", item.latitude), mono = true)
                        DetailRow("Longitude", String.format(Locale.US, "%.6f", item.longitude), mono = true)
                        DetailRow("Accuracy", settings.distanceUnit.formatAccuracy(item.accuracyMeters), mono = true)
                        DetailRow("Full Address", item.fullAddress ?: "Address unavailable")
                        item.localityOrVillage?.let { DetailRow("Village / Locality", it) }
                        item.cityOrDistrict?.let { DetailRow("City / District", it) }
                        item.state?.let { DetailRow("State", it) }
                        item.country?.let { DetailRow("Country", it) }
                        item.postalCode?.let { DetailRow("PIN Code", it, mono = true) }

                        // Clickable Google Maps URL
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .clickable {
                                    ShareUtils.openInGoogleMaps(context, item.latitude, item.longitude, item.fullAddress)
                                }
                                .padding(12.dp)
                                .testTag("detail_clickable_maps_url")
                        ) {
                            Text(
                                text = "Google Maps Link (Tap to Open)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = mapsUrl,
                                    style = TelemetryMonoSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = "Open Google Maps link",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Location unavailable — this photo was captured without a verified GPS fix.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GpsLastKnownAmber
                        )
                    }
                }
            }

            // Capture & Project Documentation Metadata Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Capture & Field Metadata",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()
                    DetailRow("Capture Time", formatDateTime(item.capturedAtMillis, settings.dateFormat, settings.timeFormat), mono = true)
                    DetailRow("Camera Mode", CameraMode.fromName(item.cameraMode).displayName)
                    DetailRow("Stamp Template", WatermarkTemplate.fromName(item.watermarkTemplate).displayName)
                    if (item.projectName.isNotBlank()) DetailRow("Project", item.projectName)
                    if (item.siteName.isNotBlank()) DetailRow("Site / Field", item.siteName)
                    if (item.companyName.isNotBlank()) DetailRow("Company", item.companyName)
                    if (item.inspectionCategory.isNotBlank()) DetailRow("Category", item.inspectionCategory)
                    if (item.cropName.isNotBlank()) DetailRow("Crop", item.cropName)
                    if (item.villageName.isNotBlank()) DetailRow("Village", item.villageName)
                    DetailRow("Photo Number", "#${item.photoNumber}", mono = true)
                    if (item.notes.isNotBlank()) DetailRow("Notes", item.notes)
                    if (item.widthPx > 0 && item.heightPx > 0) {
                        DetailRow("Resolution", "${item.widthPx} × ${item.heightPx} px", mono = true)
                    }
                    DetailRow("Storage Size", ShareUtils.formatBytes(item.fileSizeBytes), mono = true)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showFullscreenViewer && photo != null) {
        val path = if (showOriginal) photo!!.originalFilePath ?: photo!!.stampedFilePath
        else photo!!.stampedFilePath ?: photo!!.originalFilePath
        if (path != null) {
            FullscreenPhotoDialog(
                imagePath = path,
                onDismiss = { showFullscreenViewer = false }
            )
        }
    }

    if (showDeleteConfirm && photo != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Photo?") },
            text = { Text("This permanently removes both the stamped and original files stored by GPS Camera Pro.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = GpsErrorRed),
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePhoto(photo!!) { onNavigateBack() }
                    },
                    modifier = Modifier.testTag("detail_confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = if (mono) TelemetryMonoStyle else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FullscreenPhotoDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                }
        ) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = "Fullscreen photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xBB090B0E))
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close fullscreen", tint = Color.White)
            }
        }
    }
}
