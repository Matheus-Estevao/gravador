package br.mev.fone

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle

// Abrir o app só pede para pôr a pílula na tela inicial (um toque em "Adicionar").
class Principal : Activity() {
    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        val m = getSystemService(AppWidgetManager::class.java)
        if (m.isRequestPinAppWidgetSupported) {
            m.requestPinAppWidget(ComponentName(this, Widget::class.java), null, null)
        }
        finish()
    }
}
