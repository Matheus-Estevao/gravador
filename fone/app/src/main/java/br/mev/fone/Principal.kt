package br.mev.fone

import android.app.Activity
import android.os.Bundle

// Abrir o app pede para fixar o atalho "Fone" na tela inicial (um toque em "Adicionar").
// O atalho tem o tamanho e o formato exatos dos ícones de app.
class Principal : Activity() {
    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        Thread {
            val noCel = Bt.noCelular(this)
            runOnUiThread { Atalho.fixar(this, noCel); finish() }
        }.start()
    }
}
