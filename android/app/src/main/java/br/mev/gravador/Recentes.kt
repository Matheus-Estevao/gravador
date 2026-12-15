package br.mev.gravador

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Um áudio ou vídeo que entrou no celular (WhatsApp, câmera, downloads...). */
data class Midia(val uri: Uri, val nome: String, val origem: String, val quando: Long, val duracao: Double, val video: Boolean)

object Recentes {
    fun permissoes(): Array<String> = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    fun temPermissao(ctx: Context) = Prefs.demo || permissoes().all { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun origem(caminho: String): String {
        val c = caminho.lowercase()
        return when {
            "whatsapp" in c -> "WhatsApp"
            "telegram" in c -> "Telegram"
            "instagram" in c -> "Instagram"
            "dcim/camera" in c -> "Câmera"
            "download" in c -> "Downloads"
            "screen record" in c || "screenrecord" in c -> "Gravação de tela"
            else -> caminho.trimEnd('/').substringAfterLast('/').ifEmpty { "Celular" }
        }
    }

    /** Áudios e vídeos dos últimos [dias] dias, mais novos primeiro (fora os de Recordings, que já aparecem nas abas). */
    fun listar(ctx: Context, dias: Int = 30, max: Int = 80): List<Midia> {
        if (Prefs.demo) return demo()
        val desde = (System.currentTimeMillis() - TimeUnit.DAYS.toMillis(dias.toLong())) / 1000
        val out = mutableListOf<Midia>()
        val cols = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DURATION, MediaStore.MediaColumns.SIZE)
        for ((tabela, video) in listOf(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) to false,
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) to true)) {
            try {
                ctx.contentResolver.query(tabela, cols, "${MediaStore.MediaColumns.DATE_ADDED} >= ?", arrayOf(desde.toString()),
                    "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
                    while (c.moveToNext() && out.size < max * 2) {
                        val caminho = c.getString(2) ?: ""
                        if (caminho.startsWith("Recordings/", true) || c.getLong(5) <= 0) continue
                        out += Midia(ContentUris.withAppendedId(tabela, c.getLong(0)), c.getString(1) ?: "?", origem(caminho),
                            c.getLong(3) * 1000, c.getLong(4) / 1000.0, video)
                    }
                }
            } catch (e: Exception) { }
        }
        out += whatsapp(desde * 1000)
        return out.sortedByDescending { it.quando }.take(max)
    }

    /** Pode ler as pastas escondidas do WhatsApp (acesso a todos os arquivos). */
    fun veWhatsapp() = Build.VERSION.SDK_INT >= 30 && android.os.Environment.isExternalStorageManager()

    /** Áudios de voz e áudios do WhatsApp: ficam atrás de .nomedia, fora da galeria; só lendo a pasta direto. */
    private fun whatsapp(desde: Long): List<Midia> {
        if (!veWhatsapp()) return emptyList()
        val raiz = java.io.File(android.os.Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp/Media")
        val exts = setOf("opus", "ogg", "m4a", "mp3", "aac", "amr", "wav")
        val out = mutableListOf<Midia>()
        listOf("WhatsApp Voice Notes", "WhatsApp Audio").forEach { pasta ->
            java.io.File(raiz, pasta).walkTopDown().maxDepth(3).filter {
                it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in exts && it.lastModified() >= desde && it.length() > 0
            }.forEach { f ->
                out += Midia(Uri.fromFile(f), f.name, if (pasta.contains("Voice")) "WhatsApp (voz)" else "WhatsApp", f.lastModified(), 0.0, false)
            }
        }
        return out
    }

    private fun demo(): List<Midia> {
        val agora = System.currentTimeMillis(); val min = 60_000L
        return listOf(
            Midia(Uri.EMPTY, "VID-20261215-WA0012.mp4", "WhatsApp", agora - 4 * min, 51.0, true),
            Midia(Uri.EMPTY, "PTT-20261215-WA0031.opus", "WhatsApp (voz)", agora - 38 * min, 74.0, false),
            Midia(Uri.EMPTY, "20261215_101522.mp4", "Câmera", agora - 260 * min, 192.0, true),
            Midia(Uri.EMPTY, "PTT-20261214-WA0107.opus", "WhatsApp", agora - 1500 * min, 23.0, false),
            Midia(Uri.EMPTY, "aula-neuro-modulo3.mp3", "Downloads", agora - 2900 * min, 3540.0, false),
            Midia(Uri.EMPTY, "VID-20261213-WA0044.mp4", "WhatsApp", agora - 3100 * min, 128.0, true),
        )
    }
}

/** Painel "Recentes no celular": escolhe um áudio/vídeo que chegou e manda transcrever. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PainelRecentes(jaRecebidos: Set<String>, onFechar: () -> Unit) {
    val ctx = LocalContext.current
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var permitido by remember { mutableStateOf(Recentes.temPermissao(ctx)) }
    var itens by remember { mutableStateOf<List<Midia>?>(null) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permitido = Recentes.temPermissao(ctx) }
    LaunchedEffect(Unit) { if (!permitido) pedir.launch(Recentes.permissoes()) }
    LaunchedEffect(permitido) { if (permitido) itens = withContext(Dispatchers.IO) { Recentes.listar(ctx) } }

    ModalBottomSheet(onDismissRequest = onFechar, sheetState = estado, containerColor = Cor.cartao2, dragHandle = {
        Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(38.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Cor.linha))
    }) {
        Column(Modifier.padding(horizontal = 18.dp).navigationBarsPadding().padding(bottom = 14.dp)) {
            Text("Recentes no celular", color = Cor.texto, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Áudios e vídeos dos últimos 30 dias", color = Cor.sub, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            Espaco(12)
            if (permitido && !Prefs.demo && !Recentes.veWhatsapp() && Build.VERSION.SDK_INT >= 30) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Áudios de voz do WhatsApp ficam escondidos.", color = Cor.sub, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    BotaoAzul("Incluir", forte = false) {
                        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName)))
                        onFechar()
                    }
                }
                Espaco(10)
            }
            when {
                !permitido -> Column {
                    Text("O Gravador precisa ver os áudios e vídeos do celular.", color = Cor.texto2, fontSize = 14.sp)
                    Espaco(10)
                    BotaoAzul("Permitir") { pedir.launch(Recentes.permissoes()) }
                    Espaco(20)
                }
                itens == null -> { Text("Procurando…", color = Cor.sub, fontSize = 14.sp); Espaco(20) }
                itens!!.isEmpty() -> { Text("Nada novo nos últimos 30 dias.", color = Cor.sub, fontSize = 14.sp); Espaco(20) }
                else -> LazyColumn(Modifier.heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(itens!!, key = { it.uri.toString() + it.nome }) { m ->
                        val base = m.nome.substringBeforeLast('.')
                        val recebido = base in jaRecebidos
                        Cartao(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).clip(CircleShape).background(Cor.azul2), contentAlignment = Alignment.Center) {
                                    Ic(if (m.video) Icones.video else Icones.onda, Cor.azul, 19.dp)
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(base, color = Cor.texto, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(buildString {
                                        append(m.origem); append(" · "); append(if (m.video) "vídeo" else "áudio")
                                        append(" · "); append(diaCurto(m.quando)); if (m.duracao > 0) append(" · ").append(duracaoCurta(m.duracao))
                                    }, color = Cor.sub, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(8.dp))
                                if (recebido) Etiqueta("recebido", Cor.verde, Cor.verde2)
                                else BotaoAzul("Transcrever", forte = false) {
                                    if (Prefs.demo) return@BotaoAzul
                                    Importar.receber(ctx, listOf(m.uri)); onFechar()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
