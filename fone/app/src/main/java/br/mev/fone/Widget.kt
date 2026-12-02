package br.mev.fone

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.bluetooth.BluetoothDevice
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

// Ícone 1x1 (tamanho de app) na tela inicial: mostra onde está o Buds4 Pro e, no toque, pede ao PC para trocar
// (PC <-> celular). Quem conecta/desconecta de verdade é o PC (fone.exe + adb no S25).
class Widget : AppWidgetProvider() {
    companion object {
        const val TROCAR = "br.mev.fone.TROCAR"
        const val BASE = "https://servidor.tail3d095b.ts.net:8470/pc/"
        private val ocupado = AtomicBoolean(false)

        fun desenhar(ctx: Context, onde: String) {
            val (txt, ic) = when (onde) {
                "celular" -> "Celular" to R.drawable.ic_celular
                "pc" -> "PC" to R.drawable.ic_pc
                "trocando" -> "Trocando…" to R.drawable.ic_trocando
                "nenhum" -> "Livre" to R.drawable.ic_livre
                else -> "Sem PC" to R.drawable.ic_livre
            }
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setImageViewResource(R.id.icone, ic)
            rv.setContentDescription(R.id.raiz, "Fone: $txt")
            rv.setInt(R.id.icone, "setImageAlpha", if (onde == "erro") 110 else 255)
            val pi = PendingIntent.getBroadcast(
                ctx, 0, Intent(ctx, Widget::class.java).setAction(TROCAR),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setOnClickPendingIntent(R.id.raiz, pi)
            AppWidgetManager.getInstance(ctx).updateAppWidget(ComponentName(ctx, Widget::class.java), rv)
        }

        /** POST na ação do App PC; devolve o campo "onde" ("celular" | "pc" | "nenhum" | "trocando"). */
        fun pedir(acao: String, tempo: Int): String {
            val c = URL(BASE + acao).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 6000
                c.readTimeout = tempo
                c.doOutput = true
                c.outputStream.use { }
                val corpo = c.inputStream.bufferedReader().use { it.readText() }
                return JSONObject(corpo).optString("onde", "erro")
            } finally {
                c.disconnect()
            }
        }
    }

    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) = atualizar(ctx)

    override fun onReceive(ctx: Context, i: Intent) {
        super.onReceive(ctx, i)
        when (i.action) {
            TROCAR -> {
                if (!ocupado.compareAndSet(false, true)) return
                desenhar(ctx, "trocando")
                fundo {
                    try {
                        desenhar(ctx, runCatching { pedir("buds_trocar", 55000) }.getOrDefault("erro"))
                    } finally {
                        ocupado.set(false)
                    }
                }
            }
            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> atualizar(ctx)
        }
    }

    private fun atualizar(ctx: Context) {
        if (ocupado.get()) return
        fundo {
            val onde = runCatching { pedir("buds_status", 15000) }.getOrDefault("erro")
            if (!ocupado.get()) desenhar(ctx, onde)
        }
    }

    private fun fundo(bloco: () -> Unit) {
        val p = goAsync()
        Thread {
            try { bloco() } finally { p.finish() }
        }.start()
    }
}
