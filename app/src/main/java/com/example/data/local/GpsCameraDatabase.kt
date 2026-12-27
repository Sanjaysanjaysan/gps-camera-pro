package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, PhotoEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GpsCameraDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun photoDao(): PhotoDao

    companion object {
        @Volatile
        private var INSTANCE: GpsCameraDatabase? = null

        fun getInstance(context: Context): GpsCameraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GpsCameraDatabase::class.java,
                    "gps_camera_pro.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
