package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.local.TokenStore
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Adds "Authorization: Bearer <access token>" to every request except the public sign-in endpoints. Other /auth
 * endpoints (change-password, become-entertainer) need the token like any other call.
 */
class AuthInterceptor @Inject constructor(private val tokenStore: TokenStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = tokenStore.accessToken
        if (token == null || isPublic(request.url.encodedPath)) {
            return chain.proceed(request)
        }
        return chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
    }

    companion object {
        /** The backend's public auth endpoints (SecurityConfig.PUBLIC_PATHS). */
        private val PUBLIC_AUTH_PATHS = setOf(
            "register", "login", "google", "refresh", "logout", "forgot-password", "reset-password",
        ).map { "/api/v1/auth/$it" }.toSet()

        fun isPublic(path: String): Boolean = path in PUBLIC_AUTH_PATHS
    }
}
