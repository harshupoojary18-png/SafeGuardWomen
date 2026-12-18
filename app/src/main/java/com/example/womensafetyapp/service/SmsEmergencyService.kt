package com.example.womensafetyapp.service

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.womensafetyapp.data.local.entity.ContactEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

sealed class SmsDispatchResult {
    data class Success(val sentCount: Int, val recipientNames: List<String>) : SmsDispatchResult()
    data class Partial(
        val sentCount: Int,
        val failedCount: Int,
        val detail: String
    ) : SmsDispatchResult()
    data class Failed(val reason: String) : SmsDispatchResult()
    data object PermissionDenied : SmsDispatchResult()
    data object NoContacts : SmsDispatchResult()
}

class SmsEmergencyService(private val context: Context) {

    fun hasSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun sendEmergencySms(
        contacts: List<ContactEntity>,
        message: String
    ): SmsDispatchResult = withContext(Dispatchers.IO) {
        if (contacts.isEmpty()) {
            return@withContext SmsDispatchResult.NoContacts
        }
        if (!hasSmsPermission()) {
            return@withContext SmsDispatchResult.PermissionDenied
        }

        val smsManager = getSmsManager()
            ?: return@withContext SmsDispatchResult.Failed(
                "SMS service is not available on this device."
            )

        var sentCount = 0
        var failedCount = 0
        val failureReasons = mutableListOf<String>()

        for (contact in contacts) {
            val outcome = sendToSingleContact(smsManager, contact.phoneNumber, message)
            if (outcome.isSuccess) {
                sentCount++
            } else {
                failedCount++
                outcome.exceptionOrNull()?.message?.let { failureReasons.add("${contact.name}: $it") }
            }
        }

        when {
            sentCount == contacts.size -> SmsDispatchResult.Success(
                sentCount = sentCount,
                recipientNames = contacts.map { it.name }
            )
            sentCount > 0 -> SmsDispatchResult.Partial(
                sentCount = sentCount,
                failedCount = failedCount,
                detail = failureReasons.firstOrNull() ?: "Some SMS messages could not be confirmed."
            )
            else -> SmsDispatchResult.Failed(
                failureReasons.firstOrNull() ?: "Failed to send SMS. Check cellular signal or SIM."
            )
        }
    }

    private suspend fun sendToSingleContact(
        smsManager: SmsManager,
        phoneNumber: String,
        message: String
    ): Result<Unit> {
        val action = "com.example.womensafetyapp.SMS_SENT_${UUID.randomUUID()}"
        val sentDeferred = CompletableDeferred<Int>()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!sentDeferred.isCompleted) {
                    sentDeferred.complete(resultCode)
                }
            }
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val sentPendingIntent = PendingIntent.getBroadcast(
            context,
            UUID.randomUUID().hashCode(),
            Intent(action).setPackage(context.packageName),
            flags
        )

        val filter = IntentFilter(action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }

        return try {
            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                    repeat(parts.size) { add(sentPendingIntent) }
                }
                smsManager.sendMultipartTextMessage(
                    phoneNumber,
                    null,
                    parts,
                    sentIntents,
                    null
                )
            } else {
                smsManager.sendTextMessage(
                    phoneNumber,
                    null,
                    message,
                    sentPendingIntent,
                    null
                )
            }

            val resultCode = withTimeoutOrNull(8_000L) { sentDeferred.await() }
            when (resultCode) {
                Activity.RESULT_OK -> Result.success(Unit)
                null -> Result.failure(IllegalStateException("Carrier delivery timeout"))
                SmsManager.RESULT_ERROR_NO_SERVICE ->
                    Result.failure(IllegalStateException("No cellular service"))
                SmsManager.RESULT_ERROR_RADIO_OFF ->
                    Result.failure(IllegalStateException("Mobile radio is off"))
                else -> Result.failure(IllegalStateException("SMS send error (code $resultCode)"))
            }
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    @Suppress("DEPRECATION")
    private fun getSmsManager(): SmsManager? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
    }

    fun buildSmsComposerIntent(phoneNumbers: List<String>, message: String): Intent {
        val separator = if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) "," else ";"
        val uri = Uri.parse("smsto:" + phoneNumbers.joinToString(separator))
        return Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
