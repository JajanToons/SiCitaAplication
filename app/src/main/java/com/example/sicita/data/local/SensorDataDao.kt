package com.example.sicita.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SensorDataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(data: List<SensorDataEntity>)

    @Query("DELETE FROM sensor_data WHERE device_id = :deviceId")
    suspend fun clearForDevice(deviceId: String)

    @Query("SELECT * FROM sensor_data WHERE device_id = :deviceId ORDER BY timestamp DESC")
    suspend fun getAllByDevice(deviceId: String): List<SensorDataEntity>

    @Query("SELECT * FROM sensor_data WHERE device_id = :deviceId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestByDevice(deviceId: String): SensorDataEntity?

    @Query("SELECT * FROM sensor_data")
    suspend fun getAll(): List<SensorDataEntity>

    @Query("SELECT * FROM sensor_data WHERE device_id = :deviceId AND timestamp >= :start AND timestamp <= :end ORDER BY timestamp DESC")
    suspend fun getByDeviceAndDate(deviceId: String, start: String, end: String): List<SensorDataEntity>

    @Query("SELECT * FROM sensor_data WHERE device_id = :deviceId AND timestamp >= :startDate ORDER BY timestamp ASC")
    suspend fun getHistorySince(deviceId: String, startDate: String): List<SensorDataEntity>

    @Query("SELECT * FROM sensor_data WHERE device_id = :deviceId AND timestamp BETWEEN :startDate AND :endDate ORDER BY timestamp ASC")
    suspend fun getHistoryBetween(deviceId: String, startDate: String, endDate: String): List<SensorDataEntity>
}