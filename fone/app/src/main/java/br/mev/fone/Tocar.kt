package br.mev.fone

import android.app.Activity
import android.content.Intent
import android.os.Bundle

// Toque no atalho: dispara a troca (serviço Troca) e fecha na hora, sem mostrar tela.
class Tocar : Activity() {
    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        startForegroundService(Intent(this, Troca::class.java))
        finish()
        overridePendingTransition(0, 0)
    }
}
