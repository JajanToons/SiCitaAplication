package com.example.sicita.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface DeviceDao {
    @Query("SELECT * FROM device")
    fun getAllDevices(): List<DeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertALL(devices: List<DeviceEntity>)

    @Query("DELETE FROM device")
    fun clearALL()
}
