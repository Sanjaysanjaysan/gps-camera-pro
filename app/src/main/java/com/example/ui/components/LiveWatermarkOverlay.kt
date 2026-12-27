package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import com.example.imaging.WatermarkRenderer
import com.example.model.AppSettings
import com.example.model.CaptureFieldMetadata
import com.example.model.GpsLocationState
import kotlinx.coroutines.delay

/**
 * Renders the exact native WatermarkRenderer output directly onto a transparent Compose Canvas
 * so both the live CameraX viewfinder and the Stamp Customization Studio preview match the final
 * stamped image pixel-for-pixel in layout, styling, wrapping, and corner alignment.
 */
@Composable
fun LiveWatermarkOverlay(
    location: GpsLocationState,
    metadata: CaptureFieldMetadata,
    settings: AppSettings,
    modifier: Modifier = Modifier,
    tickEverySecond: Boolean = true
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(tickEverySecond) {
        if (tickEverySecond) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        WatermarkRenderer.drawWatermarkOnCanvas(
            canvas = drawContext.canvas.nativeCanvas,
            imageWidth = size.width,
            imageHeight = size.height,
            input = WatermarkRenderer.StampInput(
                location = location,
                metadata = metadata,
                settings = settings,
                capturedAtMillis = nowMillis
            )
        )
    }
}
