package br.mev.fone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import java.util.concurrent.atomic.AtomicBoolean

// Toque no ícone: serviço curto em primeiro plano (a Samsung congela app em segundo plano
// e derrubava o pedido no meio). Pede a troca ao PC e redesenha com o estado real do Bluetooth.
class Troca : Service() {
    companion object { val ocupado = AtomicBoolean(false) }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        emPrimeiroPlano()
        if (!ocupado.compareAndSet(false, true)) return START_NOT_STICKY
        Widget.desenhar(this, Widget.ultimo, trocando = true)
        Thread {
            val ok = runCatching { Widget.pedir("buds_trocar", 55000) }.getOrNull()
            ocupado.set(false)
            Widget.desenhar(this, Bt.noCelular(this), trocando = false)
            if (ok == null || ok == "erro") avisarFalha()
            stopSelf()
        }.start()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) { ocupado.set(false); stopSelf() }

    private fun emPrimeiroPlano() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("troca", "Troca do fone", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "troca").setSmallIcon(R.drawable.ic_trocando)
            .setContentTitle("Trocando o fone…").build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        else startForeground(1, n)
    }

    private fun avisarFalha() {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(this, "Fone: o PC não respondeu", Toast.LENGTH_SHORT).show()
        }
        try {
            getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Throwable) { }
    }
}
