package io.nekohasekai.sagernet.wgtunnel

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wgtunnel.backend.AndroidApplicationProvider
import com.wgtunnel.backend.Tunnel
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.state.BackendStatus
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.ui.MainActivity

/**
 * DeltaBox's minimal implementation of com.wgtunnel:backend's AndroidApplicationProvider.
 *
 * Deliberately much smaller than WG Tunnel's own AppProvider.kt: that class ties the
 * persistent notification to its own app's TunnelRepository/GeneralSettingRepository and a
 * multi-line, multi-tunnel, live-updates-aware notification builder. For a single-tunnel
 * WireGuard profile running alongside DeltaBox's existing sing-box-based notification (see
 * ServiceNotification.kt), a plain one-line status notification built directly from the
 * BackendStatus this call already receives is all that's needed, and reuses the same
 * "service-vpn"/"service-proxy" channels DeltaBox's own sing-box service already created in
 * SagerNet.updateNotificationChannels() rather than declaring new ones.
 */
class DeltaBoxWireGuardProvider(override val context: Context) : AndroidApplicationProvider {

    companion object {
        const val VPN_NOTIFICATION_ID = 11451
        const val PROXY_NOTIFICATION_ID = 11452
        private const val CHANNEL_VPN = "service-vpn"
        private const val CHANNEL_PROXY = "service-proxy"
    }

    override fun refreshStatusUi() {
        // No app widget/quick-settings tile reflects WireGuard-engine state specifically
        // (DeltaBox's existing QuickToggleShortcut tracks the sing-box BaseService instead), so
        // there is nothing further to refresh here beyond the persistent notification itself,
        // which the backend already rebuilds and re-posts on its own via
        // buildVpnPersistentNotification/buildProxyPersistentNotification.
    }

    override fun createVpnConfigurePendingIntent(context: Context): PendingIntent {
        return PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0,
        )
    }

    override val vpnNotificationId: Int = VPN_NOTIFICATION_ID
    override val proxyNotificationId: Int = PROXY_NOTIFICATION_ID

    override val vpnInitNotification: Notification
        get() = initNotification(CHANNEL_VPN, R.string.vpn_mode)

    override val proxyInitNotification: Notification
        get() = initNotification(CHANNEL_PROXY, R.string.proxy_mode)

    private fun initNotification(channel: String, kindRes: Int): Notification {
        return NotificationCompat.Builder(context, channel)
            .setContentTitle(context.getString(R.string.wgtunnel_initializing, context.getString(kindRes)))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSmallIcon(R.drawable.ic_service_active)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(createVpnConfigurePendingIntent(context))
            .build()
    }

    override suspend fun buildVpnPersistentNotification(status: BackendStatus): Notification {
        return buildPersistentNotification(CHANNEL_VPN, R.string.vpn_mode, status)
    }

    override suspend fun buildProxyPersistentNotification(status: BackendStatus): Notification {
        return buildPersistentNotification(CHANNEL_PROXY, R.string.proxy_mode, status)
    }

    private fun buildPersistentNotification(
        channel: String,
        kindRes: Int,
        status: BackendStatus,
    ): Notification {
        val active = status.activeTunnels.values.firstOrNull()
        val tunnelName = active?.tunnel?.name
        val stateText =
            when (active?.transportState) {
                is Tunnel.State.Up.Healthy -> context.getString(R.string.vpn_connected)
                is Tunnel.State.Up.HandshakeFailure -> context.getString(R.string.connection_test_fail)
                is Tunnel.State.Up -> context.getString(R.string.connecting)
                // Starting/Stopping are transitional states added in a newer wgtunnel release
                // than this `when` originally covered - both are mid-transition, same as the
                // generic Up (not-yet-Healthy) case just above, so they share its string.
                is Tunnel.State.Starting -> context.getString(R.string.connecting)
                is Tunnel.State.Stopping -> context.getString(R.string.connecting)
                Tunnel.State.Down, null -> context.getString(R.string.not_connected)
            }
        val title =
            if (tunnelName != null) {
                context.getString(R.string.wgtunnel_notification_title, tunnelName, stateText)
            } else {
                stateText
            }
        val lockdown =
            active?.mode is BackendMode.Proxy.KillSwitchPrimary || status.killSwitch.enabled
        val builder =
            NotificationCompat.Builder(context, channel)
                .setContentTitle(title)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setSmallIcon(R.drawable.ic_service_active)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(if (lockdown) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_LOW)
                .setContentIntent(createVpnConfigurePendingIntent(context))
        if (lockdown) {
            builder.setSubText(context.getString(R.string.wgtunnel_kill_switch_active))
        }
        val peers = active?.activeConfig?.peers.orEmpty()
        if (peers.isNotEmpty()) {
            val rx = peers.sumOf { it.rxBytes ?: 0L }
            val tx = peers.sumOf { it.txBytes ?: 0L }
            builder.setContentText(
                context.getString(
                    R.string.traffic,
                    android.text.format.Formatter.formatFileSize(context, tx),
                    android.text.format.Formatter.formatFileSize(context, rx),
                )
            )
        }
        return builder.build()
    }
}
