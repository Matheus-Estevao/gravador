package br.mev.casca.ar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import br.mev.casca.R
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

// Widget do ar do QUARTO (sempre Frio): 3 favoritos, liga/desliga, − alvo +, ventilador.
// Fala com o mesmo motor do painel (motor.py no PC) pela Tailscale.
class ArWidget : AppWidgetProvider() {
    companion object {
        const val BASE = "https://servidor.tail3d095b.ts.net:8443/api"
        const val AR = "quarto"
        const val ACAO = "br.mev.casca.ar.WIDGET"
        private val fila = Executors.newSingleThreadExecutor()
        private val pendentes = AtomicInteger(0)
        private val VENTS = listOf("1", "SILENT", "LOW", "MEDIUM", "HIGH", "MAX")
        private val VCURTO = mapOf("1" to "1%", "SILENT" to "Sil.", "LOW" to "Baixa", "MEDIUM" to "Média", "HIGH" to "Alta", "MAX" to "Máx", "AUTO" to "Auto")
        private val FAV = intArrayOf(R.id.fav0, R.id.fav1, R.id.fav2)
        private val FAV_T = intArrayOf(R.id.fav0_t, R.id.fav1_t, R.id.fav2_t)
        private val FAV_S = intArrayOf(R.id.fav0_s, R.id.fav1_s, R.id.fav2_s)
        private val FAV_P = intArrayOf(R.id.fav0_p, R.id.fav1_p, R.id.fav2_p)
        private val SEG = intArrayOf(R.id.v0, R.id.v1, R.id.v2, R.id.v3, R.id.v4, R.id.v5)

        fun atualizarTodos(ctx: Context) = ler(ctx)

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("widget_ar", Context.MODE_PRIVATE)
        private fun cache(ctx: Context): JSONObject? =
            prefs(ctx).getString("estado", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        private fun guardar(ctx: Context, a: JSONObject) = prefs(ctx).edit().putString("estado", a.toString()).apply()

        private fun http(metodo: String, url: String, corpo: JSONObject? = null): String {
            val c = URL(url).openConnection() as HttpURLConnection
            c.requestMethod = metodo; c.connectTimeout = 6000; c.readTimeout = 9000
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
                    val l = org.json.JSONArray(http("GET", "$BASE/estado"))
                    for (i in 0 until l.length()) { val a = l.getJSONObject(i); if (a.optString("id") == AR) { guardar(ctx, a); desenhar(ctx, a) } }
                } catch (e: Exception) { desenhar(ctx, cache(ctx), erro = true) }
            }
        }

        private fun pi(ctx: Context, op: String, req: Int, extra: (Intent) -> Unit = {}): PendingIntent {
            val i = Intent(ctx, ArWidget::class.java).setAction(ACAO).putExtra("op", op)
            extra(i)
            return PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun fmt(d: Double) = String.format(java.util.Locale("pt", "BR"), "%.1f", d)

        fun desenhar(ctx: Context, a: JSONObject?, erro: Boolean = false) {
            val v = RemoteViews(ctx.packageName, R.layout.ar_widget)
            val lig = a?.optBoolean("ligado") == true
            val alvo = a?.optDouble("alvo", Double.NaN) ?: Double.NaN
            val vent = a?.optString("vent") ?: ""
            v.setTextViewText(R.id.temp, if (alvo.isNaN()) "--°" else "${Math.round(alvo)}°")
            val dentro = a?.optDouble("interna", Double.NaN) ?: Double.NaN
            val estado = when { erro -> "SEM CONTATO"; a == null -> "CARREGANDO"; lig -> "QUARTO"; else -> "DESLIGADO" }
            v.setTextViewText(R.id.sub, if (dentro.isNaN()) estado else "$estado · ${fmt(dentro)}° DENTRO")
            v.setTextColor(R.id.temp, if (lig || a == null) 0xFFE8EDF5.toInt() else 0xFF7C879A.toInt())
            v.setInt(R.id.pw, "setBackgroundResource", if (lig) R.drawable.w_pw_on else R.drawable.w_pw_off)
            v.setImageViewResource(R.id.pw_i, if (lig) R.drawable.w_ic_pw_esc else R.drawable.w_ic_pw_azul)

            val favs = a?.optJSONArray("favoritos")
            val timers = a?.optJSONObject("fav_timers")
            for (i in 0..2) {
                val f = favs?.optJSONObject(i)
                if (f == null) { v.setTextViewText(FAV_T[i], "—"); v.setTextViewText(FAV_S[i], "vazio") }
                else {
                    val fv = f.optString("vent")
                    val tm = timers?.optJSONObject(i.toString())?.optInt("min", 0) ?: 0
                    v.setTextViewText(FAV_T[i], "${Math.round(f.optDouble("alvo"))}°")
                    v.setTextViewText(FAV_S[i], if (tm > 0) "${VCURTO[fv] ?: fv} · ⏱$tm" else "Frio · ${VCURTO[fv] ?: fv}")
                }
                val bate = f != null && lig && Math.round(f.optDouble("alvo")) == Math.round(alvo) &&
                        f.optString("modo") == a?.optString("modo") && f.optString("vent") == vent
                v.setInt(FAV[i], "setBackgroundResource", if (bate) R.drawable.w_chip_on else R.drawable.w_chip)
                v.setTextColor(FAV_S[i], if (bate) 0xFFBCDCFF.toInt() else 0xFF93A0B4.toInt())
                v.setViewVisibility(FAV_P[i], if (bate) android.view.View.VISIBLE else android.view.View.GONE)
                v.setOnClickPendingIntent(FAV[i], pi(ctx, "fav", 10 + i) { it.putExtra("n", i) })
            }
            for ((k, val_) in VENTS.withIndex()) {
                val sel = lig && vent == val_
                v.setInt(SEG[k], "setBackgroundResource", if (sel) R.drawable.w_seg_on else R.drawable.w_seg_off)
                v.setTextColor(SEG[k], if (sel) 0xFF0B1220.toInt() else 0xFF93A0B4.toInt())
                v.setOnClickPendingIntent(SEG[k], pi(ctx, "vent", 20 + k) { it.putExtra("v", val_) })
            }
            v.setOnClickPendingIntent(R.id.pw, pi(ctx, "power", 1))
            v.setOnClickPendingIntent(R.id.menos, pi(ctx, "menos", 2))
            v.setOnClickPendingIntent(R.id.mais, pi(ctx, "mais", 3))
            v.setOnClickPendingIntent(R.id.centro, pi(ctx, "ler", 4))
            val m = AppWidgetManager.getInstance(ctx)
            m.updateAppWidget(ComponentName(ctx, ArWidget::class.java), v)
        }
    }

    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        desenhar(ctx, cache(ctx)); ler(ctx)
    }

    override fun onReceive(ctx: Context, i: Intent) {
        super.onReceive(ctx, i)
        if (i.action != ACAO) return
        val op = i.getStringExtra("op") ?: return
        if (op == "ler") { ler(ctx); return }
        val a = cache(ctx) ?: JSONObject()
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
            "vent" -> { val vv = i.getStringExtra("v") ?: return; corpo.put("vent", vv); a.put("vent", vv) }
            else -> return
        }
        guardar(ctx, a); desenhar(ctx, a)          // mostra na hora; o motor confirma depois
        pendentes.incrementAndGet()
        val p = goAsync()
        fila.execute {
            try {
                val r = JSONObject(http("POST", "$BASE/$AR", corpo))
                if (pendentes.decrementAndGet() == 0 && r.optString("id") == AR) { guardar(ctx, r); desenhar(ctx, r) }
            } catch (e: Exception) {
                pendentes.decrementAndGet(); desenhar(ctx, cache(ctx), erro = true)
            } finally { p.finish() }
        }
    }
}
