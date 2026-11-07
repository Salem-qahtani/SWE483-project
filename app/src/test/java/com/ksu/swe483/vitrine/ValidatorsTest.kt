package com.ksu.swe483.vitrine

import com.ksu.swe483.vitrine.util.Validators
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {
    @Test fun valid_phones() {
        listOf("+966501234567", "0501234567", "050 123 4567", "050-123-4567").forEach {
            assertTrue(it, Validators.isValidPhone(it))
        }
    }

    @Test fun invalid_phones() {
        listOf("12345", "abc", "", "+9665012345678901", "05012345a7", "++966501234567").forEach {
            assertFalse(it, Validators.isValidPhone(it))
        }
    }

    @Test fun phone_length_boundaries() {
        assertTrue(Validators.isValidPhone("123456789"))
        assertFalse(Validators.isValidPhone("12345678"))
        assertTrue(Validators.isValidPhone("123456789012345"))
        assertFalse(Validators.isValidPhone("1234567890123456"))
    }

    @Test fun password_boundary() {
        assertFalse(Validators.isValidPassword(""))
        assertFalse(Validators.isValidPassword("12345"))
        assertTrue(Validators.isValidPassword("123456"))
        assertTrue(Validators.isValidPassword("1234567"))
    }
}
