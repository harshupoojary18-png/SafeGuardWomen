package com.example.womensafetyapp.util

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class HashedPassword(
        val hash: String,
        val salt: String
    )

    fun hashPassword(password: String): HashedPassword {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2(password.toCharArray(), salt)
        return HashedPassword(
            hash = encodeHex(hash),
            salt = encodeHex(salt)
        )
    }

    fun verifyPassword(password: String, expectedHash: String, saltHex: String): Boolean {
        return try {
            val salt = decodeHex(saltHex)
            val expectedBytes = decodeHex(expectedHash)
            val actualBytes = pbkdf2(password.toCharArray(), salt)
            MessageDigest.isEqual(actualBytes, expectedBytes)
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encodeHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun decodeHex(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}

interface SessionStore {
    var currentUserId: Long?
    var lastDarkMode: Boolean
    fun clearSession()
}

class SessionManager(context: Context) : SessionStore {
    private val prefs: SharedPreferences = createSecurePrefs(context.applicationContext)

    override var currentUserId: Long?
        get() {
            val id = prefs.getLong(KEY_USER_ID, NO_USER)
            return if (id == NO_USER) null else id
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_USER_ID) else putLong(KEY_USER_ID, value)
            }.apply()
        }

    override var lastDarkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
        }

    override fun clearSession() {
        prefs.edit().remove(KEY_USER_ID).apply()
    }

    @Suppress("DEPRECATION")
    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // Fallback to private SharedPreferences if Android Keystore is unavailable on device
            context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val SECURE_PREFS_NAME = "women_safety_secure_session"
        private const val FALLBACK_PREFS_NAME = "women_safety_session_fallback"
        private const val KEY_USER_ID = "logged_in_user_id"
        private const val KEY_DARK_MODE = "dark_mode_enabled"
        private const val NO_USER = -1L
    }
}
