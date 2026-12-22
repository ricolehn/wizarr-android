package io.github.ricolehn.wizarr.data.net

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import javax.net.ssl.SSLException
import okhttp3.Interceptor
import okhttp3.Response

object LocalNetwork {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val FIRST_SDK = 37

    val enforced: Boolean
        get() = Build.VERSION.SDK_INT >= FIRST_SDK

    fun granted(context: Context): Boolean =
        !enforced || context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun blocks(context: Context, host: String): Boolean = !granted(context) && looksLocal(host) && !throughVpn(context)

    fun throughVpn(context: Context): Boolean {
        val networks = context.getSystemService(ConnectivityManager::class.java)
        return networks.getNetworkCapabilities(networks.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }

    fun looksLocal(host: String): Boolean {
        val name = host.trim('[', ']').lowercase().trimEnd('.')
        if (LOCAL_SUFFIXES.any { name.endsWith(it) }) return true
        if (isLiteral(name)) return runCatching { isLocal(InetAddress.getByName(name)) }.getOrDefault(false)
        return '.' !in name && name != "localhost"
    }

    fun resolvesLocal(host: String): Boolean =
        looksLocal(host) || runCatching { InetAddress.getAllByName(host).any(::isLocal) }.getOrDefault(false)

    fun isLocal(address: InetAddress): Boolean {
        if (address.isLoopbackAddress) return false
        if (address.isSiteLocalAddress || address.isLinkLocalAddress || address.isMulticastAddress) return true
        val bytes = address.address
        return when (address) {
            is Inet4Address -> {
                val first = bytes[0].toInt() and 0xFF
                val second = bytes[1].toInt() and 0xFF
                first == 100 && second in 64..127
            }
            is Inet6Address -> bytes[0].toInt() and 0xFE == 0xFC
            else -> false
        }
    }

    private fun isLiteral(name: String) = ':' in name || name.matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))

    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home", ".internal", ".home.arpa", ".localdomain", ".fritz.box")
}

class LocalNetworkGuard(

    private val blocks: (String) -> Boolean,
    private val granted: () -> Boolean,
) : Interceptor {
    constructor(context: Context) : this({ LocalNetwork.blocks(context, it) }, { LocalNetwork.granted(context) })

    override fun intercept(chain: Interceptor.Chain): Response {
        val host = chain.request().url.host
        if (blocks(host)) throw ApiFailure.LocalNetworkBlocked()
        return try {
            chain.proceed(chain.request())
        } catch (error: IOException) {

            val connected = error is SSLException || chain.call().isCanceled()
            throw if (!connected && !granted() && LocalNetwork.resolvesLocal(host)) ApiFailure.LocalNetworkBlocked() else error
        }
    }
}
