package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        OfficerEntity::class,
        IncidentEntity::class,
        SourceLinkEntity::class,
        IceReportEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CivicDatabase : RoomDatabase() {
    abstract fun civicDao(): CivicDao

    companion object {
        @Volatile
        private var INSTANCE: CivicDatabase? = null

        fun getInstance(context: Context): CivicDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CivicDatabase::class.java,
                    "civic_docket.db",
                ).build().also { INSTANCE = it }
            }
    }
}
