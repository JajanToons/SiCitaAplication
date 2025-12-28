package com.example.sicita.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface FloodAlertDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(alert: FloodAlertEntity)

    // DITAMBAHKAN: Untuk memasukkan semua alert baru sekaligus
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(alerts: List<FloodAlertEntity>)

    @Query("SELECT COUNT(id) FROM flood_alerts WHERE deviceId = :deviceId")
    suspend fun getAlertCountForDevice(deviceId: String): Int

    // DITAMBAHKAN: Untuk menghapus alert lama sebelum sinkronisasi
    @Query("DELETE FROM flood_alerts WHERE deviceId = :deviceId")
    suspend fun clearForDevice(deviceId: String)
}