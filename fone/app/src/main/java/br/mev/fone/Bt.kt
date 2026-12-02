package br.mev.fone

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// Onde está o Buds4 Pro, decidido no próprio celular (sem depender do PC).
object Bt {
    private const val MAC = "A8:D1:62:15:CD:2D"

    private fun ehOBuds(d: BluetoothDevice): Boolean = try {
        d.address.equals(MAC, true) || (d.name ?: "").contains("Buds4 Pro", true)
    } catch (e: SecurityException) { false }

    /** true = fone conectado ao S25 (som, chamada ou LE Audio). Bloqueia até ~2 s: chamar fora da thread principal. */
    fun noCelular(ctx: Context): Boolean {
        val ad = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return false
        if (!ad.isEnabled) return false
        // 1) atalho: isConnected() (API escondida, costuma estar liberada)
        try {
            val m = BluetoothDevice::class.java.getMethod("isConnected")
            val pareados = ad.bondedDevices.filter { ehOBuds(it) }
            if (pareados.any { m.invoke(it) as Boolean }) return true
        } catch (_: Throwable) { }
        // 2) perfis de áudio
        val perfis = mutableListOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
        if (Build.VERSION.SDK_INT >= 33) perfis += BluetoothProfile.LE_AUDIO
        val l = CountDownLatch(perfis.size)
        var achou = false
        for (p in perfis) {
            val ok = try {
                ad.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(perfil: Int, proxy: BluetoothProfile) {
                        try { if (proxy.connectedDevices.any { ehOBuds(it) }) achou = true } catch (_: Throwable) { }
                        try { ad.closeProfileProxy(perfil, proxy) } catch (_: Throwable) { }
                        l.countDown()
                    }
                    override fun onServiceDisconnected(perfil: Int) {}
                }, p)
            } catch (_: Throwable) { false }
            if (!ok) l.countDown()
        }
        l.await(2, TimeUnit.SECONDS)
        return achou
    }
}
