package com.example.sharedexpenses

import com.example.sharedexpenses.domain.Validation
import com.example.sharedexpenses.domain.validateProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Inline validation for log in / create profile / edit profile (S-02, S-03, S-16). */
class ValidationTest {

    @Test
    fun email() {
        assertTrue(Validation.isValidEmail("alex@example.com"))
        assertTrue(Validation.isValidEmail("  alex@example.com  "))
        assertFalse(Validation.isValidEmail(""))
        assertFalse(Validation.isValidEmail("alex"))
        assertFalse(Validation.isValidEmail("alex@example"))
        assertFalse(Validation.isValidEmail("al ex@example.com"))
    }

    @Test
    fun phone() {
        assertTrue(Validation.isValidPhone("+45 12 34 56 78"))
        assertTrue(Validation.isValidPhone("12345678"))
        assertFalse(Validation.isValidPhone("1234"))
        assertFalse(Validation.isValidPhone("12ab5678"))
    }

    @Test
    fun nameAndPassword() {
        assertTrue(Validation.isValidName("Mia"))
        assertFalse(Validation.isValidName(" A "))
        assertTrue(Validation.isValidPassword("secret"))
        assertFalse(Validation.isValidPassword("12345"))
    }

    @Test
    fun registerForm_marksOnlyTheWrongFields() {
        val errors = validateProfile(name = "Mia Chen", email = "mia@", phone = "+45 33 44 55 66", password = "123")
        assertFalse(errors.name)
        assertTrue(errors.email)
        assertFalse(errors.phone)
        assertTrue(errors.password)
        assertTrue(errors.any)
    }

    @Test
    fun editProfileForm_hasNoPasswordField() {
        val errors = validateProfile(name = "Alex Morgan", email = "alex@example.com", phone = "+45 12 34 56 78")
        assertEquals(false, errors.any)
    }
}
