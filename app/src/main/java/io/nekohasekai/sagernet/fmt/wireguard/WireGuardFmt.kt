package io.nekohasekai.sagernet.fmt.wireguard

import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.Util
import moe.matsuri.nb4a.utils.listByLineOrComma

fun genReserved(anyStr: String): String {
    try {
        val list = anyStr.listByLineOrComma()
        val ba = ByteArray(3)
        if (list.size == 3) {
            list.forEachIndexed { index, s ->
                val i = s
                    .replace("[", "")
                    .replace("]", "")
                    .replace(" ", "")
                    .toIntOrNull() ?: return anyStr
                ba[index] = i.toByte()
            }
            return Util.b64EncodeOneLine(ba)
        } else {
            return anyStr
        }
    } catch (e: Exception) {
        return anyStr
    }
}

fun buildSingBoxOutboundWireguardBean(bean: WireGuardBean): SingBoxOptions.Outbound_WireGuardOptions {
    return SingBoxOptions.Outbound_WireGuardOptions().apply {
        type = "wireguard"
        server = bean.serverAddress
        server_port = bean.serverPort
        local_address = bean.localAddress.listByLineOrComma()
        private_key = bean.privateKey
        peer_public_key = bean.peerPublicKey
        pre_shared_key = bean.peerPreSharedKey
        mtu = bean.mtu
        if (bean.reserved.isNotBlank()) reserved = genReserved(bean.reserved)

        // AmneziaWG obfuscation. Only emitted when actually set (non-zero /
        // non-blank), so an ordinary WireGuard bean produces the exact same
        // outbound JSON as before this feature existed (sing-box's
        // option.WireGuardEndpointOptions fields are all `omitempty`).
        if (bean.jc != 0) jc = bean.jc
        if (bean.jmin != 0) jmin = bean.jmin
        if (bean.jmax != 0) jmax = bean.jmax
        if (bean.s1 != 0) s1 = bean.s1
        if (bean.s2 != 0) s2 = bean.s2
        if (bean.s3 != 0) s3 = bean.s3
        if (bean.s4 != 0) s4 = bean.s4
        if (bean.h1.isNotBlank()) h1 = bean.h1
        if (bean.h2.isNotBlank()) h2 = bean.h2
        if (bean.h3.isNotBlank()) h3 = bean.h3
        if (bean.h4.isNotBlank()) h4 = bean.h4
        if (bean.headerProtectionKey.isNotBlank()) header_protection_key = bean.headerProtectionKey
        if (bean.i1.isNotBlank()) i1 = bean.i1
        if (bean.i2.isNotBlank()) i2 = bean.i2
        if (bean.i3.isNotBlank()) i3 = bean.i3
        if (bean.i4.isNotBlank()) i4 = bean.i4
        if (bean.i5.isNotBlank()) i5 = bean.i5
    }
}

/**
 * Renders a WireGuardBean as standard WireGuard .conf text (INI-style [Interface]/[Peer]
 * sections), for the standalone WG Tunnel engine's Config.parseQuickString(), instead of
 * buildSingBoxOutboundWireguardBean's sing-box JSON above.
 *
 * Notably absent: `bean.reserved`. That field is sing-box's own DPI-evasion trick (3 extra
 * bytes folded into the handshake header) - not part of the WireGuard or AmneziaWG protocol
 * itself, and not something WG Tunnel's engine (or any other standard WireGuard client)
 * implements. A profile with it set simply connects without that extra obfuscation once run
 * through this engine; every other field, including the full set of real AmneziaWG 3.0+
 * obfuscation parameters below, carries over.
 *
 * DNS is deliberately left out of [Interface]: this engine resolves/hijacks DNS itself (see
 * DeltaBoxWireGuardTunnelInstance's dnsServers wiring), the same way sing-box's own wireguard
 * endpoint doesn't read a DNS line from its bean either - that line only matters to wg-quick's
 * shell script, which neither engine runs.
 */
fun WireGuardBean.toConfText(): String {
    val sb = StringBuilder()
    sb.append("[Interface]\n")
    sb.append("PrivateKey = ").append(privateKey).append('\n')
    if (!localAddress.isNullOrBlank()) {
        sb.append("Address = ").append(localAddress.listByLineOrComma().joinToString(", ")).append('\n')
    }
    if (mtu != null && mtu != 0) {
        sb.append("MTU = ").append(mtu).append('\n')
    }
    // AmneziaWG obfuscation, same "only emit if actually set" rule as the sing-box JSON
    // builder above, and the same key spelling Config.parseQuickString's INI_PARAM_MAP expects
    // (Jc, Jmin, Jmax, S1-S4, H1-H4, I1-I5, HeaderProtectionKey - see
    // com.wgtunnel.parser.InterfaceSection).
    if (jc != 0) sb.append("Jc = ").append(jc).append('\n')
    if (jmin != 0) sb.append("Jmin = ").append(jmin).append('\n')
    if (jmax != 0) sb.append("Jmax = ").append(jmax).append('\n')
    if (s1 != 0) sb.append("S1 = ").append(s1).append('\n')
    if (s2 != 0) sb.append("S2 = ").append(s2).append('\n')
    if (s3 != 0) sb.append("S3 = ").append(s3).append('\n')
    if (s4 != 0) sb.append("S4 = ").append(s4).append('\n')
    if (h1.isNotBlank()) sb.append("H1 = ").append(h1).append('\n')
    if (h2.isNotBlank()) sb.append("H2 = ").append(h2).append('\n')
    if (h3.isNotBlank()) sb.append("H3 = ").append(h3).append('\n')
    if (h4.isNotBlank()) sb.append("H4 = ").append(h4).append('\n')
    if (headerProtectionKey.isNotBlank()) sb.append("HeaderProtectionKey = ").append(headerProtectionKey).append('\n')
    if (i1.isNotBlank()) sb.append("I1 = ").append(i1).append('\n')
    if (i2.isNotBlank()) sb.append("I2 = ").append(i2).append('\n')
    if (i3.isNotBlank()) sb.append("I3 = ").append(i3).append('\n')
    if (i4.isNotBlank()) sb.append("I4 = ").append(i4).append('\n')
    if (i5.isNotBlank()) sb.append("I5 = ").append(i5).append('\n')

    sb.append("\n[Peer]\n")
    sb.append("PublicKey = ").append(peerPublicKey).append('\n')
    if (!peerPreSharedKey.isNullOrBlank()) {
        sb.append("PresharedKey = ").append(peerPreSharedKey).append('\n')
    }
    sb.append("Endpoint = ").append(serverAddress).append(':').append(serverPort).append('\n')
    // DeltaBox's WireGuardBean, like sing-box's own wireguard outbound, is always full-tunnel
    // (there is no separate per-peer AllowedIPs field in the UI/bean to carry over) - matches
    // the "0.0.0.0/0, ::/0" sing-box itself hard-codes for this protocol elsewhere in this file.
    sb.append("AllowedIPs = 0.0.0.0/0, ::/0\n")
    // DeltaBox's bean has no PersistentKeepalive field of its own (sing-box's wireguard
    // endpoint doesn't expose one either - NAT/mobile-network keepalive is handled by sing-box's
    // own connection tracking instead). This engine has no such built-in equivalent, so without
    // an explicit value here, a peer behind NAT could silently stop receiving return traffic
    // after the NAT mapping times out. 25s matches wg-quick's own long-standing default
    // recommendation and the value WG Tunnel's own exported .conf files use (see the France.conf
    // export reviewed earlier in this conversation).
    sb.append("PersistentKeepalive = 25\n")
    return sb.toString()
}
