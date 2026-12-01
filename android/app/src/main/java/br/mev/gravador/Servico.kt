package br.mev.gravador

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Mantém a transcrição viva com a tela apagada: serviço em primeiro plano (o Android/Samsung
 * não congela o processo), wake lock parcial (CPU acordada) e Wi-Fi lock (rede não dorme).
 * Liga quando a primeira transcrição começa e se desliga quando a última termina.
 */
class ServicoTranscricao : Service() {
    private var vigia: Job? = null
    private var cpu: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == CANCELAR) { Tarefas.cancelarTudo(); return START_NOT_STICKY }
        val n = notificacao(this)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(ID, n)
        segurar()
        if (vigia == null) vigia = App.app.escopo.launch {
            Tarefas.estados.collectLatest {
                if (Tarefas.ativas() == 0) { parar(); return@collectLatest }
                (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(ID, notificacao(this@ServicoTranscricao))
            }
        }
        return START_NOT_STICKY
    }

    private fun segurar() {
        if (cpu == null) cpu = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gravador:transcricao").apply { setReferenceCounted(false); acquire(3 * 60 * 60 * 1000L) }
        if (wifi == null) wifi = (applicationContext.getSystemService(WIFI_SERVICE) as WifiManager).let { wm ->
            @Suppress("DEPRECATION")
            val modo = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF
            wm.createWifiLock(modo, "gravador:transcricao").apply { setReferenceCounted(false); acquire() }
        }
    }

    private fun parar() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        vigia?.cancel(); vigia = null
        cpu?.let { if (it.isHeld) it.release() }; cpu = null
        wifi?.let { if (it.isHeld) it.release() }; wifi = null
        super.onDestroy()
    }

    companion object {
        private const val ID = 7
        private const val CANAL = "transcricao"
        private const val CANCELAR = "br.mev.gravador.CANCELAR"

        fun ligar(ctx: Context) {
            val i = Intent(ctx, ServicoTranscricao::class.java)
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) { /* app em segundo plano sem permissão de iniciar: segue sem o serviço */ }
        }

        private fun notificacao(ctx: Context): Notification {
            val nm = ctx.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CANAL) == null)
                nm.createNotificationChannel(NotificationChannel(CANAL, "Transcrição", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
            val total = Tarefas.lote().coerceAtLeast(1)
            val ativas = Tarefas.ativas()
            val atual = (total - ativas + 1).coerceIn(1, total)
            val nome = Tarefas.nomeAtual()
            val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            val cancelar = PendingIntent.getService(ctx, 1, Intent(ctx, ServicoTranscricao::class.java).setAction(CANCELAR), PendingIntent.FLAG_IMMUTABLE)
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CANAL) else @Suppress("DEPRECATION") Notification.Builder(ctx)
            b.setSmallIcon(R.drawable.ic_notificacao)
                .setContentTitle(if (total > 1) "Transcrevendo $atual de $total" else "Transcrevendo")
                .setContentText(if (nome.isNotEmpty()) "$nome · enviando pra Mistral" else "enviando pra Mistral")
                .setOngoing(true).setOnlyAlertOnce(true)
                .setContentIntent(abrir)
                .addAction(Notification.Action.Builder(null, "Cancelar", cancelar).build())
            if (total > 1) b.setProgress(total, atual - 1, false) else b.setProgress(0, 0, true)
            if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            return b.build()
        }
    }
}
