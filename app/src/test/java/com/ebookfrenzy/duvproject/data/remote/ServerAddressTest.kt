package com.ebookfrenzy.duvproject.data.remote

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ServerAddressTest {

    private val gist = MockWebServer()
    private val oldServer = MockWebServer()
    private val newServer = MockWebServer()
    private val saved = mutableListOf<String>()
    private var now = 0L

    private val store = object : ServerAddress.Store {
        override fun get(): String? = saved.lastOrNull()
        override fun set(value: String) { saved += value }
    }

    @Before fun start() { gist.start(); oldServer.start(); newServer.start() }

    @After fun stop() { gist.shutdown(); oldServer.shutdown(); newServer.shutdown() }

    private fun address(configUrl: String = gist.url("/duv-server.json").toString()) =
        ServerAddress(configUrl, oldServer.url("/").toString(), store, OkHttpClient(), clock = { now })

    private fun gistSays(url: String) = gist.enqueue(MockResponse().setBody("""{"apiBaseUrl": "$url"}"""))

    private fun client(address: ServerAddress) =
        OkHttpClient.Builder().addInterceptor(ServerAddress.RewriteInterceptor(address)).build()

    @Test
    fun `follows the address in the gist and remembers it`() {
        val address = address()
        gistSays(newServer.url("/").toString())

        assertTrue(address.refresh())
        assertEquals(newServer.url("/"), address.current)
        assertEquals(listOf(newServer.url("/").toString()), saved)
        // A new start begins on the remembered address.
        assertEquals(newServer.url("/"), address().current)
    }

    @Test
    fun `when the tunnel is gone it looks the address up again and retries`() {
        val address = address()
        oldServer.enqueue(MockResponse().setResponseCode(530))
        gistSays(newServer.url("/").toString())
        newServer.enqueue(MockResponse().setBody("ok"))

        val response = client(address).newCall(Request.Builder().url(oldServer.url("/api/v1/users/me")).build()).execute()

        assertEquals(200, response.code)
        assertEquals("/api/v1/users/me", newServer.takeRequest().path)
    }

    @Test
    fun `a request that left before the address changed retries on the new one`() {
        val address = address()
        gistSays(newServer.url("/").toString())
        // The request goes to the old address; meanwhile (here: while the old server answers) the address is found.
        oldServer.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                address.refresh()
                return MockResponse().setResponseCode(530)
            }
        }
        newServer.enqueue(MockResponse().setBody("ok"))

        val response = client(address).newCall(Request.Builder().url(oldServer.url("/api/v1/events")).build()).execute()

        assertEquals(200, response.code)
        assertEquals(1, gist.requestCount) // no second lookup: the address was already known
    }

    @Test
    fun `the gist is not read again within the minimum gap`() {
        val address = address()
        gistSays(newServer.url("/").toString())
        assertTrue(address.refresh())
        now += ServerAddress.MIN_LOOKUP_GAP_MS - 1
        assertFalse(address.refresh())
        assertEquals(1, gist.requestCount)
    }

    @Test
    fun `a broken gist keeps the current address`() {
        val address = address()
        gist.enqueue(MockResponse().setBody("not json"))
        assertFalse(address.refresh())
        assertEquals(oldServer.url("/"), address.current)
    }

    @Test
    fun `without a gist it always uses the built-in address`() {
        saved += newServer.url("/").toString()
        val address = address(configUrl = "")
        assertFalse(address.enabled)
        assertEquals(oldServer.url("/"), address.current)
        assertFalse(address.refresh())
    }
}
