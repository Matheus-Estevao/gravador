package br.mev.casca.ar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import br.mev.casca.R
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

// Widget do ar (vidro): toque no ícone troca Quarto <-> Sala; chave liga/desliga; barra de temperatura
// com − e +; 3 favoritos; ventilador. Fala com o motor do painel (motor.py no PC) pela Tailscale.
class ArWidget : AppWidgetProvider() {
    companion object {
        const val BASE = "https://servidor.tail3d095b.ts.net:8443/api"
        const val ACAO = "br.mev.casca.ar.WIDGET"
        private val fila = Executors.newSingleThreadExecutor()
        private val pendentes = AtomicInteger(0)
        private val VENTS = listOf("1", "SILENT", "LOW", "MEDIUM", "HIGH", "MAX")
        private val VCURTO = mapOf("1" to "1%", "SILENT" to "Sil.", "LOW" to "Baixa", "MEDIUM" to "Média", "HIGH" to "Alta", "MAX" to "Máx", "AUTO" to "Auto")
        private val MODOS = mapOf("COOL" to "Frio", "DRY" to "Secar", "FAN_ONLY" to "Ventilar", "AUTO" to "Auto", "HEAT" to "Quente")
        private val FAV = intArrayOf(R.id.fav0, R.id.fav1, R.id.fav2)
        private val SEG = intArrayOf(R.id.v0, R.id.v1, R.id.v2, R.id.v3, R.id.v4, R.id.v5)
        private val KNOB = intArrayOf(R.id.k0, R.id.k1, R.id.k2, R.id.k3, R.id.k4, R.id.k5, R.id.k6, R.id.k7, R.id.k8, R.id.k9, R.id.k10, R.id.k11, R.id.k12, R.id.k13, R.id.k14)
        private val FILL = intArrayOf(R.id.f0, R.id.f1, R.id.f2, R.id.f3, R.id.f4, R.id.f5, R.id.f6, R.id.f7, R.id.f8, R.id.f9, R.id.f10, R.id.f11, R.id.f12, R.id.f13, R.id.f14)

        // ViewFlipper: quando o texto muda, troca de lado (o filho novo entra animado, o velho sai).
        // Devolve o lado, ou -1 quando o texto não mudou. setDisplayedChild repete a animação mesmo no mesmo
        // lado, então só é chamado na troca; sem troca, os dois filhos recebem o texto (vale também se o
        // launcher inflar o layout do zero e mostrar o filho 0).
        private fun lado(ctx: Context, chave: String, txt: String): Int {
            val p = prefs(ctx); val l = p.getInt("lado_$chave", 0)
            if (p.getString("txt_$chave", null) == txt) return -1
            val n = 1 - l; p.edit().putInt("lado_$chave", n).putString("txt_$chave", txt).commit(); return n
        }
        private fun flip(v: RemoteViews, flipper: Int, a: Int, b: Int, l: Int, txt: String) {
            if (l < 0) { v.setTextViewText(a, txt); v.setTextViewText(b, txt) }
            else { v.setTextViewText(if (l == 0) a else b, txt); v.setDisplayedChild(flipper, l) }
        }

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("widget_ar", Context.MODE_PRIVATE)
        private fun arAtual(ctx: Context) = prefs(ctx).getString("ar", "quarto") ?: "quarto"
        private fun cache(ctx: Context, id: String = arAtual(ctx)): JSONObject? =
            prefs(ctx).getString("estado_$id", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        private fun guardar(ctx: Context, a: JSONObject) = prefs(ctx).edit().putString("estado_${a.optString("id")}", a.toString()).apply()

        private fun http(metodo: String, url: String, corpo: JSONObject? = null): String {
            val c = URL(url).openConnection() as HttpURLConnection
            c.requestMethod = metodo; c.connectTimeout = 4000; c.readTimeout = 9000
            if (corpo != null) {
                c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(corpo.toString().toByteArray()) }
            }
            val s = (if (c.responseCode < 400) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
            c.disconnect(); return s
        }

        private fun ler(ctx: Context) {
            fila.execute {
                try {
                    val l = JSONArray(http("GET", "$BASE/estado"))
                    for (i in 0 until l.length()) guardar(ctx, l.getJSONObject(i))
                    desenhar(ctx, cache(ctx))
                } catch (e: Exception) { desenhar(ctx, cache(ctx), erro = true) }
            }
        }

        private fun pi(ctx: Context, op: String, req: Int, extra: (Intent) -> Unit = {}): PendingIntent {
            val i = Intent(ctx, ArWidget::class.java).setAction(ACAO).putExtra("op", op)
            extra(i)
            return PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun fmt(d: Double) = String.format(java.util.Locale("pt", "BR"), "%.1f", d)

        // Layout responsivo (Android 12+): 2 fileiras = compacto, 3 fileiras = grande; o launcher escolhe.
        fun desenhar(ctx: Context, a: JSONObject?, erro: Boolean = false) {
            val alvo = a?.optDouble("alvo", Double.NaN) ?: Double.NaN
            val tTxt = if (alvo.isNaN()) "--°" else "${Math.round(alvo)}°"
            val nome = if (arAtual(ctx) == "sala") "Sala" else "Quarto"
            val lt = lado(ctx, "temp", tTxt); val ln = lado(ctx, "tit", nome)
            val grande = preencher(ctx, RemoteViews(ctx.packageName, R.layout.ar_widget), a, erro, lt, ln)
            val compacto = preencher(ctx, RemoteViews(ctx.packageName, R.layout.ar_widget_2), a, erro, lt, ln)
            val rv = if (android.os.Build.VERSION.SDK_INT >= 31)
                RemoteViews(mapOf(android.util.SizeF(250f, 100f) to compacto, android.util.SizeF(250f, 250f) to grande))
            else compacto
            AppWidgetManager.getInstance(ctx).updateAppWidget(ComponentName(ctx, ArWidget::class.java), rv)
        }

        fun preencherPublico(ctx: Context, v: RemoteViews) { preencher(ctx, v, cache(ctx), false, 0, 0) }

        private fun preencher(ctx: Context, v: RemoteViews, a: JSONObject?, erro: Boolean, lt: Int, ln: Int): RemoteViews {
            val id = arAtual(ctx)
            val lig = a?.optBoolean("ligado") == true
            val alvo = a?.optDouble("alvo", Double.NaN) ?: Double.NaN
            val vent = a?.optString("vent") ?: ""
            val modo = a?.optString("modo") ?: "COOL"

            flip(v, R.id.titulo, R.id.titulo0, R.id.titulo1, ln, if (id == "sala") "Sala" else "Quarto")
            v.setTextViewText(R.id.outro, if (id == "sala") "⇄ Quarto" else "⇄ Sala")
            val dentro = a?.optDouble("interna", Double.NaN) ?: Double.NaN
            val estado = when { erro -> "Sem contato"; a == null -> "Carregando"; lig -> MODOS[modo] ?: modo; else -> "Desligado" }
            v.setTextViewText(R.id.sub, if (dentro.isNaN()) estado else "$estado · ${fmt(dentro)}° dentro")

            // chave (Switch desliza sozinho) e brilho do ícone (fade pelo estado checked)
            v.setCompoundButtonChecked(R.id.pw, lig)
            v.setCompoundButtonChecked(R.id.ic_estado, lig)

            // barra de temperatura (min..max do aparelho): 15 casas que acendem em fade + bolinha que muda de casa em fade
            val mn = a?.optDouble("min", 16.0) ?: 16.0
            val mx = a?.optDouble("max", 30.0) ?: 30.0
            val tTxt = if (alvo.isNaN()) "--°" else "${Math.round(alvo)}°"
            val cor = if (lig || a == null) 0xFFEEF2F8.toInt() else 0xFF7C8596.toInt()
            flip(v, R.id.temp, R.id.temp0, R.id.temp1, lt, tTxt)
            v.setTextColor(R.id.temp0, cor); v.setTextColor(R.id.temp1, cor)
            val idx = if (alvo.isNaN()) -1 else ((Math.round(alvo) - mn.toLong()) * 14 / maxOf(1L, mx.toLong() - mn.toLong())).toInt().coerceIn(0, 14)
            for (k in 0..14) {
                v.setCompoundButtonChecked(FILL[k], idx >= 0 && k <= idx)
                v.setBoolean(FILL[k], "setEnabled", lig)
                v.setCompoundButtonChecked(KNOB[k], k == idx)
                v.setBoolean(KNOB[k], "setEnabled", lig)
                val t = Math.round(mn + k * (mx - mn) / 14.0)
                v.setOnClickPendingIntent(KNOB[k], pi(ctx, "alvo", 40 + k) { it.putExtra("n", t) })
            }

            val favs = a?.optJSONArray("favoritos")
            for (i in 0..2) {
                val f = favs?.optJSONObject(i)
                val fv = f?.optString("vent") ?: ""
                v.setTextViewText(FAV[i], if (f == null) "—" else "${Math.round(f.optDouble("alvo"))}° · ${VCURTO[fv] ?: fv}")
                val bate = f != null && lig && Math.round(f.optDouble("alvo")) == Math.round(alvo) &&
                        f.optString("modo") == modo && fv == vent
                v.setCompoundButtonChecked(FAV[i], bate)
                v.setOnClickPendingIntent(FAV[i], pi(ctx, "fav", 10 + i) { it.putExtra("n", i) })
            }
            for ((k, val_) in VENTS.withIndex()) {
                val sel = lig && vent == val_
                v.setCompoundButtonChecked(SEG[k], sel)
                v.setOnClickPendingIntent(SEG[k], pi(ctx, "vent", 20 + k) { it.putExtra("v", val_) })
            }
            v.setOnClickPendingIntent(R.id.ic_fundo, pi(ctx, "trocar", 5))
            v.setOnClickPendingIntent(R.id.outro, pi(ctx, "trocar", 6))
            v.setOnClickPendingIntent(R.id.pw, pi(ctx, "power", 1))
            v.setOnClickPendingIntent(R.id.menos, pi(ctx, "menos", 2))
            v.setOnClickPendingIntent(R.id.mais, pi(ctx, "mais", 3))
            v.setOnClickPendingIntent(R.id.centro, pi(ctx, "ler", 4))
            return v
        }
    }

    // Diagnóstico: aplica os layouts no próprio app (mesmo framework do launcher) e devolve o erro, se houver
    object Prova {
        fun rodar(ctx: Context, pai: android.view.ViewGroup): String {
            val sb = StringBuilder()
            for ((nome, lay) in listOf("grande" to R.layout.ar_widget, "compacto" to R.layout.ar_widget_2)) {
                for (cheio in listOf(false, true)) {
                    try {
                        val rv = RemoteViews(ctx.packageName, lay)
                        if (cheio) preencherPublico(ctx, rv)
                        val v = rv.apply(ctx, pai); pai.addView(v, android.view.ViewGroup.LayoutParams(-1, 600))
                        sb.append("$nome cheio=$cheio OK\n")
                    } catch (e: Throwable) {
                        android.util.Log.e("ProvaWidget", "$nome cheio=$cheio", e)
                        var c: Throwable? = e; while (c != null) { sb.append("$nome cheio=$cheio ${c.javaClass.name}: ${c.message}\n"); c = c.cause }
                    }
                }
            }
            android.util.Log.i("ProvaWidget", sb.toString()); return sb.toString()
        }
    }

    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) { desenhar(ctx, cache(ctx)); ler(ctx) }

    // Samsung: ao redimensionar, reaplica o layout (senão fica com a largura antiga e corta a borda)
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) { desenhar(ctx, cache(ctx)) }

    override fun onReceive(ctx: Context, i: Intent) {
        super.onReceive(ctx, i)
        if (i.action != ACAO) return
        val op = i.getStringExtra("op") ?: return
        when (op) {
            "ler" -> { ler(ctx); return }
            "trocar" -> {
                prefs(ctx).edit().putString("ar", if (arAtual(ctx) == "sala") "quarto" else "sala").apply()
                desenhar(ctx, cache(ctx)); ler(ctx); return
            }
        }
        val id = arAtual(ctx)
        val a = cache(ctx) ?: JSONObject().put("id", id)
        val corpo = JSONObject()
        when (op) {
            "fav" -> {
                val n = i.getIntExtra("n", 0)
                corpo.put("aplicar_fav", n)
                a.optJSONArray("favoritos")?.optJSONObject(n)?.let { f ->
                    a.put("ligado", true); a.put("alvo", f.optDouble("alvo")); a.put("vent", f.optString("vent")); a.put("modo", f.optString("modo"))
                }
            }
            "power" -> { corpo.put("toggle", true); a.put("ligado", !a.optBoolean("ligado")) }
            "mais", "menos" -> {
                val atual = a.optDouble("alvo", 23.0)
                val novo = (Math.round(atual) + if (op == "mais") 1 else -1)
                    .coerceIn(a.optDouble("min", 16.0).toLong(), a.optDouble("max", 30.0).toLong())
                corpo.put("alvo", novo); a.put("alvo", novo.toDouble())
            }
            "alvo" -> {
                val novo = i.getLongExtra("n", -1L).takeIf { it > 0 } ?: return
                corpo.put("alvo", novo); a.put("alvo", novo.toDouble())
            }
            "vent" -> { val vv = i.getStringExtra("v") ?: return; corpo.put("vent", vv); a.put("vent", vv) }
            else -> return
        }
        guardar(ctx, a); desenhar(ctx, a)          // mostra na hora; o motor confirma depois
        pendentes.incrementAndGet()
        // goAsync segura a fila de broadcasts do app: solta em no máximo 1,5 s, senão um motor lento trava os próximos toques
        val p = goAsync()
        val solto = java.util.concurrent.atomic.AtomicBoolean(false)
        val soltar = { if (solto.compareAndSet(false, true)) p.finish() }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ soltar() }, 1500)
        fila.execute {
            try {
                val r = JSONObject(http("POST", "$BASE/$id", corpo))
                if (pendentes.decrementAndGet() == 0 && r.optString("id") == id) { guardar(ctx, r); if (arAtual(ctx) == id) desenhar(ctx, r) }
            } catch (e: Exception) {
                pendentes.decrementAndGet(); desenhar(ctx, cache(ctx), erro = true)
            } finally { soltar() }
        }
    }
}
