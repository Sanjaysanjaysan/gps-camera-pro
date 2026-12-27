package com.example.camera

import android.content.Context
import android.util.Size
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.model.CameraLensPreference
import com.example.model.FlashPreference
import com.example.model.PhotoResolutionPreset
import java.io.File
import java.util.concurrent.TimeUnit

data class CameraHardwareInfo(
    val hasBackCamera: Boolean = true,
    val hasFrontCamera: Boolean = true,
    val hasFlashUnit: Boolean = false,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val currentZoomRatio: Float = 1f
)

/**
 * Genuine CameraX controller managing high-resolution photo capture, preview lifecycle,
 * tap-to-focus (AF/AE/AWB), pinch-to-zoom, flash modes, rear/front switching, and rotation.
 */
class CameraController(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lens: CameraLensPreference,
        flash: FlashPreference,
        resolutionPreset: PhotoResolutionPreset,
        onHardwareReady: (CameraHardwareInfo) -> Unit,
        onError: (String) -> Unit
    ) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
                val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)

                val targetSelector = when {
                    lens == CameraLensPreference.BACK && hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                    lens == CameraLensPreference.FRONT && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                    hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                    hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onError("No supported camera hardware found on this device.")
                        return@addListener
                    }
                }

                val resolutionSelector = buildResolutionSelector(resolutionPreset)
                val displayRotation = previewView.display?.rotation ?: Surface.ROTATION_0

                val preview = Preview.Builder()
                    .setTargetRotation(displayRotation)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setResolutionSelector(resolutionSelector)
                    .setFlashMode(flash.toCameraXFlash())
                    .setTargetRotation(displayRotation)
                    .build()

                provider.unbindAll()
                val boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    targetSelector,
                    preview,
                    capture
                )
                camera = boundCamera
                imageCapture = capture

                val zoom = boundCamera.cameraInfo.zoomState.value
                onHardwareReady(
                    CameraHardwareInfo(
                        hasBackCamera = hasBack,
                        hasFrontCamera = hasFront,
                        hasFlashUnit = boundCamera.cameraInfo.hasFlashUnit(),
                        minZoomRatio = zoom?.minZoomRatio ?: 1f,
                        maxZoomRatio = zoom?.maxZoomRatio ?: 1f,
                        currentZoomRatio = zoom?.zoomRatio ?: 1f
                    )
                )
            } catch (e: Exception) {
                onError("Camera initialization failed: ${e.localizedMessage ?: "Hardware busy or unavailable"}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateFlashMode(flash: FlashPreference) {
        imageCapture?.flashMode = flash.toCameraXFlash()
    }

    fun updateTargetRotation(rotation: Int) {
        imageCapture?.targetRotation = rotation
    }

    fun setZoomRatio(targetRatio: Float): Float {
        val cam = camera ?: return 1f
        val zoomState = cam.cameraInfo.zoomState.value ?: return 1f
        val clamped = targetRatio.coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
        cam.cameraControl.setZoomRatio(clamped)
        return clamped
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhoto(
        outputFile: File,
        onSaved: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        val capture = imageCapture
        if (capture == null) {
            onError("Camera is not ready yet. Please wait a moment and try again.")
            return
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    onSaved(outputFile)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError("Photo capture failed: ${exception.localizedMessage ?: "Camera error"}")
                }
            }
        )
    }

    fun release() {
        cameraProvider?.unbindAll()
        camera = null
        imageCapture = null
    }

    private fun buildResolutionSelector(preset: PhotoResolutionPreset): ResolutionSelector {
        val strategy = if (preset.targetWidth != null && preset.targetHeight != null) {
            ResolutionStrategy(
                Size(preset.targetWidth, preset.targetHeight),
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
            )
        } else {
            ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
        }
        return ResolutionSelector.Builder()
            .setResolutionStrategy(strategy)
            .build()
    }

    private fun FlashPreference.toCameraXFlash(): Int = when (this) {
        FlashPreference.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashPreference.ON -> ImageCapture.FLASH_MODE_ON
        FlashPreference.OFF -> ImageCapture.FLASH_MODE_OFF
    }
}
