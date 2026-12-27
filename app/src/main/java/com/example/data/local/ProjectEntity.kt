package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val clientOrOrganization: String = "",
    val location: String = "",
    val description: String = "",
    val startDateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val nextPhotoNumber: Int = 1
)
