package br.mev.casca

import android.app.Activity
import android.os.Bundle
import android.view.WindowInsets
import android.widget.FrameLayout
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

// Casca: abre o app web do PC (pela Tailscale) em tela cheia, com ícone próprio.
class Principal : Activity() {
    private lateinit var web: WebView

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        web = WebView(this)
        web.setBackgroundColor(0xFF0D121B.toInt())
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = false
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(p: PermissionRequest) = p.grant(p.resources)
        }
        // A página fica dentro de uma moldura que respeita a barra de status e a de navegação.
        val moldura = FrameLayout(this)
        moldura.setBackgroundColor(0xFF0D121B.toInt())
        moldura.fitsSystemWindows = false
        moldura.setOnApplyWindowInsetsListener { v, ins ->
            val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsets.CONSUMED
        }
        moldura.addView(web, FrameLayout.LayoutParams(-1, -1))
        setContentView(moldura)
        moldura.requestApplyInsets()
        if (estado != null) web.restoreState(estado) else web.loadUrl(getString(R.string.url))
    }

    override fun onSaveInstanceState(s: Bundle) { super.onSaveInstanceState(s); web.saveState(s) }

    @Deprecated("simples")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
}
