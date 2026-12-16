package br.mev.fone

import android.app.Activity
import android.os.Bundle

// Segurar o Buds (comando de voz do fone) -> pede ao Android o assistente padrao,
// o mesmo caminho do segurar do botao lateral. Assim o Claude abre a janelinha
// (sessao de assistente) e nao o modo de tela cheia que ele usa para fone.
class VozClaude : Activity() {
    private var feito = false

    override fun onResume() {
        super.onResume()
        if (feito) return
        feito = true
        window.decorView.post {
            showAssist(null)
            finish()
            overridePendingTransition(0, 0)
        }
    }
}