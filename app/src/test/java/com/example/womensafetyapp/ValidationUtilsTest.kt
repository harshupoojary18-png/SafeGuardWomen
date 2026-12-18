package com.example.womensafetyapp

import com.example.womensafetyapp.util.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidationUtilsTest {

    @Test
    fun validateName_acceptsValidAndRejectsInvalid() {
        assertNull(ValidationUtils.validateName("Ananya Sharma"))
        assertNotNull(ValidationUtils.validateName(""))
        assertNotNull(ValidationUtils.validateName("A"))
    }

    @Test
    fun validateEmail_acceptsValidAndRejectsMalformed() {
        assertNull(ValidationUtils.validateEmail("ananya.safety@example.com"))
        assertNotNull(ValidationUtils.validateEmail("not-an-email"))
        assertNotNull(ValidationUtils.validateEmail("user@domain"))
        assertNotNull(ValidationUtils.validateEmail(""))
    }

    @Test
    fun validatePhone_validatesDigitCount() {
        assertNull(ValidationUtils.validatePhone("+91 98765 43210"))
        assertNull(ValidationUtils.validatePhone("555-0199"))
        assertNotNull(ValidationUtils.validatePhone("12345"))
        assertNotNull(ValidationUtils.validatePhone(""))
    }

    @Test
    fun validatePassword_requiresLengthAndAlphanumeric() {
        assertNull(ValidationUtils.validatePassword("Safe2026"))
        assertNotNull(ValidationUtils.validatePassword("12345"))
        assertNotNull(ValidationUtils.validatePassword("abcdef"))
        assertNotNull(ValidationUtils.validatePassword("123456"))
    }

    @Test
    fun validateConfirmPassword_matchesExactPassword() {
        assertNull(ValidationUtils.validateConfirmPassword("Safe2026", "Safe2026"))
        assertNotNull(ValidationUtils.validateConfirmPassword("Safe2026", "Different1"))
    }

    @Test
    fun normalizeAndMaskPhone_behavesPredictably() {
        assertEquals("+919876543210", ValidationUtils.normalizePhoneNumber("+91 (987) 654-3210"))
        assertEquals("******3210", ValidationUtils.maskPhone("9876543210"))
    }
}
