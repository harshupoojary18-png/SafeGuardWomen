package com.example.womensafetyapp.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

object EmergencyCallHelper {

    fun hasCallPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Initiates an emergency call if CALL_PHONE is granted, otherwise safely opens the dialer
     * pre-filled with the emergency number so the button always works even if permission is denied.
     */
    fun initiateCallOrDial(context: Context, phoneNumber: String): Boolean {
        val sanitized = phoneNumber.trim()
        if (sanitized.isEmpty()) return false

        val uri = Uri.parse("tel:$sanitized")
        val action = if (hasCallPermission(context)) {
            Intent.ACTION_CALL
        } else {
            Intent.ACTION_DIAL
        }

        return try {
            val intent = Intent(action, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: SecurityException) {
            openDialer(context, uri)
        } catch (_: Exception) {
            false
        }
    }

    private fun openDialer(context: Context, uri: Uri): Boolean {
        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
