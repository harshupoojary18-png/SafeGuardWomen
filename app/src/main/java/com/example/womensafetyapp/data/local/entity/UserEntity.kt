package com.example.womensafetyapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val fullName: String,
    val email: String,
    val phone: String,
    val passwordHash: String,
    val passwordSalt: String,
    val emergencyMessage: String = DEFAULT_EMERGENCY_MESSAGE,
    val bloodGroup: String = "",
    val medicalNotes: String = "",
    val emergencyCallNumber: String = DEFAULT_EMERGENCY_NUMBER,
    val darkModeEnabled: Boolean = false,
    val shakeToAlertEnabled: Boolean = false,
    val countdownSeconds: Int = 5,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_EMERGENCY_MESSAGE =
            "SOS! I am in an emergency and need immediate help. Please check my location."
        const val DEFAULT_EMERGENCY_NUMBER = "112"
    }
}
