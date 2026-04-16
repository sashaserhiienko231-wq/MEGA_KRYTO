package com.systemadblocker.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.systemadblocker.database.converters.Converters
import com.systemadblocker.database.dao.AdsDao
import com.systemadblocker.database.dao.BlocklistDao
import com.systemadblocker.database.dao.StatsDao
import com.systemadblocker.database.dao.WhitelistDao
import com.systemadblocker.database.entities.AdsEntity
import com.systemadblocker.database.entities.BlocklistEntity
import com.systemadblocker.database.entities.StatsEntity
import com.systemadblocker.database.entities.WhitelistEntity

@Database(
    entities = [
        AdsEntity::class,
        BlocklistEntity::class,
        StatsEntity::class,
        WhitelistEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AdsDatabase : RoomDatabase() {

    abstract fun adsDao(): AdsDao
    abstract fun blocklistDao(): BlocklistDao
    abstract fun statsDao(): StatsDao
    abstract fun whitelistDao(): WhitelistDao

    companion object {
        @Volatile
        private var INSTANCE: AdsDatabase? = null

        fun getDatabase(context: Context): AdsDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AdsDatabase::class.java,
                    "ads_database"
                )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }

        // Migration for future versions
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add migration logic here when needed
            }
        }
    }
}
