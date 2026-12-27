package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GpsCameraDatabase
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.imaging.CaptureProcessResult
import com.example.imaging.PdfReportGenerator
import com.example.imaging.PdfReportResult
import com.example.imaging.PhotoProcessor
import com.example.imaging.WatermarkRenderer
import com.example.model.AppSettings
import com.example.model.CameraMode
import com.example.model.CaptureFieldMetadata
import com.example.model.GpsLocationState
import com.example.model.GpsSignalStatus
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import com.example.model.WatermarkTemplate
import com.example.model.WatermarkTheme
import com.example.util.ShareUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GpsCameraProTest {

    @Test
    fun `app name matches GPS Camera Pro`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("GPS Camera Pro", context.getString(R.string.app_name))
    }

    @Test
    fun `watermark renderer renders all six templates and four positions preserving resolution`() {
        val source = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.DKGRAY)
        }
        val location = GpsLocationState(
            status = GpsSignalStatus.LOCKED,
            latitude = 28.613939,
            longitude = 77.209021,
            accuracyMeters = 4.2f,
            locationTimestampMillis = 1733120000000L,
            isFreshFix = true,
            fullAddress = "Connaught Place, New Delhi, Delhi 110001, India",
            localityOrVillage = "Connaught Place",
            cityOrDistrict = "New Delhi",
            state = "Delhi",
            country = "India",
            postalCode = "110001"
        )
        val metadata = CaptureFieldMetadata(
            cameraMode = CameraMode.CONSTRUCTION,
            projectName = "Metro Line Phase 4",
            siteName = "Pier 12 Foundation",
            inspectionCategory = "Structural",
            notes = "Rebar spacing verified",
            photoNumber = 7
        )

        WatermarkTemplate.entries.forEachIndexed { idx, template ->
            val pos = WatermarkPosition.entries[idx % WatermarkPosition.entries.size]
            val theme = if (idx % 2 == 0) WatermarkTheme.DARK else WatermarkTheme.LIGHT
            val settings = AppSettings(
                watermarkConfig = WatermarkConfig(
                    template = template,
                    position = pos,
                    theme = theme,
                    showMapCard = true,
                    showQrCode = idx % 2 == 0,
                    showMapsLink = true
                )
            )
            val stamped = WatermarkRenderer.renderStampedBitmap(
                source = source,
                input = WatermarkRenderer.StampInput(
                    location = location,
                    metadata = metadata,
                    settings = settings,
                    capturedAtMillis = 1733120000000L
                )
            )
            assertEquals(1200, stamped.width)
            assertEquals(900, stamped.height)
            stamped.recycle()
        }
        source.recycle()
    }

    @Test
    fun `watermark renderer handles unavailable gps cleanly without crashing`() {
        val source = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        val unavailableLoc = GpsLocationState(status = GpsSignalStatus.UNAVAILABLE)
        val stamped = WatermarkRenderer.renderStampedBitmap(
            source = source,
            input = WatermarkRenderer.StampInput(
                location = unavailableLoc,
                metadata = CaptureFieldMetadata(),
                settings = AppSettings(),
                capturedAtMillis = System.currentTimeMillis()
            )
        )
        assertEquals(800, stamped.width)
        assertEquals(600, stamped.height)
        stamped.recycle()
        source.recycle()
    }

    @Test
    fun `qr bitmap generator produces valid square bitmap for maps url`() {
        val url = ShareUtils.googleMapsUrl(37.422094, -122.083922)
        assertEquals("https://maps.google.com/?q=37.422094,-122.083922", url)
        val qr = WatermarkRenderer.generateQrBitmap(url, 128)
        assertNotNull(qr)
        assertEquals(128, qr?.width)
        assertEquals(128, qr?.height)
        qr?.recycle()
    }

    @Test
    fun `photo processor saves separate original and stamped high-resolution files`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ShadowStatFs.registerStats(context.filesDir.absolutePath, 100_000, 80_000, 80_000)
        val processor = PhotoProcessor(context)
        val rawFile = processor.createTempCaptureFile()
        val bmp = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLUE)
        }
        FileOutputStream(rawFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        bmp.recycle()

        val result = processor.processCapturedFile(
            tempRawFile = rawFile,
            location = GpsLocationState(
                status = GpsSignalStatus.LOCKED,
                latitude = 19.076090,
                longitude = 72.877426,
                accuracyMeters = 6.5f,
                isFreshFix = true,
                cityOrDistrict = "Mumbai",
                state = "Maharashtra",
                country = "India"
            ),
            metadata = CaptureFieldMetadata(cameraMode = CameraMode.FIELD_WORK, projectName = "Survey A"),
            settings = AppSettings(saveOriginalPhotos = true, saveStampedPhotos = true)
        )

        assertTrue("Expected Success but got: $result", result is CaptureProcessResult.Success)
        val photo = (result as CaptureProcessResult.Success).photo
        assertNotNull(photo.originalFilePath)
        assertNotNull(photo.stampedFilePath)
        assertTrue(File(photo.originalFilePath!!).exists())
        assertTrue(File(photo.stampedFilePath!!).exists())
        assertEquals(640, photo.widthPx)
        assertEquals(480, photo.heightPx)
        assertTrue(photo.hasVerifiedGps)
    }

    @Test
    fun `pdf report generator rejects empty photo list cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val generator = PdfReportGenerator(context)
        val result = generator.generateReport(
            photos = emptyList(),
            project = null,
            settings = AppSettings()
        )
        assertTrue(result is PdfReportResult.Error)
    }

    @Test
    fun `location state formats coordinates accuracy and maps url without api key`() {
        val state = GpsLocationState(
            status = GpsSignalStatus.LOCKED,
            latitude = 12.971599,
            longitude = 77.594566,
            accuracyMeters = 4.2f,
            isFreshFix = true,
            cityOrDistrict = "Bengaluru",
            state = "Karnataka",
            country = "India"
        )
        assertEquals("12.971599, 77.594566", state.decimalCoordinates())
        assertEquals("https://maps.google.com/?q=12.971599,77.594566", state.googleMapsUrl())
        assertEquals("Bengaluru, Karnataka, India", state.conciseLocationLine())
        assertEquals("2.0 KB", ShareUtils.formatBytes(2048L))
    }

    @Test
    fun `room database persists projects and photos and keeps photos when project deleted`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GpsCameraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val projectId = db.projectDao().insertProject(
                ProjectEntity(name = "Agri Survey Plot 4", location = "Nashik")
            )
            val photoId = db.photoDao().insertPhoto(
                PhotoEntity(
                    originalFilePath = "/tmp/orig.jpg",
                    stampedFilePath = "/tmp/stamp.jpg",
                    cameraMode = CameraMode.AGRICULTURE.name,
                    watermarkTemplate = WatermarkTemplate.MAP_CARD_GPS.name,
                    projectId = projectId,
                    projectName = "Agri Survey Plot 4",
                    cropName = "Grapes",
                    hasVerifiedGps = true,
                    latitude = 19.997454,
                    longitude = 73.789802
                )
            )
            db.projectDao().incrementPhotoNumber(projectId)

            val updatedProject = db.projectDao().getProjectById(projectId)
            assertEquals(2, updatedProject?.nextPhotoNumber)

            // Deleting project must preserve captured photos (ForeignKey.SET_NULL)
            db.projectDao().deleteProject(updatedProject!!)
            val remainingPhotos = db.photoDao().observeAllPhotos().first()
            assertEquals(1, remainingPhotos.size)
            assertEquals(photoId, remainingPhotos.first().id)
            assertEquals(null, remainingPhotos.first().projectId)
        } finally {
            db.close()
        }
    }
}
