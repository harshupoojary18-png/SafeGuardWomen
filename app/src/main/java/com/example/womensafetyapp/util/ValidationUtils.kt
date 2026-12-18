package com.example.womensafetyapp.util

object ValidationUtils {

    private val EMAIL_REGEX =
        Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    private val PHONE_CLEAN_REGEX = Regex("[^0-9+]")

    fun validateName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Full name is required"
            trimmed.length < 2 -> "Name must be at least 2 characters"
            trimmed.length > 60 -> "Name must be under 60 characters"
            else -> null
        }
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required"
            !EMAIL_REGEX.matches(trimmed) -> "Enter a valid email address"
            else -> null
        }
    }

    fun validatePhone(phone: String): String? {
        val digitsOnly = phone.filter { it.isDigit() }
        return when {
            phone.isBlank() -> "Phone number is required"
            digitsOnly.length < 7 || digitsOnly.length > 15 ->
                "Enter a valid phone number (7 to 15 digits)"
            else -> null
        }
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required"
            password.length < 6 -> "Password must be at least 6 characters"
            !password.any { it.isLetter() } || !password.any { it.isDigit() } ->
                "Password must contain at least one letter and one number"
            else -> null
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? {
        return when {
            confirmPassword.isEmpty() -> "Please confirm your password"
            password != confirmPassword -> "Passwords do not match"
            else -> null
        }
    }

    fun validateEmergencyMessage(message: String): String? {
        val trimmed = message.trim()
        return when {
            trimmed.isEmpty() -> "Emergency message cannot be empty"
            trimmed.length < 8 -> "Please enter a clear emergency message"
            trimmed.length > 300 -> "Emergency message must be 300 characters or less"
            else -> null
        }
    }

    fun normalizePhoneNumber(phone: String): String {
        val cleaned = phone.trim().replace(PHONE_CLEAN_REGEX, "")
        return if (cleaned.startsWith("+")) {
            "+" + cleaned.drop(1).replace("+", "")
        } else {
            cleaned.replace("+", "")
        }
    }

    fun maskPhone(phone: String): String {
        val trimmed = phone.trim()
        if (trimmed.length <= 4) return trimmed
        val visible = trimmed.takeLast(4)
        return "*".repeat((trimmed.length - 4).coerceAtLeast(2)) + visible
    }
}
