package br.mev.fone

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Icon

// Atalho fixado na tela inicial: fica com o tamanho e o formato exatos de um ícone de app
// (a Samsung aplica a mesma máscara dos outros apps). Desenho: celular, PC ou "trocando".
object Atalho {
    const val ID = "fone"
    const val CELULAR = "celular"; const val PC = "pc"; const val TROCANDO = "trocando"

    fun estadoDe(noCelular: Boolean) = if (noCelular) CELULAR else PC

    private fun icone(ctx: Context, estado: String): Icon = Icon.createWithAdaptiveBitmap(bitmap(ctx, estado))

    /** Prévia: ícone do atalho com a máscara do sistema + selo do app no canto (como o launcher mostra). */
    fun previa(ctx: Context, estado: String, lado: Int = 512): Bitmap {
        val fg = android.graphics.drawable.BitmapDrawable(ctx.resources, bitmap(ctx, estado))
        val ai = android.graphics.drawable.AdaptiveIconDrawable(android.graphics.drawable.ColorDrawable(0), fg)
        val out = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        ai.setBounds(0, 0, lado, lado); ai.draw(c)
        val selo = ctx.packageManager.getApplicationIcon(ctx.packageName)
        val s = (lado * 0.40f).toInt()
        selo.setBounds(lado - s, lado - s, lado, lado); selo.draw(c)
        return out
    }

    private fun bitmap(ctx: Context, estado: String): Bitmap {
        val t = 432   // 108 dp em 4x: ícone adaptativo (a área visível é o miolo de 72/108)
        val bmp = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val fundo = Paint().apply {
            shader = LinearGradient(0f, 0f, t.toFloat(), t.toFloat(),
                intArrayOf(0xFF26324A.toInt(), 0xFF172031.toInt(), 0xFF0B1018.toInt()), null, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, t.toFloat(), t.toFloat(), fundo)
        val brilho = Paint().apply {
            shader = LinearGradient(0f, t * 0.17f, 0f, t * 0.5f, 0x1FFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, t.toFloat(), t * 0.5f, brilho)
        val d = ctx.getDrawable(when (estado) {
            CELULAR -> R.drawable.ic_celular
            TROCANDO -> R.drawable.ic_trocando_sam
            else -> R.drawable.ic_pc
        })!!
        if (estado == TROCANDO) d.alpha = 150   // mais apagado: em andamento
        val lado = (t * 0.40f).toInt()   // ~60% da parte visível do ícone
        val x = (t - lado) / 2
        d.setBounds(x, x, x + lado, x + lado)
        d.draw(c)
        return bmp
    }

    fun info(ctx: Context, estado: String): ShortcutInfo =
        ShortcutInfo.Builder(ctx, ID)
            .setShortLabel("Fone")
            .setLongLabel(when (estado) { CELULAR -> "Fone no celular"; TROCANDO -> "Trocando o fone"; else -> "Fone no PC" })
            .setIcon(icone(ctx, estado))
            .setIntent(Intent(ctx, Tocar::class.java).setAction(Intent.ACTION_VIEW))
            .build()

    fun atualizar(ctx: Context, noCelular: Boolean) = atualizar(ctx, estadoDe(noCelular))

    /** Último desenho que o sistema aceitou ("" = não sei: redesenhar na próxima). */
    fun aplicado(ctx: Context): String = ctx.getSharedPreferences("estado", 0).getString("icone", "") ?: ""

    /** Troca o desenho. Devolve false se o sistema recusou (em segundo plano o Android limita a 10 trocas por dia). */
    fun atualizar(ctx: Context, estado: String): Boolean {
        val ok = try {
            ctx.getSystemService(ShortcutManager::class.java)?.updateShortcuts(listOf(info(ctx, estado))) == true
        } catch (_: Throwable) { false }
        ctx.getSharedPreferences("estado", 0).edit().putString("icone", if (ok) estado else "").apply()
        return ok
    }

    fun fixar(ctx: Context, noCelular: Boolean) {
        val sm = ctx.getSystemService(ShortcutManager::class.java) ?: return
        if (sm.isRequestPinShortcutSupported) sm.requestPinShortcut(info(ctx, estadoDe(noCelular)), null)
    }
}
