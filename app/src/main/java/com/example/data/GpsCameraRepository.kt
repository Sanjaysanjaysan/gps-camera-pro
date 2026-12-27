package com.example.data

import android.content.Context
import android.os.StatFs
import com.example.data.local.PhotoDao
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectDao
import com.example.data.local.ProjectEntity
import com.example.data.local.SettingsDataStore
import com.example.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

data class StorageStats(
    val photosBytes: Long = 0L,
    val reportsBytes: Long = 0L,
    val availableDeviceBytes: Long = 0L
)

class GpsCameraRepository(
    private val context: Context,
    private val photoDao: PhotoDao,
    private val projectDao: ProjectDao,
    val settingsStore: SettingsDataStore
) {
    val allPhotos: Flow<List<PhotoEntity>> = photoDao.observeAllPhotos()
    val latestPhoto: Flow<PhotoEntity?> = photoDao.observeLatestPhoto()
    val allProjects: Flow<List<ProjectEntity>> = projectDao.observeAllProjects()
    val settings: Flow<AppSettings> = settingsStore.settingsFlow
    val totalPhotoBytes: Flow<Long> = photoDao.observeTotalPhotoBytes()

    fun observePhotoById(photoId: Long): Flow<PhotoEntity?> = photoDao.observePhotoById(photoId)

    suspend fun getPhotoById(photoId: Long): PhotoEntity? = photoDao.getPhotoById(photoId)

    suspend fun savePhoto(photo: PhotoEntity): Long {
        val insertedId = photoDao.insertPhoto(photo)
        photo.projectId?.let { projectDao.incrementPhotoNumber(it) }
        return insertedId
    }

    suspend fun deletePhoto(photo: PhotoEntity) = withContext(Dispatchers.IO) {
        photo.originalFilePath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        photo.stampedFilePath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        photoDao.deletePhotoById(photo.id)
    }

    suspend fun createProject(project: ProjectEntity): Long = projectDao.insertProject(project)

    suspend fun updateProject(project: ProjectEntity) = projectDao.updateProject(project)

    suspend fun deleteProject(project: ProjectEntity) = projectDao.deleteProject(project)

    suspend fun getProjectById(projectId: Long): ProjectEntity? = projectDao.getProjectById(projectId)

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val photosDir = File(context.filesDir, "photos")
        val reportsDir = File(context.filesDir, "reports")
        val photosSize = photosDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val reportsSize = reportsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val statFs = StatFs(context.filesDir.absolutePath)
        val availBytes = statFs.availableBytes
        StorageStats(
            photosBytes = photosSize,
            reportsBytes = reportsSize,
            availableDeviceBytes = availBytes
        )
    }

    suspend fun clearGeneratedReports(): Int = withContext(Dispatchers.IO) {
        val reportsDir = File(context.filesDir, "reports")
        if (!reportsDir.exists()) return@withContext 0
        var count = 0
        reportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) count++
        }
        count
    }
}
