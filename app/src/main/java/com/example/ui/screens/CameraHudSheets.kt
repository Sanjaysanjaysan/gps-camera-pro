package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.model.AppSettings
import com.example.model.CameraMode
import com.example.model.CaptureFieldMetadata
import com.example.model.GpsLocationState
import com.example.model.GpsSignalStatus
import com.example.model.formatDateTime
import com.example.ui.theme.GpsErrorRed
import com.example.ui.theme.GpsLastKnownAmber
import com.example.ui.theme.GpsLockedGreen
import com.example.ui.theme.TelemetryMonoStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GpsTelemetryBottomSheet(
    locationState: GpsLocationState,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenGoogleMaps: (Double, Double) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live GPS Location Telemetry",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val statusColor = when (locationState.status) {
                    GpsSignalStatus.LOCKED -> GpsLockedGreen
                    GpsSignalStatus.LAST_KNOWN -> GpsLastKnownAmber
                    GpsSignalStatus.ACQUIRING -> MaterialTheme.colorScheme.primary
                    else -> GpsErrorRed
                }
                Text(
                    text = when (locationState.status) {
                        GpsSignalStatus.LOCKED -> "FRESH FIX"
                        GpsSignalStatus.LAST_KNOWN -> "LAST KNOWN"
                        GpsSignalStatus.ACQUIRING -> "ACQUIRING"
                        GpsSignalStatus.DISABLED -> "GPS OFF"
                        GpsSignalStatus.PERMISSION_DENIED -> "DENIED"
                        GpsSignalStatus.UNAVAILABLE -> "UNAVAILABLE"
                    },
                    style = TelemetryMonoStyle,
                    color = statusColor
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryRow("Latitude", locationState.formattedLatitude(), mono = true)
                    TelemetryRow("Longitude", locationState.formattedLongitude(), mono = true)
                    TelemetryRow(
                        "Accuracy",
                        settings.distanceUnit.formatAccuracy(locationState.accuracyMeters),
                        mono = true
                    )
                    TelemetryRow(
                        "Fix Time",
                        locationState.locationTimestampMillis?.let {
                            formatDateTime(it, settings.dateFormat, settings.timeFormat)
                        } ?: "Unavailable",
                        mono = true
                    )
                    TelemetryRow("Full Address", locationState.fullAddress ?: "Location address unavailable")
                    locationState.localityOrVillage?.let { TelemetryRow("Village / Locality", it) }
                    locationState.cityOrDistrict?.let { TelemetryRow("City / District", it) }
                    locationState.state?.let { TelemetryRow("State", it) }
                    locationState.country?.let { TelemetryRow("Country", it) }
                    locationState.postalCode?.let { TelemetryRow("PIN / Postal Code", it, mono = true) }

                    val mapsUrl = locationState.googleMapsUrl()
                    if (mapsUrl != null && locationState.latitude != null && locationState.longitude != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenGoogleMaps(locationState.latitude, locationState.longitude)
                                }
                                .padding(vertical = 4.dp)
                                .testTag("gps_sheet_maps_url")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = mapsUrl,
                                style = TelemetryMonoStyle,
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
                    }
                }
            }

            locationState.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = GpsErrorRed
                )
            }
            locationState.geocoderStatusMessage?.let { geoMsg ->
                Text(
                    text = geoMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = GpsLastKnownAmber
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRefresh,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gps_sheet_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh GPS")
                }

                if (locationState.status == GpsSignalStatus.DISABLED) {
                    OutlinedButton(
                        onClick = onOpenLocationSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gps_sheet_enable_gps_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enable GPS")
                    }
                } else if (locationState.status == GpsSignalStatus.PERMISSION_DENIED) {
                    OutlinedButton(
                        onClick = onRequestLocationPermission,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gps_sheet_grant_permission_button")
                    ) {
                        Text("Grant Access")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(126.dp)
        )
        Text(
            text = value,
            style = if (mono) TelemetryMonoStyle else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldMetadataBottomSheet(
    metadata: CaptureFieldMetadata,
    projects: List<ProjectEntity>,
    onDismiss: () -> Unit,
    onSelectProject: (ProjectEntity?) -> Unit,
    onUpdateMetadata: ((CaptureFieldMetadata) -> CaptureFieldMetadata) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${metadata.cameraMode.displayName} Mode Details",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (projects.isNotEmpty()) {
                Text(
                    text = "Attach to Project",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = metadata.projectId == null,
                            onClick = { onSelectProject(null) },
                            label = { Text("No Project") }
                        )
                    }
                    items(projects) { proj ->
                        FilterChip(
                            selected = metadata.projectId == proj.id,
                            onClick = { onSelectProject(proj) },
                            label = { Text(proj.name) }
                        )
                    }
                }
            }

            if (metadata.cameraMode != CameraMode.PERSONAL) {
                OutlinedTextField(
                    value = metadata.projectName,
                    onValueChange = { v -> onUpdateMetadata { it.copy(projectName = v) } },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val siteLabel = when (metadata.cameraMode) {
                CameraMode.AGRICULTURE -> "Farm or Field Name"
                CameraMode.CONSTRUCTION -> "Building or Site Location"
                else -> "Site / Location Name"
            }
            OutlinedTextField(
                value = metadata.siteName,
                onValueChange = { v -> onUpdateMetadata { it.copy(siteName = v) } },
                label = { Text(siteLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (metadata.cameraMode == CameraMode.CONSTRUCTION) {
                OutlinedTextField(
                    value = metadata.inspectionCategory,
                    onValueChange = { v -> onUpdateMetadata { it.copy(inspectionCategory = v) } },
                    label = { Text("Inspection Category (e.g., Foundation, Electrical)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (metadata.cameraMode == CameraMode.AGRICULTURE) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = metadata.villageName,
                        onValueChange = { v -> onUpdateMetadata { it.copy(villageName = v) } },
                        label = { Text("Village") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = metadata.cropName,
                        onValueChange = { v -> onUpdateMetadata { it.copy(cropName = v) } },
                        label = { Text("Crop Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val notesLabel = when (metadata.cameraMode) {
                CameraMode.CONSTRUCTION -> "Work Progress Notes"
                CameraMode.AGRICULTURE -> "Field Survey Notes"
                CameraMode.FIELD_WORK -> "Inspection Notes"
                CameraMode.PERSONAL -> "Photo Caption / Notes"
            }
            OutlinedTextField(
                value = metadata.notes,
                onValueChange = { v -> onUpdateMetadata { it.copy(notes = v) } },
                label = { Text(notesLabel) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            if (metadata.cameraMode != CameraMode.PERSONAL) {
                OutlinedTextField(
                    value = metadata.photoNumber.toString(),
                    onValueChange = { v ->
                        val parsed = v.filter { it.isDigit() }.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            onUpdateMetadata { it.copy(photoNumber = parsed) }
                        }
                    },
                    label = { Text("Photo Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("field_metadata_done_button")
            ) {
                Text("Apply to Camera Stamp")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
