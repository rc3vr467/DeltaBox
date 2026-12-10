package io.nekohasekai.sagernet.wgtunnel

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.wgtunnel.backend.system.NetworkMonitor
import com.wgtunnel.backend.system.NetworkSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * DeltaBox's implementation of com.wgtunnel:backend's NetworkMonitor interface, which the
 * standalone WireGuard engine (TunnelBackend) needs for two things only:
 *   - UnderlayNetworkSynchronizer reads networkState.value?.network (the plain android.net.Network)
 *     to tell DNS queries, protect()/bind-to-network calls, etc. which underlying network
 *     (Wi-Fi/mobile data, never our own VPN) to use.
 *   - EndpointResolver/SystemDnsResolver read it the same way to resolve a WireGuard peer's
 *     domain before the tunnel exists.
 *
 * This deliberately does not reuse WG Tunnel's own AndroidNetworkMonitor (in its
 * `networkmonitor` Gradle module): that class implements a different, unpublished local
 * interface (com.zaneschepke.networkmonitor.NetworkMonitor) built for WG Tunnel's own UI
 * (SSID/BSSID display, Shizuku-based legacy Wi-Fi detection, captive portal heuristics,
 * trusted-network rules) - none of which com.wgtunnel:backend's NetworkMonitor interface
 * needs. Pulling in ~1800 lines of that plus its Shizuku/location-permission dependencies
 * just to satisfy a four-field data class would be a large, unrelated surface to maintain.
 * This listens directly to ConnectivityManager instead, the same way DeltaBox's own
 * DefaultNetworkListener.kt already does for sing-box.
 */
class DeltaBoxNetworkMonitor(context: Context) : NetworkMonitor {

    private val connectivity =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _networkState = MutableStateFlow<NetworkSnapshot?>(null)
    override val networkState: StateFlow<NetworkSnapshot?> = _networkState.asStateFlow()

    private val callback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                publish(network, connectivity.getNetworkCapabilities(network), connectivity.getLinkProperties(network))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                publish(network, networkCapabilities, connectivity.getLinkProperties(network))
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                publish(network, connectivity.getNetworkCapabilities(network), linkProperties)
            }

            override fun onLost(network: Network) {
                // Only clear if this was the network we were reporting; onLost can fire for a
                // network that onAvailable/onCapabilitiesChanged never actually published (e.g.
                // a non-default network this callback was never really tracking as current).
                if (_networkState.value?.network == network) {
                    _networkState.value = null
                }
            }
        }

    init {
        // Mirrors sing-box's own split here (see DefaultNetworkListener.kt): a network that is
        // merely usable (has internet) is not necessarily the *default* route, but for this
        // engine's purposes (DNS/bind-to-network before any of our own tunnels exist) the
        // default network is exactly what's wanted, so registerDefaultNetworkCallback is used
        // rather than a general NetworkRequest.
        connectivity.registerDefaultNetworkCallback(callback)
    }

    private fun publish(
        network: Network,
        capabilities: NetworkCapabilities?,
        linkProperties: LinkProperties?,
    ) {
        // NetworkSnapshot.hasIpv6 is a non-null Boolean, but linkProperties (and thus
        // linkAddresses) can be null before the system has reported any for this network -
        // treat "no link properties yet" the same as "no IPv6 address seen yet": false.
        val hasIpv6 = linkProperties?.linkAddresses?.any { it.address is java.net.Inet6Address } ?: false
        val isUsable = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true ||
            capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        _networkState.value =
            NetworkSnapshot(
                key = network.toString(),
                hasIpv6 = hasIpv6,
                isUsable = isUsable,
                network = network,
            )
    }

    fun unregister() {
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
            // Already unregistered (e.g. called twice, or the callback was never accepted) -
            // nothing further to clean up either way.
        }
    }
}
