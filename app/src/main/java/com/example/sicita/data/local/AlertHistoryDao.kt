// Lokasi: app/src/main/java/com/example/sicita/data/local/AlertHistoryDao.kt
package com.example.sicita.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Data Access Object (DAO) untuk tabel alert_history.
 * Menyediakan metode untuk melakukan operasi database (CRUD).
 */
@Dao
interface AlertHistoryDao {
    /**
     * Menyisipkan daftar alert. Jika ada alert dengan 'id' yang sama,
     * data yang lama akan diganti (REPLACE).
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(alerts: List<AlertHistoryEntity>)

    /**
     * Mengambil semua riwayat alert untuk deviceId tertentu.
     */
    @Query("SELECT * FROM alert_history WHERE deviceId = :deviceId")
    suspend fun getAllForDevice(deviceId: String): List<AlertHistoryEntity>

    /**
     * Menghapus semua riwayat alert untuk deviceId tertentu.
     * Ini berguna sebelum menyisipkan data baru yang segar dari API.
     */
    @Query("DELETE FROM alert_history WHERE deviceId = :deviceId")
    suspend fun clearForDevice(deviceId: String)
}