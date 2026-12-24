package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        OfficerEntity::class,
        IncidentEntity::class,
        SourceLinkEntity::class,
        IceReportEntity::class,
        IceMisconductEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class CivicDatabase : RoomDatabase() {
    abstract fun civicDao(): CivicDao

    companion object {
        @Volatile
        private var INSTANCE: CivicDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE incidents ADD COLUMN verificationStatus TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_officers_stateCode_fullName` ON `officers` (`stateCode`, `fullName`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_officers_zipCode` ON `officers` (`zipCode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ice_reports_timestampMillis` ON `ice_reports` (`timestampMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ice_reports_stateCode` ON `ice_reports` (`stateCode`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE incidents ADD COLUMN dvChargeDetail TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE incidents ADD COLUMN lautenbergFlag INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ice_misconduct` (
                        `id` TEXT NOT NULL,
                        `division` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `facilityOrLocation` TEXT NOT NULL,
                        `stateCode` TEXT NOT NULL,
                        `docketOrOigNumber` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `verificationStatus` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `sourceLinksJson` TEXT NOT NULL,
                        `isCommunitySubmitted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ice_misconduct_stateCode` ON `ice_misconduct` (`stateCode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ice_misconduct_division` ON `ice_misconduct` (`division`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ice_misconduct_category` ON `ice_misconduct` (`category`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ice_misconduct_date` ON `ice_misconduct` (`date`)"
                )
            }
        }

        fun getInstance(context: Context): CivicDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CivicDatabase::class.java,
                    "civic_docket.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
    }
}
