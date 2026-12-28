package io.github.ricolehn.wizarr.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.Probe
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ProbeTest {
    private fun find(input: String, client: OkHttpClient = baseHttpClient()): Probe.Outcome = runBlocking {
        Probe(client, ApplicationProvider.getApplicationContext()).find(input)
    }

    private fun wizarr(vararg others: Pair<String, MockResponse>) =
        MockWebServer().apply {
            dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val path = request.url.encodedPath
                        return others.firstOrNull { it.first == path }?.second ?: answers[path] ?: MockResponse(code = 404)
                    }
                }
        }

    @Test
    fun findsAnOpenAddress() {
        wizarr().use { server ->
            server.start(LOOPBACK, 0)
            assertEquals("http://127.0.0.1:${server.port}/", (find("127.0.0.1:${server.port}") as Probe.Outcome.Found).base.toString())
        }
    }

    @Test
    fun findsAnEncryptedAddress() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("127.0.0.1").build()
        val ours = HandshakeCertificates.Builder().heldCertificate(certificate).build()
        val theirs = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        wizarr().use { server ->
            server.useHttps(ours.sslSocketFactory())
            server.start(LOOPBACK, 0)
            val trusting = baseHttpClient().newBuilder().sslSocketFactory(theirs.sslSocketFactory(), theirs.trustManager).build()
            assertEquals("https://127.0.0.1:${server.port}/", (find("127.0.0.1:${server.port}", trusting) as Probe.Outcome.Found).base.toString())

            val failure = (find("127.0.0.1:${server.port}") as Probe.Outcome.Failed).failure
            assertEquals(ApiFailure.Offline.Kind.Certificate, (failure as ApiFailure.Offline).kind)
        }
    }

    @Test
    fun doesNotWaitForASilentAddress() {
        ServerSocket(0, 50, LOOPBACK).use { server ->
            val open = mutableListOf<Socket>()
            thread(isDaemon = true) {
                runCatching { while (true) server.accept().also { open += it }.let { thread(isDaemon = true) { speakOnlyHttp(it) } } }
            }
            val start = System.nanoTime()
            assertTrue(find("127.0.0.1:${server.localPort}") is Probe.Outcome.Found)
            assertTrue("took too long", System.nanoTime() - start < 8_000_000_000L)
            open.toList().forEach { it.close() }
        }
    }

    private fun speakOnlyHttp(socket: Socket) {
        val input = socket.getInputStream().buffered()
        input.mark(1)
        if (input.read() == TLS_HANDSHAKE) return
        input.reset()
        val lines = input.bufferedReader().lineSequence().takeWhile { it.isNotEmpty() }.toList()
        val answer = answers[lines.first().split(' ')[1]] ?: MockResponse(code = 404)
        val body = if (answer.code == 401) UNAUTHORIZED else HEALTHY
        socket.getOutputStream().run {
            write("HTTP/1.1 ${answer.code} Answer\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
            flush()
        }
        socket.close()
    }

    @Test
    fun knowsWhenSomethingElseAnswers() {
        wizarr("/api/status" to MockResponse(body = "<html>Router</html>")).use { server ->
            server.start(LOOPBACK, 0)
            assertTrue(find("http://127.0.0.1:${server.port}") is Probe.Outcome.NotWizarr)
        }
    }

    @Test
    fun knowsWhenTheSetupIsNotFinished() {
        val redirect = MockResponse.Builder().code(302).setHeader("Location", "/setup/").build()
        wizarr("/health" to redirect, "/setup/" to MockResponse(body = "<html>Setup</html>")).use { server ->
            server.start(LOOPBACK, 0)
            assertTrue(find("http://127.0.0.1:${server.port}") is Probe.Outcome.NotSetUp)
        }
    }

    @Test
    fun knowsWhenNobodyIsThere() {
        val free = ServerSocket(0, 1, LOOPBACK).use { it.localPort }
        val failure = (find("127.0.0.1:$free") as Probe.Outcome.Failed).failure
        assertEquals(ApiFailure.Offline.Kind.Unreachable, (failure as ApiFailure.Offline).kind)
    }

    @Test
    fun knowsWhatIsNoAddress() = assertEquals(Probe.Outcome.BadAddress, find("my server"))

    private companion object {
        val LOOPBACK: InetAddress = InetAddress.getByName("127.0.0.1")
        const val TLS_HANDSHAKE = 0x16
        const val UNAUTHORIZED = """{"error":"Unauthorized"}"""
        const val HEALTHY = """{"status":"ok"}"""
        val answers = mapOf("/api/status" to MockResponse(code = 401, body = UNAUTHORIZED), "/health" to MockResponse(body = HEALTHY))
    }
}
