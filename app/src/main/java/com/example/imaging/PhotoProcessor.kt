package com.example.imaging

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.data.local.PhotoEntity
import com.example.model.AppSettings
import com.example.model.CaptureFieldMetadata
import com.example.model.GpsLocationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class CaptureProcessResult {
    data class Success(val photo: PhotoEntity) : CaptureProcessResult()
    data class Error(val message: String, val isStorageFull: Boolean = false) : CaptureProcessResult()
}

class PhotoProcessor(private val context: Context) {

    private val photosDir: File
        get() = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }

    private val logosDir: File
        get() = File(context.filesDir, "logos").apply { if (!exists()) mkdirs() }

    fun createTempCaptureFile(): File {
        val tempDir = File(context.cacheDir, "captures").apply { if (!exists()) mkdirs() }
        return File(tempDir, "raw_${System.currentTimeMillis()}.jpg")
    }

    fun hasSufficientStorage(minBytes: Long = 20L * 1024L * 1024L): Boolean {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes >= minBytes
        }.getOrDefault(true)
    }

    /**
     * Copies a user-picked logo URI into private app storage so it persists without storage permissions.
     */
    suspend fun importCustomLogo(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(logosDir, "custom_logo_${System.currentTimeMillis()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return@withContext null
                FileOutputStream(target).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bmp.recycle()
            }
            target.absolutePath
        }.getOrNull()
    }

    /**
     * Processes a newly captured full-resolution JPEG on background dispatchers:
     * 1. Verifies sufficient storage.
     * 2. Preserves untouched original image + EXIF & GPS tags.
     * 3. Decodes full-resolution bitmap honoring EXIF orientation without cropping/distortion.
     * 4. Renders watermark onto a separate bitmap and encodes at high quality (96%).
     * 5. Publishes to MediaStore Gallery when enabled.
     */
    suspend fun processCapturedFile(
        tempRawFile: File,
        location: GpsLocationState,
        metadata: CaptureFieldMetadata,
        settings: AppSettings,
        capturedAtMillis: Long = System.currentTimeMillis()
    ): CaptureProcessResult = withContext(Dispatchers.Default) {
        if (!hasSufficientStorage()) {
            tempRawFile.delete()
            return@withContext CaptureProcessResult.Error(
                message = "Insufficient device storage to save high-resolution photos. Free up space and retry.",
                isStorageFull = true
            )
        }

        if (!tempRawFile.exists() || tempRawFile.length() <= 0L) {
            return@withContext CaptureProcessResult.Error("Captured image file is empty or missing.")
        }

        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(capturedAtMillis))
        val saveOriginal = settings.saveOriginalPhotos
        val saveStamped = settings.saveStampedPhotos || !saveOriginal

        var originalFile: File? = null
        var stampedFile: File? = null
        var originalMediaUri: String? = null
        var stampedMediaUri: String? = null

        try {
            // 1. Preserve original file losslessly if enabled
            if (saveOriginal) {
                val destOriginal = File(photosDir, "GPSPro_ORIG_$fileStamp.jpg")
                tempRawFile.copyTo(destOriginal, overwrite = true)
                writeGpsExifTags(destOriginal, location, capturedAtMillis)
                originalFile = destOriginal
                originalMediaUri = exportFileToMediaStore(
                    sourceFile = destOriginal,
                    displayName = "GPSPro_ORIG_$fileStamp.jpg",
                    subFolder = "GPS Camera Pro/Originals"
                )?.toString()
            }

            // 2. Decode bitmap respecting EXIF orientation without distorting resolution
            val decoded = decodeOrientedBitmap(tempRawFile)
                ?: return@withContext CaptureProcessResult.Error("Failed to decode captured image.")

            val widthPx = decoded.width
            val heightPx = decoded.height

            // 3. Render stamped image into a separate output file
            if (saveStamped) {
                val stampedBitmap = WatermarkRenderer.renderStampedBitmap(
                    source = decoded,
                    input = WatermarkRenderer.StampInput(
                        location = location,
                        metadata = metadata,
                        settings = settings,
                        capturedAtMillis = capturedAtMillis
                    )
                )
                val destStamped = File(photosDir, "GPSPro_STAMP_$fileStamp.jpg")
                withContext(Dispatchers.IO) {
                    FileOutputStream(destStamped).use { out ->
                        stampedBitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
                    }
                }
                stampedBitmap.recycle()

                // Copy non-orientation EXIF tags from original + GPS coordinates
                copyExifMetadata(tempRawFile, destStamped, location, capturedAtMillis)
                stampedFile = destStamped
                stampedMediaUri = exportFileToMediaStore(
                    sourceFile = destStamped,
                    displayName = "GPSPro_STAMP_$fileStamp.jpg",
                    subFolder = "GPS Camera Pro/Stamped"
                )?.toString()
            }

            decoded.recycle()

            val totalBytes = (originalFile?.length() ?: 0L) + (stampedFile?.length() ?: 0L)

            val entity = PhotoEntity(
                originalFilePath = originalFile?.absolutePath,
                stampedFilePath = stampedFile?.absolutePath,
                originalMediaStoreUri = originalMediaUri,
                stampedMediaStoreUri = stampedMediaUri,
                capturedAtMillis = capturedAtMillis,
                cameraMode = metadata.cameraMode.name,
                watermarkTemplate = settings.watermarkConfig.template.name,
                projectId = metadata.projectId,
                projectName = metadata.projectName,
                siteName = metadata.siteName,
                companyName = metadata.companyName.ifBlank { settings.watermarkConfig.companyName },
                customTitle = metadata.customTitle.ifBlank { settings.watermarkConfig.customTitle },
                inspectionCategory = metadata.inspectionCategory,
                cropName = metadata.cropName,
                villageName = metadata.villageName,
                notes = metadata.notes,
                photoNumber = metadata.photoNumber,
                hasVerifiedGps = location.hasValidCoordinates,
                isFreshFix = location.isFreshFix,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracyMeters,
                locationTimestampMillis = location.locationTimestampMillis,
                fullAddress = location.fullAddress,
                streetAddress = location.streetAddress,
                localityOrVillage = location.localityOrVillage,
                cityOrDistrict = location.cityOrDistrict,
                state = location.state,
                country = location.country,
                postalCode = location.postalCode,
                widthPx = widthPx,
                heightPx = heightPx,
                fileSizeBytes = totalBytes
            )
            CaptureProcessResult.Success(entity)
        } catch (oom: OutOfMemoryError) {
            CaptureProcessResult.Error("Out of memory while processing high-resolution image. Try a lower resolution preset.")
        } catch (io: IOException) {
            CaptureProcessResult.Error("Storage error while saving photo: ${io.localizedMessage}")
        } catch (e: Exception) {
            CaptureProcessResult.Error("Image processing failed: ${e.localizedMessage ?: "Unknown error"}")
        } finally {
            runCatching { tempRawFile.delete() }
        }
    }

    /**
     * Exports a managed local JPEG file to Android's public MediaStore Pictures gallery.
     */
    suspend fun exportFileToMediaStore(
        sourceFile: File,
        displayName: String,
        subFolder: String = "GPS Camera Pro"
    ): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$subFolder"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val itemUri = resolver.insert(collection, values) ?: return@withContext null
            resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            }
            itemUri
        }.getOrNull()
    }

    private fun decodeOrientedBitmap(file: File): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val exif = runCatching { ExifInterface(file.absolutePath) }.getOrNull() ?: return raw
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return raw
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated != raw) raw.recycle()
        return rotated
    }

    private fun writeGpsExifTags(file: File, location: GpsLocationState, capturedAtMillis: Long) {
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            val dateFormat = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateFormat.format(Date(capturedAtMillis)))
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "GPS Camera Pro")
            if (location.hasValidCoordinates && location.latitude != null && location.longitude != null) {
                val androidLoc = Location("gps_camera_pro").apply {
                    latitude = location.latitude
                    longitude = location.longitude
                    location.altitudeMeters?.let { altitude = it }
                    time = location.locationTimestampMillis ?: capturedAtMillis
                }
                exif.setGpsInfo(androidLoc)
            }
            exif.saveAttributes()
        }
    }

    private fun copyExifMetadata(
        source: File,
        target: File,
        location: GpsLocationState,
        capturedAtMillis: Long
    ) {
        runCatching {
            val srcExif = ExifInterface(source.absolutePath)
            val dstExif = ExifInterface(target.absolutePath)
            val tagsToPreserve = listOf(
                ExifInterface.TAG_MAKE,
                ExifInterface.TAG_MODEL,
                ExifInterface.TAG_APERTURE_VALUE,
                ExifInterface.TAG_EXPOSURE_TIME,
                ExifInterface.TAG_FOCAL_LENGTH,
                ExifInterface.TAG_ISO_SPEED_RATINGS,
                ExifInterface.TAG_FLASH,
                ExifInterface.TAG_WHITE_BALANCE,
                ExifInterface.TAG_DATETIME_ORIGINAL
            )
            tagsToPreserve.forEach { tag ->
                srcExif.getAttribute(tag)?.let { dstExif.setAttribute(tag, it) }
            }
            dstExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            dstExif.setAttribute(ExifInterface.TAG_SOFTWARE, "GPS Camera Pro")
            if (location.hasValidCoordinates && location.latitude != null && location.longitude != null) {
                val androidLoc = Location("gps_camera_pro").apply {
                    latitude = location.latitude
                    longitude = location.longitude
                    location.altitudeMeters?.let { altitude = it }
                    time = location.locationTimestampMillis ?: capturedAtMillis
                }
                dstExif.setGpsInfo(androidLoc)
            }
            dstExif.saveAttributes()
        }
    }
}
