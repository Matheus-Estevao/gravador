package br.mev.fone

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

// Toque no atalho: faixa pequena embaixo (spinner + "Trocando…"), sem bloquear a tela.
// Toque repetido durante a troca só mantém a faixa: não dispara outra troca.
class Tocar : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var giro: ProgressBar
    private lateinit var texto: TextView
    private var encerrando = false
    private var demo: String? = null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        overridePendingTransition(0, 0)
        window.apply {
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            setLayout(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
            addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)   // toques fora da faixa vão pra tela de baixo
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { y = dp(190f) }
        }
        val faixa = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), dp(10f), dp(20f), dp(10f))
            background = GradientDrawable().apply {
                cornerRadius = dp(22f).toFloat()
                setColor(0xF01A2232.toInt())
                setStroke(dp(1f), 0x6638D6E8)
            }
        }
        giro = ProgressBar(this, null, android.R.attr.progressBarStyleSmall).apply {
            indeterminateTintList = ColorStateList.valueOf(0xFF38D6E8.toInt())
        }
        texto = TextView(this).apply {
            setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            text = "Trocando…"
            setPadding(dp(10f), 0, 0, 0)
        }
        faixa.addView(giro, LinearLayout.LayoutParams(dp(20f), dp(20f)))
        faixa.addView(texto)
        setContentView(faixa)

        demo = intent.getStringExtra("demo")
        if (demo != null) { mostrar(demo!!); h.postDelayed({ finish() }, 8000); return }
        if (!Troca.ocupado()) {
            Troca.fase = "trocando"
            startForegroundService(Intent(this, Troca::class.java))
        }
        h.post(acompanhar)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i) }   // toque repetido: segue mostrando a mesma faixa

    private val acompanhar = object : Runnable {
        override fun run() {
            val f = Troca.fase
            mostrar(f)
            when {
                f == "trocando" || f.isEmpty() -> h.postDelayed(this, 100)
                f == "ok" -> fechar(1000)
                else -> fechar(1800)
            }
        }
    }

    private fun mostrar(f: String) {
        when {
            f == "ok" -> { giro.visibility = android.view.View.GONE; texto.setPadding(0, 0, 0, 0); texto.text = "✓"
                texto.setTextColor(0xFF5FE6F4.toInt()); texto.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f) }
            f.startsWith("falha") -> { giro.visibility = android.view.View.GONE; texto.setPadding(0, 0, 0, 0); texto.text = "Não deu" }
            f.startsWith("info:") -> { giro.visibility = android.view.View.GONE; texto.setPadding(0, 0, 0, 0); texto.text = f.removePrefix("info:") }
            else -> { giro.visibility = android.view.View.VISIBLE; texto.text = "Trocando…" }
        }
    }

    private fun fechar(ms: Long) {
        if (encerrando) return
        encerrando = true
        h.postDelayed({ finish(); overridePendingTransition(0, 0) }, ms)
    }
}
