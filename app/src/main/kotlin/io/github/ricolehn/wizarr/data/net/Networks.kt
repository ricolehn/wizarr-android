package io.github.ricolehn.wizarr.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class Networks(context: Context) {
    private val count = MutableStateFlow(0)
    val arrivals: StateFlow<Int> = count.asStateFlow()

    private var usable: Network? = null

    init {
        try {
            context.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(Callback())
        } catch (_: RuntimeException) {

        }
    }

    private inner class Callback : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) use(network)
        }

        override fun onBlockedStatusChanged(network: Network, blocked: Boolean) = use(network.takeUnless { blocked })

        override fun onLost(network: Network) = use(null)
    }

    private fun use(network: Network?) {
        if (network != null && network != usable) count.update { it + 1 }
        usable = network
    }
}
