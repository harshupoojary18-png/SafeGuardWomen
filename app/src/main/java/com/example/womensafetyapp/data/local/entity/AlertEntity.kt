package com.example.womensafetyapp.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "emergency_alerts",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"])]
)
data class AlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val userId: Long,
    val triggerType: String,
    val recipientNames: String,
    val recipientPhones: String,
    val recipientCount: Int,
    val messageBody: String,
    val latitude: Double?,
    val longitude: Double?,
    val addressText: String,
    val status: String,
    val statusDetail: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_SENT = "SENT"
        const val STATUS_PARTIAL = "PARTIAL"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_CANCELLED = "CANCELLED"
        const val STATUS_PERMISSION_DENIED = "PERMISSION_DENIED"
        const val STATUS_NO_CONTACTS = "NO_CONTACTS"
        const val STATUS_SMS_COMPOSER = "SMS_COMPOSER"
    }
}
