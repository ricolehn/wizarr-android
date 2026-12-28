package io.github.ricolehn.wizarr.data

import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.LocalNetworkGuard
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import io.github.ricolehn.wizarr.data.net.fetch
import java.io.IOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Interceptor
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkGuardTest {
    private fun fails(url: String, blocked: Boolean, granted: Boolean, with: IOException): ApiFailure =
        runBlocking {
            val network = Interceptor { throw with }
            val client = baseHttpClient(LocalNetworkGuard({ blocked }, { granted }), network)
            runCatching { client.fetch(Request.Builder().url(url).build()) }.exceptionOrNull() as ApiFailure
        }

    private val ApiFailure.kind
        get() = (this as? ApiFailure.Offline)?.kind

    @Test
    fun doesNotEvenTryWithoutThePermission() {
        val failure = fails(HOME, blocked = true, granted = false, AssertionError("tried").let(::IOException))
        assertTrue(failure is ApiFailure.LocalNetworkBlocked)
    }

    @Test
    fun namesThePermissionWhenItWasTheReason() {
        assertTrue(fails(HOME, blocked = false, granted = false, SocketTimeoutException()) is ApiFailure.LocalNetworkBlocked)
        assertEquals(ApiFailure.Offline.Kind.Timeout, fails(HOME, blocked = false, granted = true, SocketTimeoutException()).kind)
        assertEquals(ApiFailure.Offline.Kind.Timeout, fails(PUBLIC, blocked = false, granted = false, SocketTimeoutException()).kind)

        assertEquals(ApiFailure.Offline.Kind.Certificate, fails(HOME, blocked = false, granted = false, SSLHandshakeException("")).kind)
    }

    @Test
    fun staysOutOfTheWayOtherwise() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse(body = "hello"))
            server.start()
            val client = baseHttpClient(LocalNetworkGuard({ false }, { false }))
            assertEquals("hello", client.fetch(Request.Builder().url(server.url("/")).build()).body)
        }
    }

    private companion object {
        const val HOME = "http://192.168.1.20:5690/"
        const val PUBLIC = "http://192.0.2.1/"
    }
}
