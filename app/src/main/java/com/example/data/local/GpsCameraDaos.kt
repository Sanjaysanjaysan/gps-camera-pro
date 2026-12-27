package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY createdAtMillis DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Delete
    suspend fun deleteProject(project: ProjectEntity)

    @Query("UPDATE projects SET nextPhotoNumber = nextPhotoNumber + 1 WHERE id = :projectId")
    suspend fun incrementPhotoNumber(projectId: Long)
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos ORDER BY capturedAtMillis DESC")
    fun observeAllPhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE id = :photoId")
    fun observePhotoById(photoId: Long): Flow<PhotoEntity?>

    @Query("SELECT * FROM photos WHERE id = :photoId")
    suspend fun getPhotoById(photoId: Long): PhotoEntity?

    @Query("SELECT * FROM photos WHERE projectId = :projectId ORDER BY capturedAtMillis DESC")
    fun observePhotosForProject(projectId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT COUNT(*) FROM photos WHERE projectId = :projectId")
    suspend fun countPhotosForProject(projectId: Long): Int

    @Query("SELECT * FROM photos ORDER BY capturedAtMillis DESC LIMIT 1")
    fun observeLatestPhoto(): Flow<PhotoEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PhotoEntity): Long

    @Update
    suspend fun updatePhoto(photo: PhotoEntity)

    @Query("DELETE FROM photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)

    @Query("SELECT COALESCE(SUM(fileSizeBytes), 0) FROM photos")
    fun observeTotalPhotoBytes(): Flow<Long>
}
