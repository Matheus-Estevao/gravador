package br.mev.casca.ar

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle

// Aberto pelo PC (adb am start): pede ao launcher para pôr o widget na tela inicial.
class FixarWidget : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val m = AppWidgetManager.getInstance(this)
        if (m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(ComponentName(this, ArWidget::class.java), null, null)
        finish()
    }
}
