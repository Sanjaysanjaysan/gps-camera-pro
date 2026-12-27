package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.WatermarkPosition
import com.example.model.WatermarkTemplate
import com.example.model.WatermarkTheme
import com.example.ui.components.LiveWatermarkOverlay
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TelemetryMonoSmall
import com.example.viewmodel.MainViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampCustomizationScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val fieldMetadata by viewModel.fieldMetadata.collectAsStateWithLifecycle()
    val config = settings.watermarkConfig

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomLogo(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stamp Customization", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("stamp_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("stamp_customization_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Interactive Preview Canvas
            Text(
                text = "Live Watermark Preview",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_onboarding_camera),
                        contentDescription = "Watermark preview backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    LiveWatermarkOverlay(
                        location = locationState,
                        metadata = fieldMetadata,
                        settings = settings,
                        tickEverySecond = true
                    )
                }
            }

            // 6 Watermark Templates Selector
            Text(
                text = "Watermark Template (${WatermarkTemplate.entries.size} Styles)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(WatermarkTemplate.entries) { template ->
                    val selected = config.template == template
                    Surface(
                        onClick = { viewModel.updateWatermarkConfig { it.copy(template = template) } },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) CobaltAccent else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .width(210.dp)
                            .testTag("stamp_template_${template.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = template.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = template.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // Corner Position & Stamp Theme
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Corner Position", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WatermarkPosition.entries.take(2).forEach { pos ->
                            FilterChip(
                                selected = config.position == pos,
                                onClick = { viewModel.updateWatermarkConfig { it.copy(position = pos) } },
                                label = { Text(pos.displayName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WatermarkPosition.entries.drop(2).forEach { pos ->
                            FilterChip(
                                selected = config.position == pos,
                                onClick = { viewModel.updateWatermarkConfig { it.copy(position = pos) } },
                                label = { Text(pos.displayName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Watermark Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WatermarkTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = config.theme == theme,
                                onClick = { viewModel.updateWatermarkConfig { it.copy(theme = theme) } },
                                label = { Text(theme.displayName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Typography & Transparency Sliders
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SliderRow(
                        label = "Font Size",
                        valueLabel = "${(config.fontScale * 100).roundToInt()}%",
                        value = config.fontScale,
                        range = 0.75f..1.4f,
                        onValueChange = { v -> viewModel.updateWatermarkConfig { it.copy(fontScale = v) } }
                    )
                    SliderRow(
                        label = "Overall Opacity",
                        valueLabel = "${(config.opacity * 100).roundToInt()}%",
                        value = config.opacity,
                        range = 0.35f..1.0f,
                        onValueChange = { v -> viewModel.updateWatermarkConfig { it.copy(opacity = v) } }
                    )
                    SliderRow(
                        label = "Background Density",
                        valueLabel = "${(config.backgroundAlpha * 100).roundToInt()}%",
                        value = config.backgroundAlpha,
                        range = 0.15f..0.95f,
                        onValueChange = { v -> viewModel.updateWatermarkConfig { it.copy(backgroundAlpha = v) } }
                    )
                }
            }

            // Stamp Content Toggles
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Visible Stamp Elements", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    ToggleOptionRow(
                        title = "Location Information Card",
                        subtitle = "Displays GPS status emblem & coordinate summary badge",
                        checked = config.showMapCard,
                        onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showMapCard = c) } }
                    )
                    ToggleOptionRow(
                        title = "Google Maps QR Code",
                        subtitle = "Embeds a scannable QR code linking to exact coordinates",
                        checked = config.showQrCode,
                        onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showQrCode = c) } }
                    )
                    ToggleOptionRow(
                        title = "Google Maps URL Text",
                        subtitle = "Prints https://maps.google.com/?q=lat,lng on the stamp",
                        checked = config.showMapsLink,
                        onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showMapsLink = c) } }
                    )
                    ToggleOptionRow(
                        title = "GPS Accuracy Indicator",
                        subtitle = "Shows accuracy radius in metres or kilometres",
                        checked = config.showAccuracy,
                        onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showAccuracy = c) } }
                    )
                    ToggleOptionRow(
                        title = "Reverse-Geocoded Address",
                        subtitle = "Shows street, locality, city, state, country & PIN",
                        checked = config.showAddress,
                        onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showAddress = c) } }
                    )
                    ToggleOptionRow(
                        title = "Capture Date & Time",
                        subtitle = "Stamps formatted capture timestamp",
                        checked = config.showDateTime,
                        onCheckedChange = { c -> viewModel.updateWatermarkConfig { it.copy(showDateTime = c) } }
                    )
                }
            }

            // Custom Branding: Title, Company Name, Custom Logo
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Custom Branding", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = config.customTitle,
                        onValueChange = { v -> viewModel.updateWatermarkConfig { it.copy(customTitle = v) } },
                        label = { Text("Stamp Header Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.companyName,
                        onValueChange = { v -> viewModel.updateWatermarkConfig { it.copy(companyName = v) } },
                        label = { Text("Company / Organization Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                logoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stamp_pick_logo_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (config.customLogoPath != null) "Change Logo" else "Add Custom Logo")
                        }
                        if (config.customLogoPath != null) {
                            OutlinedButton(
                                onClick = { viewModel.removeCustomLogo() },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove logo")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(text = valueLabel, style = TelemetryMonoSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun ToggleOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
