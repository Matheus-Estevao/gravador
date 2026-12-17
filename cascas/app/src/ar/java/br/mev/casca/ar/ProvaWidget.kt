package br.mev.casca.ar

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// Tela de diagnóstico do widget (aberta pelo PC via adb): mostra se cada layout infla e o erro completo.
class ProvaWidget : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF101418.toInt()) }
        val txt = TextView(this).apply { setTextColor(-1); textSize = 12f }
        col.addView(txt)
        setContentView(ScrollView(this).apply { addView(col) })
        txt.text = ArWidget.Prova.rodar(this, col)
    }
}
