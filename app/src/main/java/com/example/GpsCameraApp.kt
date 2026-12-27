package com.example

import android.app.Application
import com.example.data.GpsCameraRepository
import com.example.data.local.GpsCameraDatabase
import com.example.data.local.SettingsDataStore
import com.example.imaging.PdfReportGenerator
import com.example.imaging.PhotoProcessor
import com.example.location.GpsLocationManager

class AppContainer(appContext: Application) {
    val database: GpsCameraDatabase = GpsCameraDatabase.getInstance(appContext)
    val settingsStore: SettingsDataStore = SettingsDataStore(appContext)
    val repository: GpsCameraRepository = GpsCameraRepository(
        context = appContext,
        photoDao = database.photoDao(),
        projectDao = database.projectDao(),
        settingsStore = settingsStore
    )
    val locationManager: GpsLocationManager = GpsLocationManager(appContext)
    val photoProcessor: PhotoProcessor = PhotoProcessor(appContext)
    val pdfReportGenerator: PdfReportGenerator = PdfReportGenerator(appContext)
}

class GpsCameraApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
