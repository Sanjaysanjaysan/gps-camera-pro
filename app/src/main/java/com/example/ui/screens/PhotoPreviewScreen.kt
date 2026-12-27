package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.theme.GpsLastKnownAmber
import com.example.ui.theme.GpsLockedGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TelemetryMonoSmall
import com.example.util.ShareUtils
import com.example.viewmodel.MainViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoPreviewScreen(
    photoId: Long,
    viewModel: MainViewModel,
    onBackToCamera: () -> Unit,
    onOpenDetails: (Long) -> Unit
) {
    val context = LocalContext.current
    val photo by viewModel.observePhoto(photoId).collectAsStateWithLifecycle(initialValue = null)
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var showOriginal by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = { Text("Capture Preview") },
                navigationIcon = {
                    IconButton(
                        onClick = onBackToCamera,
                        modifier = Modifier.testTag("preview_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to camera"
                        )
                    }
                },
                actions = {
                    photo?.let { p ->
                        IconButton(
                            onClick = {
                                val targetPath = if (showOriginal) p.originalFilePath ?: p.stampedFilePath
                                else p.stampedFilePath ?: p.originalFilePath
                                targetPath?.let { ShareUtils.shareImageFile(context, File(it)) }
                            },
                            modifier = Modifier.testTag("preview_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share photo")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0E1218),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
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
                Text("Loading captured photo…", color = Color.White)
            }
            return@Scaffold
        }

        val hasBoth = !item.stampedFilePath.isNullOrBlank() && !item.originalFilePath.isNullOrBlank()
        val displayPath = if (showOriginal) item.originalFilePath ?: item.stampedFilePath
        else item.stampedFilePath ?: item.originalFilePath

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .testTag("photo_preview_screen")
        ) {
            if (hasBoth) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    FilterChip(
                        selected = !showOriginal,
                        onClick = { showOriginal = false },
                        label = { Text("Stamped HD") },
                        modifier = Modifier.testTag("preview_stamped_chip")
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    FilterChip(
                        selected = showOriginal,
                        onClick = { showOriginal = true },
                        label = { Text("Original") },
                        modifier = Modifier.testTag("preview_original_chip")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                if (displayPath != null && File(displayPath).exists()) {
                    AsyncImage(
                        model = File(displayPath),
                        contentDescription = "Captured GPS photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("Image file not found", color = Color.White)
                }
            }

            // GPS Verification Summary + Clickable Google Maps URL
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (item.hasVerifiedGps && item.latitude != null && item.longitude != null) {
                        val mapsUrl = ShareUtils.googleMapsUrl(item.latitude, item.longitude)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = if (item.isFreshFix) GpsLockedGreen else GpsLastKnownAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = item.fullAddress ?: String.format(
                                    "%.6f, %.6f  (%s)",
                                    item.latitude,
                                    item.longitude,
                                    settings.distanceUnit.formatAccuracy(item.accuracyMeters)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable {
                                    ShareUtils.openInGoogleMaps(context, item.latitude, item.longitude, item.fullAddress)
                                }
                                .testTag("preview_maps_url")
                        ) {
                            Text(
                                text = mapsUrl,
                                style = TelemetryMonoSmall,
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = "Open in Google Maps",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = GpsLastKnownAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Captured without verified GPS fix",
                                style = MaterialTheme.typography.bodySmall,
                                color = GpsLastKnownAmber
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.deletePhoto(item) { onBackToCamera() }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_retake_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Discard")
                        }
                        OutlinedButton(
                            onClick = { onOpenDetails(item.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_details_button")
                        ) {
                            Text("Details")
                        }
                        Button(
                            onClick = onBackToCamera,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_keep_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Keep")
                        }
                    }
                }
            }
        }
    }
}
