package io.nekohasekai.sagernet.wgtunnel

import com.wgtunnel.backend.Backend
import com.wgtunnel.backend.Tunnel
import com.wgtunnel.backend.TunnelBackend
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.model.dns.TunnelDnsConfig
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.ConfigParseException
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.fmt.wireguard.toConfText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Starts/stops a WireGuard profile through WG Tunnel's standalone TunnelBackend engine, as a
 * sibling to ProxyInstance/BoxInstance (which still handle every non-WireGuard profile through
 * sing-box, unchanged). See BaseService.kt's branch in onStartCommand for where this is picked
 * instead of ProxyInstance.
 *
 * Deliberately not a BoxInstance subclass: BoxInstance's whole shape (buildConfig() returning
 * sing-box JSON, loadConfig() handing that JSON to Libcore.newSingBoxInstance) doesn't apply
 * here - there is no sing-box core, box instance, or JSON config at all on this path. This class
 * instead speaks the standalone engine's own model (Config/Tunnel/BackendMode) end to end. Only
 * the bits of BaseService's state machine that genuinely don't care which engine is underneath
 * (traffic stats display, the persistent notification, start/stop lifecycle) are shared.
 */
class DeltaBoxWireGuardTunnelInstance(
    private val profile: ProxyEntity,
    private val scope: CoroutineScope,
    applicationProvider: DeltaBoxWireGuardProvider,
) {
    private val networkMonitor = DeltaBoxNetworkMonitor(applicationProvider.context)

    private val backend: Backend =
        TunnelBackend(
            scope = scope,
            applicationProvider = applicationProvider,
            networkMonitor = networkMonitor,
        )

    private val _tunnelState = MutableStateFlow<Tunnel.State>(Tunnel.State.Down)
    val tunnelState: StateFlow<Tunnel.State> = _tunnelState

    // Mirrors ProxyInstance.displayProfileName, read by BaseService.Binder.getProfileName() the
    // same way, for the UI's current-connection label.
    val displayProfileName: String = profile.displayName()

    private val tunnel =
        object : Tunnel {
            override val id: Int = profile.id.toInt()
            override val name: String = profile.displayName()
            override val isMetered: Boolean = true
            override val scriptsEnabled: Boolean = false

            // TODO: DeltaBox's own split-tunnel app allow/deny list (see BaseService.kt /
            // whichever VpnService.Builder call installs it for the sing-box path) isn't wired
            // in here yet. Until it is, a WireGuard profile started through this engine is
            // always full-device, ignoring the app's split-tunnel configuration regardless of
            // what the user set there. strictSplitTunnel only controls whether an
            // IncludedApplications/ExcludedApplications list this engine was given gets
            // installed on Android - it isn't itself that list, so flipping this alone won't
            // restore the feature.
            //
            // Now a real `override`: com.wgtunnel:backend 1.14.1's own Tunnel interface
            // genuinely declares this property (verified directly against the library source at
            // that exact tag, not just inferred from the official app) - unlike 1.2.0 (and the
            // similarly-numbered but much older 1.4.1, briefly and mistakenly used here before
            // this comment - see app/build.gradle.kts's own comment on that mix-up), where the
            // compiler itself said "strictSplitTunnel overrides nothing" because the Tunnel
            // interface at those versions predated this property entirely.
            override val strictSplitTunnel: Boolean = false

            // New in 1.14.1's Tunnel interface, for multihop (an entry tunnel chained in front of
            // this one): entryIpStrategy picks the entry hop's own endpoint address family, and
            // entryDynamicDnsRecovery enables DDNS-triggered reconnect for that entry hop
            // specifically. DeltaBox has no multihop/entry-tunnel concept at all - every
            // DeltaBoxWireGuardTunnelInstance is a single, standalone WireGuardBean - so there is
            // no separate entry hop whose settings could differ from this tunnel's own. Mirroring
            // the official app's own fallback for this exact "no entry tunnel" case
            // (TunnelConfig.toBackendTunnel's `entry: TunnelConfig? = null` ->
            // `entry?.backendIpStrategy() ?: ipStrategy` and `entry?.isDDNSTunnel == true`):
            // reuse this tunnel's own ipStrategy, and false for DDNS recovery.
            override val entryIpStrategy: Tunnel.IpStrategy get() = ipStrategy
            override val entryDynamicDnsRecovery: Boolean = false

            override val ipStrategy: Tunnel.IpStrategy = Tunnel.IpStrategy.PreferIpv6()
            override val features: Set<Tunnel.Feature> =
                setOf(
                    Tunnel.Feature.ActiveConfigMonitor(),
                    Tunnel.Feature.Recovery(seamlessRecovery = true, dynamicDnsRecovery = true),
                )

            override fun updateState(state: Tunnel.State) {
                _tunnelState.value = state
            }
        }

    /**
     * Parses the profile's WireGuardBean into this engine's Config and starts it as a full VPN
     * tunnel. Mirrors ProxyInstance.init()+BaseService's startProcesses() for the sing-box path,
     * but as one suspend call: TunnelBackend.start() already builds/owns the VpnService
     * lifecycle itself (see com.wgtunnel.backend.service.VpnService in the library), so there is
     * no separate "build config" step followed by a separate "start processes" step the way
     * BoxInstance/BaseService split those for sing-box.
     */
    suspend fun start(): Result<Unit> {
        val bean = profile.requireBean() as? WireGuardBean
            ?: return Result.failure(IllegalArgumentException("Not a WireGuardBean"))

        val config =
            try {
                Config.parseQuickString(bean.toConfText()).also { it.validate() }
            } catch (e: ConfigParseException) {
                return Result.failure(e)
            }

        // DeltaBox's existing remoteDns setting (see DataStore.kt) is reused here as this
        // engine's upstream DNS for domains visited once the tunnel is up - the same role
        // sing-box's own dns-remote server (detour: proxy) plays for its wireguard endpoint, per
        // the domain_resolver fix earlier in this conversation. "plain" (port 53) rather than
        // "doh"/"dot": DataStore.remoteDns is a bare IP (default "8.8.8.8"), not a URL, matching
        // what sing-box's own config builder assumes for this same setting elsewhere.
        val dnsConfig =
            TunnelDnsConfig(
                defaultTransport = "plain",
                upstream = listOf(DataStore.remoteDns),
            )

        return backend.start(tunnel = tunnel, mode = BackendMode.Vpn(config), tunnelDnsConfig = dnsConfig)
    }

    suspend fun stop(): Result<Unit> {
        val result = backend.stop(tunnel.id)
        networkMonitor.unregister()
        return result
    }
}
