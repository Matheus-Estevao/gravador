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

// Ícone 1x1 (tamanho de app) na tela inicial. Só dois desenhos:
// celular = Buds4 Pro conectado no S25; PC = não está no S25 (está no PC ou solto).
// O estado vem do Bluetooth do próprio celular. O toque pede a troca ao PC (serviço Troca).
class Widget : AppWidgetProvider() {
    companion object {
        const val BASE = "https://servidor.tail3d095b.ts.net:8470/pc/"
        @Volatile var ultimo = false   // último estado desenhado (true = celular)
        @Volatile private var pendente = false   // já há um redesenho a caminho

        fun desenhar(ctx: Context, noCelular: Boolean, trocando: Boolean = false) {
            ultimo = noCelular
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setImageViewResource(R.id.icone, if (noCelular) R.drawable.fone_celular else R.drawable.fone_pc)
            rv.setInt(R.id.icone, "setImageAlpha", if (trocando) 90 else 255)   // apagado = trocando
            rv.setContentDescription(R.id.raiz, if (noCelular) "Fone no celular" else "Fone no PC")
            val pi = PendingIntent.getForegroundService(
                ctx, 0, Intent(ctx, Troca::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setOnClickPendingIntent(R.id.raiz, pi)
            AppWidgetManager.getInstance(ctx).updateAppWidget(ComponentName(ctx, Widget::class.java), rv)
            if (!trocando) Atalho.atualizar(ctx, noCelular)   // o atalho da tela inicial acompanha
        }

        fun pedirJson(acao: String, tempo: Int): JSONObject {
            val c = URL(BASE + acao).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.connectTimeout = 8000; c.readTimeout = tempo; c.doOutput = true
                c.outputStream.use { }
                return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            } finally { c.disconnect() }
        }

        /** POST na ação do App PC; devolve o campo "onde". */
        fun pedir(acao: String, tempo: Int): String {
            val c = URL(BASE + acao).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 8000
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
            Intent.ACTION_MY_PACKAGE_REPLACED,   // app atualizado: redesenha o atalho com o visual novo
            "br.mev.fone.SINCRONIZAR" -> atualizar(ctx, forcar = true)   // pedido de fora (PC por adb): redesenha pelo estado real
            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED,
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",
            "android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED",
            "android.bluetooth.action.LE_AUDIO_CONNECTION_STATE_CHANGED" -> {
                // 10/12: só o Buds interessa. Antes, qualquer Bluetooth (PC como mouse, relógio, carro) redesenhava
                // o ícone e gastava as 10 trocas por dia que o Android dá em segundo plano: o ícone travava no desenho velho.
                @Suppress("DEPRECATION")
                val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                if (d == null || Bt.ehOBuds(d)) atualizar(ctx)
            }
            // Prévia para conferir o visual antes de entregar: grava PNGs em Android/data/br.mev.fone/files
            // Teste sem mexer no fone: grava em files/teste.txt o que o toque faria (casa e fora de casa)
            "br.mev.fone.TESTE" -> {
                val dir = ctx.getExternalFilesDir(null) ?: return
                val p = goAsync()
                Thread {
                    try {
                        val txt = "em casa agora: ${Rede.emCasa(ctx)}\nfone no celular: ${Bt.noCelular(ctx)}\n" +
                            "toque fora de casa -> ${Troca.decidir(ctx, foraForcado = true, soSimular = true)}\n" +
                            "toque como está -> ${Troca.decidir(ctx, soSimular = true)}\n"
                        java.io.File(dir, "teste.txt").writeText(txt)
                    } finally { p.finish() }
                }.start()
            }
            "br.mev.fone.PREVIA" -> {
                val dir = ctx.getExternalFilesDir(null) ?: return
                for ((nome, est) in listOf("previa-celular" to Atalho.CELULAR, "previa-pc" to Atalho.PC, "previa-trocando" to Atalho.TROCANDO)) {
                    java.io.File(dir, "$nome.png").outputStream().use {
                        Atalho.previa(ctx, est).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
        }
    }

    // Vários avisos do Bluetooth chegam juntos numa troca: um só redesenho, e só se o desenho mudar de verdade.
    private fun atualizar(ctx: Context, forcar: Boolean = false) {
        if (Troca.ocupado()) return
        if (pendente && !forcar) return
        pendente = true
        val app = ctx.applicationContext
        val p = goAsync()
        Thread {
            try {
                Thread.sleep(1500)   // deixa o Bluetooth assentar
                pendente = false
                if (!Troca.ocupado()) {
                    val noCel = Bt.noCelular(app)
                    if (forcar || Atalho.aplicado(app) != Atalho.estadoDe(noCel)) desenhar(app, noCel)
                }
            } finally { pendente = false; p.finish() }
        }.start()
    }
}
