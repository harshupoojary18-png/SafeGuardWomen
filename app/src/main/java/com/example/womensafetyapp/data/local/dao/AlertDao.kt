package com.example.womensafetyapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.womensafetyapp.data.local.entity.AlertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity): Long

    @Update
    suspend fun updateAlert(alert: AlertEntity)

    @Delete
    suspend fun deleteAlert(alert: AlertEntity)

    @Query("SELECT * FROM emergency_alerts WHERE userId = :userId ORDER BY timestamp DESC")
    fun observeAlertsForUser(userId: Long): Flow<List<AlertEntity>>

    @Query("SELECT * FROM emergency_alerts WHERE id = :alertId LIMIT 1")
    suspend fun getAlertById(alertId: Long): AlertEntity?

    @Query("DELETE FROM emergency_alerts WHERE userId = :userId")
    suspend fun clearAlertsForUser(userId: Long)
}
