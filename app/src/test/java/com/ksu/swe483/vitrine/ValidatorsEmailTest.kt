package com.ksu.swe483.vitrine

import com.ksu.swe483.vitrine.util.Validators
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ValidatorsEmailTest {
    @Test fun valid() = assertTrue(Validators.isValidEmail("customer01@ksu.edu.sa"))
    @Test fun empty() = assertFalse(Validators.isValidEmail(""))
    @Test fun blank() = assertFalse(Validators.isValidEmail("   "))
    @Test fun no_at() = assertFalse(Validators.isValidEmail("abc"))
    @Test fun no_domain() = assertFalse(Validators.isValidEmail("a@"))
    @Test fun no_local() = assertFalse(Validators.isValidEmail("@b.com"))
    @Test fun space_inside() = assertFalse(Validators.isValidEmail("a b@c.com"))
}
