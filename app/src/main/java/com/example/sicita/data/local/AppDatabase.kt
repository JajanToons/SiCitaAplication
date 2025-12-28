// Lokasi: app/src/main/java/com/example/sicita/data/local/AppDatabase.kt
package com.example.sicita.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DeviceEntity::class,
        SensorDataEntity::class,
        UserEntity::class,
        FloodAlertEntity::class,
        AlertHistoryEntity::class // <-- Entitas baru
    ],
    version = 6, // <-- Versi dinaikkan dari 5 ke 6
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun sensorDataDao(): SensorDataDao
    abstract fun userDao(): UserDao
    abstract fun floodAlertDao(): FloodAlertDao
    abstract fun alertHistoryDao(): AlertHistoryDao // <-- DAO baru

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `flood_alerts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `serverTimestamp` TEXT NOT NULL,
                        `waterLevel_cm` REAL NOT NULL
                    )
                """.trimIndent())
            }
        }

        // Migrasi baru untuk menambahkan tabel alert_history
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `alert_history` (
                        `id` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL, 
                        `alertType` TEXT NOT NULL, 
                        `message` TEXT NOT NULL, 
                        `severity` TEXT NOT NULL, 
                        `isActive` INTEGER NOT NULL, 
                        `triggeredAt` TEXT NOT NULL, 
                        `resolvedAt` TEXT, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sicita.db"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6) // <-- Tambahkan migrasi baru di sini
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}