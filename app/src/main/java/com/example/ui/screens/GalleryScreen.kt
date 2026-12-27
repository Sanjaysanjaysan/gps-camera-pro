package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.PhotoEntity
import com.example.model.CameraMode
import com.example.model.formatDate
import com.example.model.formatTime
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.GpsLastKnownAmber
import com.example.ui.theme.GpsLockedGreen
import com.example.ui.theme.TelemetryMonoSmall
import com.example.viewmodel.GalleryDateFilter
import com.example.viewmodel.GalleryGpsFilter
import com.example.viewmodel.MainViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    viewModel: MainViewModel,
    onOpenPhotoDetail: (Long) -> Unit,
    onNavigateToCamera: () -> Unit
) {
    val photos by viewModel.filteredPhotos.collectAsStateWithLifecycle()
    val allPhotos by viewModel.allPhotos.collectAsStateWithLifecycle()
    val projects by viewModel.allProjects.collectAsStateWithLifecycle()
    val filter by viewModel.galleryFilter.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isGeneratingPdf by viewModel.isGeneratingPdf.collectAsStateWithLifecycle()

    var showFilters by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    val groupedByDate = remember(photos, settings.dateFormat) {
        photos.groupBy { formatDate(it.capturedAtMillis, settings.dateFormat) }
    }

    val hasActiveFilters = filter.modeFilter != null ||
        filter.projectIdFilter != null ||
        filter.dateFilter != GalleryDateFilter.ALL ||
        filter.gpsFilter != GalleryGpsFilter.ALL ||
        filter.locationQuery.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (selectionMode) {
                        Text("${selectedIds.size} Selected")
                    } else {
                        Column {
                            Text("Photo Gallery", fontWeight = FontWeight.Bold)
                            Text(
                                text = "${photos.size} of ${allPhotos.size} photos",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (selectionMode) {
                        IconButton(
                            onClick = {
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("gallery_cancel_selection")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                        }
                    }
                },
                actions = {
                    if (selectionMode) {
                        TextButton(
                            onClick = {
                                selectedIds = if (selectedIds.size == photos.size) emptySet()
                                else photos.map { it.id }.toSet()
                            }
                        ) {
                            Text(if (selectedIds.size == photos.size) "Clear" else "All")
                        }
                        IconButton(
                            enabled = selectedIds.isNotEmpty() && !isGeneratingPdf,
                            onClick = {
                                val chosen = photos.filter { it.id in selectedIds }
                                val linkedProject = chosen.mapNotNull { it.projectId }.distinct()
                                    .singleOrNull()?.let { pid -> projects.firstOrNull { it.id == pid } }
                                viewModel.generatePdfReport(
                                    photos = chosen,
                                    project = linkedProject,
                                    title = linkedProject?.name ?: "GPS Camera Pro Photo Report"
                                )
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("gallery_generate_pdf_action")
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Filled.PictureAsPdf,
                                    contentDescription = "Generate A4 PDF report",
                                    tint = CobaltAccent
                                )
                            }
                        }
                    } else {
                        if (photos.isNotEmpty()) {
                            IconButton(
                                onClick = { selectionMode = true },
                                modifier = Modifier.testTag("gallery_select_for_pdf_button")
                            ) {
                                Icon(
                                    Icons.Filled.PictureAsPdf,
                                    contentDescription = "Select photos for PDF report"
                                )
                            }
                        }
                        IconButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier.testTag("gallery_toggle_filters_button")
                        ) {
                            Icon(
                                Icons.Filled.FilterList,
                                contentDescription = "Filter photos",
                                tint = if (hasActiveFilters) CobaltAccent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("gallery_screen")
        ) {
            // Search Bar
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = { q -> viewModel.updateGalleryFilter { it.copy(searchQuery = q) } },
                placeholder = { Text("Search address, city, project, notes…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateGalleryFilter { it.copy(searchQuery = "") } }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("gallery_search_input")
            )

            // Expandable Multi-Axis Filter Panel (Mode, Project, Date, Location/GPS)
            if (showFilters) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Filters", style = MaterialTheme.typography.titleSmall)
                            if (hasActiveFilters) {
                                TextButton(onClick = { viewModel.resetGalleryFilters() }) {
                                    Text("Reset All")
                                }
                            }
                        }

                        // Mode filter
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = filter.modeFilter == null,
                                    onClick = { viewModel.updateGalleryFilter { it.copy(modeFilter = null) } },
                                    label = { Text("All Modes") }
                                )
                            }
                            items(CameraMode.entries) { mode ->
                                FilterChip(
                                    selected = filter.modeFilter == mode,
                                    onClick = { viewModel.updateGalleryFilter { it.copy(modeFilter = mode) } },
                                    label = { Text(mode.shortLabel) }
                                )
                            }
                        }

                        // Date & GPS status filter
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GalleryDateFilter.entries) { df ->
                                FilterChip(
                                    selected = filter.dateFilter == df,
                                    onClick = { viewModel.updateGalleryFilter { it.copy(dateFilter = df) } },
                                    label = { Text(df.label) }
                                )
                            }
                            items(GalleryGpsFilter.entries) { gf ->
                                FilterChip(
                                    selected = filter.gpsFilter == gf,
                                    onClick = { viewModel.updateGalleryFilter { it.copy(gpsFilter = gf) } },
                                    label = { Text(gf.label) }
                                )
                            }
                        }

                        // Project filter
                        if (projects.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = filter.projectIdFilter == null,
                                        onClick = { viewModel.updateGalleryFilter { it.copy(projectIdFilter = null) } },
                                        label = { Text("All Projects") }
                                    )
                                }
                                items(projects) { project ->
                                    FilterChip(
                                        selected = filter.projectIdFilter == project.id,
                                        onClick = { viewModel.updateGalleryFilter { it.copy(projectIdFilter = project.id) } },
                                        label = { Text(project.name) }
                                    )
                                }
                            }
                        }

                        // Location filter
                        OutlinedTextField(
                            value = filter.locationQuery,
                            onValueChange = { loc -> viewModel.updateGalleryFilter { it.copy(locationQuery = loc) } },
                            placeholder = { Text("Filter by city, village, state or PIN…") },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (photos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = if (allPhotos.isEmpty()) "No Captured Photos Yet" else "No Matching Photos",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (allPhotos.isEmpty()) {
                                "Capture your first HD GPS-stamped photo to see it organized by date, location, and project."
                            } else {
                                "Try clearing your search or filter selections."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (allPhotos.isEmpty()) {
                            Button(
                                onClick = onNavigateToCamera,
                                modifier = Modifier.testTag("gallery_empty_camera_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Camera")
                            }
                        } else {
                            Button(onClick = { viewModel.resetGalleryFilters() }) {
                                Text("Clear Filters")
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    groupedByDate.forEach { (dateHeader, dayPhotos) ->
                        item(
                            key = "header_$dateHeader",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dateHeader,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${dayPhotos.size} photo${if (dayPhotos.size == 1) "" else "s"}",
                                    style = TelemetryMonoSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(dayPhotos, key = { it.id }) { photo ->
                            val isSelected = photo.id in selectedIds
                            GalleryPhotoTile(
                                photo = photo,
                                timeText = formatTime(photo.capturedAtMillis, settings.timeFormat),
                                selectionMode = selectionMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSelected) selectedIds - photo.id else selectedIds + photo.id
                                    } else {
                                        onOpenPhotoDetail(photo.id)
                                    }
                                },
                                onLongClick = {
                                    selectionMode = true
                                    selectedIds = selectedIds + photo.id
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryPhotoTile(
    photo: PhotoEntity,
    timeText: String,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        border = if (isSelected) BorderStroke(2.5.dp, CobaltAccent) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("gallery_photo_tile_${photo.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val path = photo.primaryDisplayPath()
            if (path != null && File(path).exists()) {
                AsyncImage(
                    model = File(path),
                    contentDescription = photo.fullAddress ?: "Captured photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom gradient telemetry overlay
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xDD090B0E))
                        )
                    )
                    .padding(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (photo.hasVerifiedGps) Icons.Filled.GpsFixed else Icons.Filled.GpsOff,
                            contentDescription = null,
                            tint = if (photo.hasVerifiedGps) GpsLockedGreen else GpsLastKnownAmber,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = photo.cityOrDistrict ?: photo.localityOrVillage
                                ?: if (photo.hasVerifiedGps) "GPS Locked" else "No GPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = CameraMode.fromName(photo.cameraMode).shortLabel,
                            style = TelemetryMonoSmall,
                            color = CobaltAccent
                        )
                        Text(
                            text = timeText,
                            style = TelemetryMonoSmall,
                            color = CrispWhite.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Selection check indicator
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) CobaltAccent else Color(0xAA090B0E)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Selected",
                            tint = CrispWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
