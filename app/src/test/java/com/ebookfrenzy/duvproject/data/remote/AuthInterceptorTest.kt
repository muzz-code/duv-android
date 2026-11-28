package com.ebookfrenzy.duvproject.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthInterceptorTest {

    @Test
    fun `only the sign-in endpoints go without the token`() {
        listOf("login", "register", "google", "refresh", "logout", "forgot-password", "reset-password").forEach {
            assertTrue(it, AuthInterceptor.isPublic("/api/v1/auth/$it"))
        }
        // These need the signed-in user's token.
        assertFalse(AuthInterceptor.isPublic("/api/v1/auth/change-password"))
        assertFalse(AuthInterceptor.isPublic("/api/v1/auth/become-entertainer"))
        assertFalse(AuthInterceptor.isPublic("/api/v1/users/me"))
    }
}
