package com.amtel.autorecharge.presentation.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountFormValidationTest {

    @Test
    fun `valid email and password pass`() {
        val errors = AccountFormValidation.signIn("operator@example.com", "secret")

        assertFalse(errors.hasErrors)
        assertNull(errors.identifier)
        assertNull(errors.password)
    }

    @Test
    fun `valid username and password pass`() {
        assertFalse(AccountFormValidation.signIn("operator", "secret").hasErrors)
    }

    @Test
    fun `empty sign-in fields report inline errors`() {
        val errors = AccountFormValidation.signIn("", "")

        assertTrue(errors.hasErrors)
        assertNotNull(errors.identifier)
        assertNotNull(errors.password)
    }

    @Test
    fun `invalid email is rejected`() {
        assertNotNull(AccountFormValidation.signIn("operator@", "secret").identifier)
    }

    @Test
    fun `username with spaces is rejected`() {
        assertNotNull(AccountFormValidation.signIn("oper ator", "secret").identifier)
    }

    @Test
    fun `password change requires ten characters`() {
        val errors = AccountFormValidation.passwordChange("initial", "short", "short")

        assertEquals("Use at least 10 characters", errors.new)
    }

    @Test
    fun `password change reports mismatch`() {
        val errors = AccountFormValidation.passwordChange("initial", "longenough1", "different1")

        assertEquals("Passwords do not match", errors.confirm)
        assertNull(errors.new)
    }

    @Test
    fun `valid password change passes`() {
        val errors = AccountFormValidation.passwordChange("initial", "longenough1", "longenough1")

        assertFalse(errors.hasErrors)
    }

    @Test
    fun `empty password change fields report inline errors`() {
        val errors = AccountFormValidation.passwordChange("", "", "")

        assertNotNull(errors.current)
        assertNotNull(errors.new)
        assertNotNull(errors.confirm)
    }
}
