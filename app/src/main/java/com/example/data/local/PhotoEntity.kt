package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["projectId"]), Index(value = ["capturedAtMillis"])]
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalFilePath: String?,
    val stampedFilePath: String?,
    val originalMediaStoreUri: String? = null,
    val stampedMediaStoreUri: String? = null,
    val capturedAtMillis: Long = System.currentTimeMillis(),
    val cameraMode: String,
    val watermarkTemplate: String,
    val projectId: Long? = null,
    val projectName: String = "",
    val siteName: String = "",
    val companyName: String = "",
    val customTitle: String = "",
    val inspectionCategory: String = "",
    val cropName: String = "",
    val villageName: String = "",
    val notes: String = "",
    val photoNumber: Int = 1,
    val hasVerifiedGps: Boolean = false,
    val isFreshFix: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val locationTimestampMillis: Long? = null,
    val fullAddress: String? = null,
    val streetAddress: String? = null,
    val localityOrVillage: String? = null,
    val cityOrDistrict: String? = null,
    val state: String? = null,
    val country: String? = null,
    val postalCode: String? = null,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val fileSizeBytes: Long = 0L
) {
    fun primaryDisplayPath(): String? = stampedFilePath ?: originalFilePath
}
