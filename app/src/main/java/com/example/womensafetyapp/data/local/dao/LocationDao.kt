package com.example.womensafetyapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.womensafetyapp.data.local.entity.LocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: LocationEntity): Long

    @Query("SELECT * FROM location_logs WHERE userId = :userId ORDER BY capturedAt DESC LIMIT 1")
    fun observeLatestLocation(userId: Long): Flow<LocationEntity?>

    @Query("SELECT * FROM location_logs WHERE userId = :userId ORDER BY capturedAt DESC LIMIT 1")
    suspend fun getLatestLocation(userId: Long): LocationEntity?

    @Query("SELECT * FROM location_logs WHERE userId = :userId ORDER BY capturedAt DESC LIMIT 25")
    fun observeRecentLocations(userId: Long): Flow<List<LocationEntity>>

    @Query("DELETE FROM location_logs WHERE userId = :userId")
    suspend fun clearLocationsForUser(userId: Long)
}
