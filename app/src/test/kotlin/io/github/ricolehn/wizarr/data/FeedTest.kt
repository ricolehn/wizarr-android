package io.github.ricolehn.wizarr.data

import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.repo.Feed
import java.net.UnknownHostException
import java.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedTest {
    private var error: Exception? = null
    private val attempts = mutableListOf<Double>()
    private val networks = MutableStateFlow(0)

    private fun TestScope.feed() =
        Feed(backgroundScope) {
            attempts += currentTime / 1000.0
            error?.let { throw it }
            "ok"
        }

    private fun TestScope.collectLive(feed: Feed<String>) =
        backgroundScope.launch { feed.live(Duration.ofMinutes(1), networks).collect {} }

    @Test
    fun retriesWithBackoffOnNetworkFailure() = runTest {
        val feed = feed()
        error = UnknownHostException("wizarr.example.com")
        collectLive(feed)
        advanceTimeBy(10.minutes)
        assertTrue(feed.state.value.failure is ApiFailure.Offline)
        assertEquals(listOf(0.0, 5.0, 15.0, 35.0, 75.0, 155.0, 315.0), attempts.take(7))

        error = null
        advanceTimeBy(4.minutes)
        assertNull(feed.state.value.failure)
        assertEquals("ok", feed.state.value.value)
    }

    @Test
    fun retriesImmediatelyOnNetworkChange() = runTest {
        val feed = feed()
        error = UnknownHostException("wizarr.example.com")
        collectLive(feed)
        advanceTimeBy(10.minutes)
        attempts.clear()

        error = null
        networks.value++
        runCurrent()
        assertEquals(1, attempts.size)
        assertNull(feed.state.value.failure)

        networks.value++
        advanceTimeBy(30.seconds)
        assertEquals(1, attempts.size)
    }

    @Test
    fun waitsFullBackoffOnAuthFailure() = runTest {
        val feed = feed()
        error = ApiFailure.Unauthorized()
        collectLive(feed)
        advanceTimeBy(2.minutes)
        assertEquals(listOf(0.0), attempts)
        advanceTimeBy(2.minutes)
        assertEquals(listOf(0.0, 180.0), attempts)
    }
}
