package br.mev.casca

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Rect
import android.webkit.JavascriptInterface
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.util.Rational
import android.view.WindowInsets
import android.widget.FrameLayout
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

// Casca: abre o app web do PC (pela Tailscale) em tela cheia, com ícone próprio.
// Câmera (R.bool.pip): ao sair do app vira janelinha flutuante só com o vídeo.
class Principal : Activity() {
    private lateinit var web: WebView
    private val temPip by lazy { resources.getBoolean(R.bool.pip) }

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        WebView.setWebContentsDebuggingEnabled(true)   // depurar pelo PC (adb forward webview_devtools_remote)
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
        if (temPip) web.addJavascriptInterface(Ponte(), "Casca")
        // Pagina dentro do APK (ex.: Equipe Brian) pode falar em voz alta: window.Voz.falar('texto em ingles').
        if (getString(R.string.url).startsWith("file:")) web.addJavascriptInterface(Voz(), "Voz")
        if (estado != null) web.restoreState(estado) else web.loadUrl(getString(R.string.url))
        if (temPip) setPictureInPictureParams(paramsPip())
    }

    // Voz do Google (Speech Services) em inglês americano, sem internet quando o pacote de voz está baixado.
    private var tts: TextToSpeech? = null
    private var ttsPronto = false
    private fun dizer(texto: String) { tts?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "casca") }
    inner class Voz {
        @JavascriptInterface fun falar(texto: String) {
            runOnUiThread {
                if (tts == null) {
                    tts = TextToSpeech(this@Principal, { st ->
                        ttsPronto = st == TextToSpeech.SUCCESS
                        if (ttsPronto) { tts?.language = Locale.US; tts?.setSpeechRate(0.9f); dizer(texto) }
                    }, "com.google.android.tts")
                } else if (ttsPronto) dizer(texto)
            }
        }
    }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }

    // A página informa onde está o vídeo (px CSS); a animação da janelinha recorta só essa área.
    @Volatile private var areaVideo: Rect? = null

    inner class Ponte {
        @JavascriptInterface fun areaVideo(x: Float, y: Float, w: Float, h: Float) {
            runOnUiThread {
                if (isInPictureInPictureMode || w < 10 || h < 10) return@runOnUiThread
                val d = resources.displayMetrics.density
                val loc = IntArray(2); web.getLocationInWindow(loc)
                areaVideo = Rect((loc[0] + x * d).toInt(), (loc[1] + y * d).toInt(),
                    (loc[0] + (x + w) * d).toInt(), (loc[1] + (y + h) * d).toInt())
                setPictureInPictureParams(paramsPip())
            }
        }
    }

    private fun paramsPip(): PictureInPictureParams {
        val b = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
        areaVideo?.let { b.setSourceRectHint(it) }
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(true).setSeamlessResizeEnabled(false)
        return b.build()
    }

    // Botão de início / gesto de sair: entra na janelinha (no Android 12+ o autoEnter já cuida do gesto).
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (temPip && !isInPictureInPictureMode) {
            try { enterPictureInPictureMode(paramsPip()) } catch (_: Exception) {}
        }
    }

    // Na janelinha a página mostra só o vídeo (classe "pip" no body).
    override fun onPictureInPictureModeChanged(ligado: Boolean, cfg: Configuration) {
        super.onPictureInPictureModeChanged(ligado, cfg)
        if (ligado) foiPip = true
        web.evaluateJavascript("document.body.classList.toggle('pip', $ligado)", null)
    }

    // X da janelinha = app parado vindo do PiP: corta o som na hora e fecha.
    private var foiPip = false
    override fun onResume() { super.onResume(); foiPip = false }
    override fun onStop() {
        super.onStop()
        if (foiPip) { web.loadUrl("about:blank"); finishAndRemoveTask() }
    }

    override fun onSaveInstanceState(s: Bundle) { super.onSaveInstanceState(s); web.saveState(s) }

    @Deprecated("simples")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
}
