package br.mev.fone

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

// Em casa = algum Wi-Fi conectado com o roteador de casa (192.168.15.1) como gateway.
// Não depende da rede ativa (o Tailscale/VPN costuma ser a "ativa").
object Rede {
    private const val GATEWAY_CASA = "192.168.15.1"

    @Suppress("DEPRECATION")
    fun emCasa(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        // Na dúvida, "fora de casa": o lado seguro (nunca solta o fone do celular).
        return try { cm.allNetworks.any { n ->
            val cap = cm.getNetworkCapabilities(n) ?: return@any false
            if (!cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return@any false
            val lp = cm.getLinkProperties(n) ?: return@any false
            lp.routes.any { it.gateway?.hostAddress == GATEWAY_CASA } ||
                lp.dhcpServerAddress?.hostAddress == GATEWAY_CASA
        } } catch (_: Throwable) { false }
    }
}
