package io.github.ricolehn.wizarr.data

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.data.net.Networks
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class NetworksTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val networks = Networks(app)
    private val android = shadowOf(app.getSystemService(ConnectivityManager::class.java)).networkCallbacks.single()

    private val wifi = ShadowNetwork.newInstance(1)
    private val mobile = ShadowNetwork.newInstance(2)

    private fun arrive(network: Network, blocked: Boolean = false) {
        android.onAvailable(network)
        android.onBlockedStatusChanged(network, blocked)
    }

    @Test
    fun countsEveryNetworkOnce() {
        assertEquals(0, networks.arrivals.value)
        arrive(wifi)
        assertEquals(1, networks.arrivals.value)
        android.onBlockedStatusChanged(wifi, false)
        assertEquals(1, networks.arrivals.value)

        arrive(mobile)
        assertEquals(2, networks.arrivals.value)

        android.onLost(mobile)
        assertEquals(2, networks.arrivals.value)
        arrive(mobile)
        assertEquals(3, networks.arrivals.value)
    }

    @Test
    fun aNetworkThatMayNotBeUsedDoesNotCount() {
        arrive(wifi, blocked = true)
        assertEquals(0, networks.arrivals.value)

        android.onBlockedStatusChanged(wifi, false)
        assertEquals(1, networks.arrivals.value)
        android.onBlockedStatusChanged(wifi, true)
        android.onBlockedStatusChanged(wifi, false)
        assertEquals(2, networks.arrivals.value)
    }
}
