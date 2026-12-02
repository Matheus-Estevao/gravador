package br.mev.fone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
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

// Toque no ícone: serviço curto em primeiro plano (a Samsung congela app em segundo plano).
// Fora de casa: nunca solta o fone do celular. Em casa: pede a troca ao PC, que devolve
// o fone ao celular sozinho se o PC não conseguir pegar.
class Troca : Service() {
    companion object {
        val ocupado = AtomicBoolean(false)

        /** Decide e executa. foraForcado/casaForcado = modo teste. Devolve o texto do resultado. */
        fun decidir(ctx: Context, foraForcado: Boolean = false, soSimular: Boolean = false): String {
            val emCasa = !foraForcado && Rede.emCasa(ctx)
            val noCel = Bt.noCelular(ctx)
            if (!emCasa) {
                if (noCel) return "Fora de casa: o fone fica no celular"
                if (soSimular) return "Fora de casa: conectaria o fone no celular (teste)"
                val r = runCatching { Widget.pedirJson("buds_celular", 30000) }.getOrNull()
                return if (r?.optString("onde") == "celular") "Fone no celular" else "Não consegui conectar o fone"
            }
            if (soSimular) return "Em casa: levaria o fone pro " + (if (noCel) "PC" else "celular") + " (teste)"
            val r = runCatching { Widget.pedirJson("buds_trocar", 55000) }.getOrNull()
                ?: return "O PC não respondeu"
            return if (r.optBoolean("ok")) "" else r.optString("msg", "Não deu certo")
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        emPrimeiroPlano()
        if (!ocupado.compareAndSet(false, true)) return START_NOT_STICKY
        Widget.desenhar(this, Widget.ultimo, trocando = true)
        Thread {
            val aviso = try { decidir(this) } catch (e: Throwable) { "Erro: ${e.message}" }
            ocupado.set(false)
            Widget.desenhar(this, Bt.noCelular(this), trocando = false)
            if (aviso.isNotEmpty() && aviso != "Fone no celular") avisar(aviso)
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

    private fun avisar(texto: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(applicationContext, texto, Toast.LENGTH_LONG).show() }
        try {
            getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Throwable) { }
    }
}
