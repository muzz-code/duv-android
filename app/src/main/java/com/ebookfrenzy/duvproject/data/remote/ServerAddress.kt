package com.ebookfrenzy.duvproject.data.remote

import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Where the backend is, for test builds that reach it through a Cloudflare quick tunnel. The tunnel's address changes
 * every time it restarts, so instead of a new build each time the app reads the current address from a small JSON file
 * ([configUrl], a GitHub gist: `{"apiBaseUrl": "https://….trycloudflare.com/"}`) and remembers it.
 *
 * With no [configUrl] (release builds, or a machine without `duvServerConfigUrl`) it always uses [fallback].
 */
class ServerAddress(
    private val configUrl: String,
    fallback: String,
    private val store: Store,
    private val lookupClient: OkHttpClient,
    private val gson: Gson = Gson(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Remembers the last address found, so the app starts on it without waiting for the gist. */
    interface Store {
        fun get(): String?
        fun set(value: String)
    }

    val enabled: Boolean get() = configUrl.isNotBlank()

    private val fallbackUrl: HttpUrl = requireNotNull(fallback.toHttpUrlOrNull()) { "Bad API base URL: $fallback" }

    @Volatile
    var current: HttpUrl = store.get()?.toHttpUrlOrNull()?.takeIf { enabled } ?: fallbackUrl
        private set

    private var lastLookup = Long.MIN_VALUE / 2

    /**
     * Reads the address from the gist. Returns true when it differs from [current] (which is then updated).
     * Runs at most once every [MIN_LOOKUP_GAP_MS], so a dead server doesn't cause a lookup per request.
     */
    @Synchronized
    fun refresh(): Boolean {
        if (!enabled || clock() - lastLookup < MIN_LOOKUP_GAP_MS) return false
        lastLookup = clock()
        val found = try {
            // The query string gets past GitHub's few-minute cache of raw gist files.
            val request = Request.Builder().url("$configUrl?t=${clock()}").build()
            lookupClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                parse(response.body?.string().orEmpty())
            }
        } catch (e: IOException) {
            null
        } ?: return false
        if (found == current) return false
        current = found
        store.set(found.toString())
        return true
    }

    private fun parse(json: String): HttpUrl? = try {
        gson.fromJson(json, JsonObject::class.java)?.get("apiBaseUrl")?.asString?.toHttpUrlOrNull()
    } catch (e: RuntimeException) {
        null
    }

    /** Sends each request to [current]; if the server can't be reached there, looks the address up again and retries once. */
    class RewriteInterceptor(private val address: ServerAddress) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            if (!address.enabled) return chain.proceed(original)
            val tried = address.current
            // Worth one more go if the address has changed since this request left (another request or the start-up
            // lookup may have found the new one already), or if looking it up now finds a new one.
            fun newAddress() = address.current != tried || address.refresh()
            val response = try {
                chain.proceed(original.pointedAt(tried))
            } catch (e: IOException) {
                if (newAddress()) return chain.proceed(original.pointedAt(address.current))
                throw e
            }
            if (response.code in TUNNEL_DOWN && newAddress()) {
                response.close()
                return chain.proceed(original.pointedAt(address.current))
            }
            return response
        }

        private fun Request.pointedAt(base: HttpUrl): Request = newBuilder()
            .url(url.newBuilder().scheme(base.scheme).host(base.host).port(base.port).build())
            .build()
    }

    companion object {
        const val MIN_LOOKUP_GAP_MS = 10_000L

        /** Cloudflare's answers when nothing is behind the tunnel any more (530 = tunnel gone, 502 = origin down). */
        private val TUNNEL_DOWN = setOf(502, 530)
    }
}
