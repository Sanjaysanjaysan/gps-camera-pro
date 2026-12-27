package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.GpsCameraRepository
import com.example.data.StorageStats
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.imaging.CaptureProcessResult
import com.example.imaging.PdfReportGenerator
import com.example.imaging.PdfReportResult
import com.example.imaging.PhotoProcessor
import com.example.location.GpsLocationManager
import com.example.model.AppSettings
import com.example.model.CameraLensPreference
import com.example.model.CameraMode
import com.example.model.CaptureFieldMetadata
import com.example.model.DateFormatOption
import com.example.model.DistanceUnit
import com.example.model.FlashPreference
import com.example.model.GpsLocationState
import com.example.model.PhotoResolutionPreset
import com.example.model.TimeFormatOption
import com.example.model.WatermarkConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

enum class GalleryDateFilter(val label: String) {
    ALL("All Dates"),
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days")
}

enum class GalleryGpsFilter(val label: String) {
    ALL("All Locations"),
    VERIFIED_GPS("GPS Locked"),
    NO_GPS("No GPS")
}

data class GalleryFilterState(
    val searchQuery: String = "",
    val modeFilter: CameraMode? = null,
    val projectIdFilter: Long? = null,
    val dateFilter: GalleryDateFilter = GalleryDateFilter.ALL,
    val gpsFilter: GalleryGpsFilter = GalleryGpsFilter.ALL,
    val locationQuery: String = ""
)

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class PhotoCaptured(val photoId: Long) : UiEvent()
    data class PdfReady(val file: File, val photoCount: Int) : UiEvent()
}

class MainViewModel(
    private val repository: GpsCameraRepository,
    val locationManager: GpsLocationManager,
    val photoProcessor: PhotoProcessor,
    private val pdfReportGenerator: PdfReportGenerator
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    val locationState: StateFlow<GpsLocationState> = locationManager.locationState

    val allPhotos: StateFlow<List<PhotoEntity>> = repository.allPhotos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val latestPhoto: StateFlow<PhotoEntity?> = repository.latestPhoto.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val allProjects: StateFlow<List<ProjectEntity>> = repository.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _fieldMetadata = MutableStateFlow(CaptureFieldMetadata())
    val fieldMetadata: StateFlow<CaptureFieldMetadata> = _fieldMetadata.asStateFlow()

    private val _isProcessingCapture = MutableStateFlow(false)
    val isProcessingCapture: StateFlow<Boolean> = _isProcessingCapture.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    private val _galleryFilter = MutableStateFlow(GalleryFilterState())
    val galleryFilter: StateFlow<GalleryFilterState> = _galleryFilter.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    val filteredPhotos: StateFlow<List<PhotoEntity>> = combine(allPhotos, _galleryFilter) { photos, filter ->
        val query = filter.searchQuery.trim().lowercase()
        val locQuery = filter.locationQuery.trim().lowercase()
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        photos.filter { photo ->
            val matchesMode = filter.modeFilter == null || photo.cameraMode == filter.modeFilter.name
            val matchesProject = filter.projectIdFilter == null || photo.projectId == filter.projectIdFilter
            val matchesGps = when (filter.gpsFilter) {
                GalleryGpsFilter.ALL -> true
                GalleryGpsFilter.VERIFIED_GPS -> photo.hasVerifiedGps
                GalleryGpsFilter.NO_GPS -> !photo.hasVerifiedGps
            }
            val matchesDate = when (filter.dateFilter) {
                GalleryDateFilter.ALL -> true
                GalleryDateFilter.TODAY -> photo.capturedAtMillis >= startOfToday
                GalleryDateFilter.LAST_7_DAYS -> photo.capturedAtMillis >= now - 7L * 24L * 3600L * 1000L
                GalleryDateFilter.LAST_30_DAYS -> photo.capturedAtMillis >= now - 30L * 24L * 3600L * 1000L
            }
            val matchesSearch = query.isEmpty() || listOfNotNull(
                photo.fullAddress,
                photo.cityOrDistrict,
                photo.localityOrVillage,
                photo.state,
                photo.country,
                photo.projectName,
                photo.siteName,
                photo.cropName,
                photo.inspectionCategory,
                photo.notes,
                photo.customTitle
            ).any { it.lowercase().contains(query) }

            val matchesLocation = locQuery.isEmpty() || listOfNotNull(
                photo.fullAddress,
                photo.cityOrDistrict,
                photo.localityOrVillage,
                photo.state,
                photo.country,
                photo.postalCode
            ).any { it.lowercase().contains(locQuery) }

            matchesMode && matchesProject && matchesGps && matchesDate && matchesSearch && matchesLocation
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            combine(settings, allProjects) { appSettings, projects ->
                val activeProject = projects.firstOrNull { it.id == appSettings.activeProjectId }
                Triple(appSettings.activeCameraMode, activeProject, appSettings.watermarkConfig)
            }.collect { (mode, activeProject, wmConfig) ->
                _fieldMetadata.update { current ->
                    current.copy(
                        cameraMode = mode,
                        projectId = activeProject?.id,
                        projectName = activeProject?.name ?: if (current.projectId != null) "" else current.projectName,
                        companyName = current.companyName.ifBlank { wmConfig.companyName },
                        photoNumber = activeProject?.nextPhotoNumber ?: current.photoNumber
                    )
                }
            }
        }
        refreshStorageStats()
    }

    fun observePhoto(photoId: Long): Flow<PhotoEntity?> = repository.observePhotoById(photoId)

    // --- Onboarding & Navigation ---
    fun completeOnboarding() {
        viewModelScope.launch { repository.settingsStore.setOnboardingCompleted(true) }
    }

    // --- Camera & Mode State ---
    fun setCameraMode(mode: CameraMode, applySuggestedTemplate: Boolean = true) {
        viewModelScope.launch {
            repository.settingsStore.setActiveCameraMode(mode, applySuggestedTemplate)
        }
    }

    fun selectActiveProject(project: ProjectEntity?) {
        viewModelScope.launch {
            repository.settingsStore.setActiveProjectId(project?.id)
            _fieldMetadata.update {
                it.copy(
                    projectId = project?.id,
                    projectName = project?.name.orEmpty(),
                    siteName = if (it.siteName.isBlank() && project != null) project.location else it.siteName,
                    photoNumber = project?.nextPhotoNumber ?: it.photoNumber
                )
            }
        }
    }

    fun updateFieldMetadata(transform: (CaptureFieldMetadata) -> CaptureFieldMetadata) {
        _fieldMetadata.update(transform)
    }

    fun setFlashPreference(flash: FlashPreference) {
        viewModelScope.launch { repository.settingsStore.setFlashPreference(flash) }
    }

    fun setDefaultCamera(lens: CameraLensPreference) {
        viewModelScope.launch { repository.settingsStore.setDefaultCamera(lens) }
    }

    fun setPhotoResolution(preset: PhotoResolutionPreset) {
        viewModelScope.launch { repository.settingsStore.setPhotoResolution(preset) }
    }

    fun setDateFormat(format: DateFormatOption) {
        viewModelScope.launch { repository.settingsStore.setDateFormat(format) }
    }

    fun setTimeFormat(format: TimeFormatOption) {
        viewModelScope.launch { repository.settingsStore.setTimeFormat(format) }
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        viewModelScope.launch { repository.settingsStore.setDistanceUnit(unit) }
    }

    fun setSaveOriginalPhotos(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setSaveOriginalPhotos(enabled) }
    }

    fun setSaveStampedPhotos(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setSaveStampedPhotos(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setDarkTheme(enabled) }
    }

    fun updateWatermarkConfig(transform: (WatermarkConfig) -> WatermarkConfig) {
        viewModelScope.launch { repository.settingsStore.updateWatermarkConfig(transform) }
    }

    fun importCustomLogo(uri: Uri) {
        viewModelScope.launch {
            val savedPath = photoProcessor.importCustomLogo(uri)
            if (savedPath != null) {
                repository.settingsStore.updateWatermarkConfig { it.copy(customLogoPath = savedPath) }
                _uiEvents.emit(UiEvent.ShowMessage("Custom logo applied to watermark."))
            } else {
                _uiEvents.emit(UiEvent.ShowMessage("Unable to load selected logo image."))
            }
        }
    }

    fun removeCustomLogo() {
        viewModelScope.launch {
            repository.settingsStore.updateWatermarkConfig { it.copy(customLogoPath = null) }
            _uiEvents.emit(UiEvent.ShowMessage("Custom logo removed."))
        }
    }

    // --- Capture Processing ---
    fun processCapturedPhoto(tempRawFile: File) {
        if (_isProcessingCapture.value) return
        viewModelScope.launch {
            _isProcessingCapture.value = true
            try {
                val currentSettings = settings.value
                val currentLocation = locationState.value
                val currentMeta = _fieldMetadata.value.copy(cameraMode = currentSettings.activeCameraMode)

                when (val result = photoProcessor.processCapturedFile(
                    tempRawFile = tempRawFile,
                    location = currentLocation,
                    metadata = currentMeta,
                    settings = currentSettings
                )) {
                    is CaptureProcessResult.Success -> {
                        val newId = repository.savePhoto(result.photo)
                        if (currentMeta.projectId == null) {
                            _fieldMetadata.update { it.copy(photoNumber = it.photoNumber + 1) }
                        }
                        refreshStorageStats()
                        _uiEvents.emit(UiEvent.PhotoCaptured(newId))
                    }
                    is CaptureProcessResult.Error -> {
                        _uiEvents.emit(UiEvent.ShowMessage(result.message))
                    }
                }
            } finally {
                _isProcessingCapture.value = false
            }
        }
    }

    // --- Gallery & Photo Actions ---
    fun updateGalleryFilter(transform: (GalleryFilterState) -> GalleryFilterState) {
        _galleryFilter.update(transform)
    }

    fun resetGalleryFilters() {
        _galleryFilter.value = GalleryFilterState()
    }

    fun deletePhoto(photo: PhotoEntity, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.deletePhoto(photo)
            refreshStorageStats()
            _uiEvents.emit(UiEvent.ShowMessage("Photo deleted."))
            onDeleted?.invoke()
        }
    }

    fun exportPhotoToGallery(filePath: String?, label: String) {
        if (filePath.isNullOrBlank()) {
            emitMessage("$label file is not available for this photo.")
            return
        }
        viewModelScope.launch {
            val file = File(filePath)
            val uri = photoProcessor.exportFileToMediaStore(
                sourceFile = file,
                displayName = file.name,
                subFolder = "GPS Camera Pro/$label"
            )
            if (uri != null) {
                _uiEvents.emit(UiEvent.ShowMessage("$label exported to Pictures/GPS Camera Pro/$label"))
            } else {
                _uiEvents.emit(UiEvent.ShowMessage("Could not export $label to device gallery."))
            }
        }
    }

    // --- Projects CRUD ---
    fun saveProject(
        existingId: Long? = null,
        name: String,
        clientOrOrg: String,
        location: String,
        description: String,
        startDateMillis: Long,
        notes: String
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitMessage("Project name is required.")
            return
        }
        viewModelScope.launch {
            if (existingId == null) {
                val id = repository.createProject(
                    ProjectEntity(
                        name = cleanName,
                        clientOrOrganization = clientOrOrg.trim(),
                        location = location.trim(),
                        description = description.trim(),
                        startDateMillis = startDateMillis,
                        notes = notes.trim()
                    )
                )
                repository.settingsStore.setActiveProjectId(id)
                _uiEvents.emit(UiEvent.ShowMessage("Project \"$cleanName\" created and set active."))
            } else {
                val existing = repository.getProjectById(existingId)
                if (existing != null) {
                    repository.updateProject(
                        existing.copy(
                            name = cleanName,
                            clientOrOrganization = clientOrOrg.trim(),
                            location = location.trim(),
                            description = description.trim(),
                            startDateMillis = startDateMillis,
                            notes = notes.trim()
                        )
                    )
                    _uiEvents.emit(UiEvent.ShowMessage("Project \"$cleanName\" updated."))
                }
            }
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            if (settings.value.activeProjectId == project.id) {
                repository.settingsStore.setActiveProjectId(null)
            }
            repository.deleteProject(project)
            _uiEvents.emit(UiEvent.ShowMessage("Project \"${project.name}\" deleted. Photos were kept safely."))
        }
    }

    // --- PDF Report Generation ---
    fun generatePdfReport(photos: List<PhotoEntity>, project: ProjectEntity?, title: String) {
        if (_isGeneratingPdf.value) return
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            try {
                when (val result = pdfReportGenerator.generateReport(
                    photos = photos,
                    project = project,
                    settings = settings.value,
                    reportTitle = title
                )) {
                    is PdfReportResult.Success -> {
                        refreshStorageStats()
                        _uiEvents.emit(UiEvent.PdfReady(result.pdfFile, result.photoCount))
                    }
                    is PdfReportResult.Error -> {
                        _uiEvents.emit(UiEvent.ShowMessage(result.message))
                    }
                }
            } finally {
                _isGeneratingPdf.value = false
            }
        }
    }

    // --- Storage Management ---
    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.computeStorageStats()
        }
    }

    fun clearPdfReportsCache() {
        viewModelScope.launch {
            val removed = repository.clearGeneratedReports()
            refreshStorageStats()
            val msg = if (removed > 0) "Removed $removed local PDF report(s)." else "No cached PDF reports to clear."
            _uiEvents.emit(UiEvent.ShowMessage(msg))
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowMessage(message)) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = container.repository,
                locationManager = container.locationManager,
                photoProcessor = container.photoProcessor,
                pdfReportGenerator = container.pdfReportGenerator
            ) as T
        }
    }
}
