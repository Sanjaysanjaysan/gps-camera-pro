package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.CameraLensPreference
import com.example.model.DateFormatOption
import com.example.model.DistanceUnit
import com.example.model.FlashPreference
import com.example.model.PhotoResolutionPreset
import com.example.model.TimeFormatOption
import com.example.model.WatermarkTemplate
import com.example.ui.theme.TelemetryMonoSmall
import com.example.util.ShareUtils
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onOpenStampCustomization: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshStorageStats()
    }

    var activeDialog by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("settings_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Camera Preferences
            SettingsSectionCard(title = "Camera & Capture") {
                SettingValueRow(
                    title = "Default Camera",
                    value = settings.defaultCamera.displayName,
                    onClick = { activeDialog = "camera" },
                    tag = "setting_default_camera"
                )
                HorizontalDivider()
                SettingValueRow(
                    title = "Photo Resolution",
                    value = settings.photoResolution.displayName,
                    onClick = { activeDialog = "resolution" },
                    tag = "setting_photo_resolution"
                )
                HorizontalDivider()
                SettingValueRow(
                    title = "Flash Preference",
                    value = settings.flashPreference.displayName,
                    onClick = { activeDialog = "flash" },
                    tag = "setting_flash_pref"
                )
            }

            // GPS Stamp & Formatting
            SettingsSectionCard(title = "GPS Stamp & Telemetry") {
                SettingValueRow(
                    title = "Default Stamp Template",
                    value = settings.watermarkConfig.template.displayName,
                    onClick = { activeDialog = "template" },
                    tag = "setting_stamp_template"
                )
                HorizontalDivider()
                SettingNavRow(
                    icon = Icons.Filled.Tune,
                    title = "Watermark Customization Studio",
                    subtitle = "Position, fonts, opacity, QR code, custom logo",
                    onClick = onOpenStampCustomization,
                    tag = "setting_open_stamp_studio"
                )
                HorizontalDivider()
                SettingValueRow(
                    title = "Date Format",
                    value = settings.dateFormat.displayName,
                    onClick = { activeDialog = "date_format" },
                    tag = "setting_date_format"
                )
                HorizontalDivider()
                SettingValueRow(
                    title = "Time Format",
                    value = settings.timeFormat.displayName,
                    onClick = { activeDialog = "time_format" },
                    tag = "setting_time_format"
                )
                HorizontalDivider()
                SettingValueRow(
                    title = "Distance & Accuracy Unit",
                    value = settings.distanceUnit.displayName,
                    onClick = { activeDialog = "distance_unit" },
                    tag = "setting_distance_unit"
                )
                HorizontalDivider()
                SettingSwitchRow(
                    title = "GPS Accuracy Display",
                    subtitle = "Include ± accuracy radius in stamps and telemetry",
                    checked = settings.watermarkConfig.showAccuracy,
                    onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showAccuracy = c) } }
                )
                HorizontalDivider()
                SettingSwitchRow(
                    title = "Location Info Card Visibility",
                    subtitle = "Show professional coordinate badge on supported templates",
                    checked = settings.watermarkConfig.showMapCard,
                    onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showMapCard = c) } }
                )
            }

            // Output Files & Storage Management
            SettingsSectionCard(title = "Photo Output & Storage") {
                SettingSwitchRow(
                    title = "Save Original Photos",
                    subtitle = "Keep untouched full-resolution original with EXIF & GPS tags",
                    checked = settings.saveOriginalPhotos,
                    onCheckedChange = { viewModel.setSaveOriginalPhotos(it) }
                )
                HorizontalDivider()
                SettingSwitchRow(
                    title = "Save Stamped Photos",
                    subtitle = "Render watermark into a separate high-quality output image",
                    checked = settings.saveStampedPhotos,
                    onCheckedChange = { viewModel.setSaveStampedPhotos(it) }
                )
                HorizontalDivider()
                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Local Storage Usage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Managed Photos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ShareUtils.formatBytes(storageStats.photosBytes), style = TelemetryMonoSmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Generated PDF Reports", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ShareUtils.formatBytes(storageStats.reportsBytes), style = TelemetryMonoSmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Available Device Space", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ShareUtils.formatBytes(storageStats.availableDeviceBytes), style = TelemetryMonoSmall)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearPdfReportsCache() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("setting_clear_reports_button")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Cached PDF Reports")
                    }
                }
            }

            // Appearance & Legal
            SettingsSectionCard(title = "Appearance & Information") {
                SettingSwitchRow(
                    title = "Dark Camera Theme",
                    subtitle = "Obsidian charcoal interface optimized for field readability",
                    checked = settings.darkTheme,
                    onCheckedChange = { viewModel.setDarkTheme(it) }
                )
                HorizontalDivider()
                SettingNavRow(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Privacy & Security Policy",
                    subtitle = "Local storage, foreground-only GPS, zero tracking",
                    onClick = onOpenPrivacyPolicy,
                    tag = "setting_open_privacy"
                )
                HorizontalDivider()
                SettingNavRow(
                    icon = Icons.Filled.Info,
                    title = "About GPS Camera Pro",
                    subtitle = "Version 1.0.0 • Native CameraX & GNSS Telemetry",
                    onClick = onOpenAbout,
                    tag = "setting_open_about"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Selection Dialogs
    when (activeDialog) {
        "camera" -> SingleChoiceDialog(
            title = "Default Camera",
            options = CameraLensPreference.entries.map { it to it.displayName },
            selected = settings.defaultCamera,
            onSelect = { viewModel.setDefaultCamera(it); activeDialog = null },
            onDismiss = { activeDialog = null }
        )
        "resolution" -> SingleChoiceDialog(
            title = "Photo Resolution",
            options = PhotoResolutionPreset.entries.map { it to it.displayName },
            selected = settings.photoResolution,
            onSelect = { viewModel.setPhotoResolution(it); activeDialog = null },
            onDismiss = { activeDialog = null }
        )
        "flash" -> SingleChoiceDialog(
            title = "Flash Preference",
            options = FlashPreference.entries.map { it to it.displayName },
            selected = settings.flashPreference,
            onSelect = { viewModel.setFlashPreference(it); activeDialog = null },
            onDismiss = { activeDialog = null }
        )
        "template" -> SingleChoiceDialog(
            title = "Default GPS Stamp Template",
            options = WatermarkTemplate.entries.map { it to it.displayName },
            selected = settings.watermarkConfig.template,
            onSelect = { t -> viewModel.updateWatermarkConfig { it.copy(template = t) }; activeDialog = null },
            onDismiss = { activeDialog = null }
        )
        "date_format" -> SingleChoiceDialog(
            title = "Date Format",
            options = DateFormatOption.entries.map { it to it.displayName },
            selected = settings.dateFormat,
            onSelect = { viewModel.setDateFormat(it); activeDialog = null },
            onDismiss = { activeDialog = null }
        )
        "time_format" -> SingleChoiceDialog(
            title = "Time Format",
            options = TimeFormatOption.entries.map { it to it.displayName },
            selected = settings.timeFormat,
            onSelect = { viewModel.setTimeFormat(it); activeDialog = null },
            onDismiss = { activeDialog = null }
        )
        "distance_unit" -> SingleChoiceDialog(
            title = "Distance & Accuracy Unit",
            options = DistanceUnit.entries.map { it to it.displayName },
            selected = settings.distanceUnit,
            onSelect = { viewModel.setDistanceUnit(it); activeDialog = null },
            onDismiss = { activeDialog = null }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(text = value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
