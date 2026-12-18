package com.example.womensafetyapp

import com.example.womensafetyapp.service.LocationHelper
import com.example.womensafetyapp.util.PasswordHasher
import com.example.womensafetyapp.util.SafetyContentProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndContentTest {

    @Test
    fun passwordHasher_generatesUniqueSaltsAndVerifiesCorrectPassword() {
        val first = PasswordHasher.hashPassword("ProtectMe99")
        val second = PasswordHasher.hashPassword("ProtectMe99")

        assertNotEquals(first.salt, second.salt)
        assertNotEquals(first.hash, second.hash)
        assertTrue(PasswordHasher.verifyPassword("ProtectMe99", first.hash, first.salt))
        assertFalse(PasswordHasher.verifyPassword("WrongPass1", first.hash, first.salt))
        assertFalse(PasswordHasher.verifyPassword("ProtectMe99", first.hash, "invalid_hex"))
    }

    @Test
    fun buildGoogleMapsUrl_formatsCoordinatesToSixDecimals() {
        val url = LocationHelper.buildGoogleMapsUrl(28.613939, 77.209021)
        assertEquals("https://maps.google.com/?q=28.613939,77.209021", url)
    }

    @Test
    fun safetyContentProvider_containsHelplinesAndTips() {
        assertTrue(SafetyContentProvider.safetyTips.isNotEmpty())
        assertTrue(SafetyContentProvider.helplines.any { it.number == "112" })
        assertTrue(SafetyContentProvider.helplines.any { it.number == "1091" })
        assertTrue(
            SafetyContentProvider.safetyTips.all { tip ->
                tip.category in SafetyContentProvider.tipCategories && tip.actionSteps.isNotEmpty()
            }
        )
    }
}
