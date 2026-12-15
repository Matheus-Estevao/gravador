package br.mev.gravador

import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

val EXT_VIDEO = setOf("mp4", "m4v", "mov", "mkv", "ts")

fun ehVideo(nome: String, mime: String = "") =
    mime.startsWith("video") || nome.substringAfterLast('.', "").lowercase() in EXT_VIDEO

/** O que vai pra Mistral: o próprio arquivo, ou o áudio tirado do vídeo. */
class Fonte(val uri: Uri, val nome: String, val tamanho: Long, private val temp: File? = null) {
    fun limpar() { temp?.delete() }
}

/** Tira a faixa de áudio de um vídeo sem recodificar (rápido, mesma qualidade). */
object Audio {
    /** Grava o áudio em [saida] e devolve a extensão ("m4a" ou "webm"); null se não deu. */
    fun extrair(ctx: Context, uri: Uri, saida: File): String? {
        val ex = MediaExtractor()
        var mux: MediaMuxer? = null
        try {
            ex.setDataSource(ctx, uri, null)
            val faixa = (0 until ex.trackCount).firstOrNull {
                ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            val fmt = ex.getTrackFormat(faixa)
            val (formato, ext) = when (fmt.getString(MediaFormat.KEY_MIME)) {
                MediaFormat.MIMETYPE_AUDIO_AAC -> MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4 to "m4a"
                MediaFormat.MIMETYPE_AUDIO_OPUS, MediaFormat.MIMETYPE_AUDIO_VORBIS -> MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM to "webm"
                else -> return null
            }
            ex.selectTrack(faixa)
            mux = MediaMuxer(saida.path, formato)
            val t = mux.addTrack(fmt)
            mux.start()
            val cap = if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            val buf = ByteBuffer.allocate(maxOf(cap, 512 * 1024))
            val info = MediaCodec.BufferInfo()
            var base = Long.MIN_VALUE
            var n = 0
            while (true) {
                buf.clear()
                val tam = ex.readSampleData(buf, 0)
                if (tam < 0) break
                val tempo = ex.sampleTime
                if (base == Long.MIN_VALUE) base = if (tempo < 0) tempo else 0L
                info.set(0, tam, tempo - base, if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                mux.writeSampleData(t, buf, info)
                n++
                ex.advance()
            }
            mux.stop()
            return if (n > 0) ext else null
        } catch (e: Exception) {
            saida.delete(); return null
        } finally {
            try { mux?.release() } catch (e: Exception) { }
            ex.release()
        }
    }

    /** Vídeo vira só áudio antes de subir (bem menor e a Mistral entende); áudio vai como está. */
    fun fonte(ctx: Context, g: Gravacao): Fonte {
        val mime = try { ctx.contentResolver.getType(g.uri) ?: "" } catch (e: Exception) { "" }
        if (!ehVideo(g.nome, mime)) return Fonte(g.uri, g.nome, g.tamanho)
        val f = File(ctx.cacheDir, "envio-${System.nanoTime()}.tmp")
        val ext = extrair(ctx, g.uri, f) ?: return Fonte(g.uri, g.nome, g.tamanho)
        return Fonte(Uri.fromFile(f), g.titulo + "." + ext, f.length(), f)
    }
}

/** Recebe áudio ou vídeo compartilhado (WhatsApp, Galeria...) e guarda em Recordings/Importados. */
object Importar {
    const val PASTA = "Importados"
    /** A lista pula pra essa aba quando chega coisa nova. */
    val abaPedida = MutableStateFlow<String?>(null)
    /** Sobe quando terminou de importar (lista recarrega). */
    val chegou = MutableStateFlow(0)

    fun uris(i: Intent?): List<Uri> {
        if (i == null) return emptyList()
        return when (i.action) {
            Intent.ACTION_SEND -> listOfNotNull(
                if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            )
            Intent.ACTION_SEND_MULTIPLE -> (if (Build.VERSION.SDK_INT >= 33) i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)) ?: emptyList()
            Intent.ACTION_VIEW -> listOfNotNull(i.data)
            else -> emptyList()
        }
    }

    fun receber(ctx: Context, lista: List<Uri>) {
        if (lista.isEmpty()) return
        val app = ctx.applicationContext
        fun avisar(t: String) = Toast.makeText(app, t, Toast.LENGTH_LONG).show()
        if (Prefs.demo) { avisar("No modo demonstração não recebe arquivos"); return }
        if (!Pasta.podeMexer(ctx)) { avisar("Libere a pasta Recordings no Gravador primeiro"); return }
        avisar(if (lista.size > 1) "Recebendo ${lista.size} arquivos…" else "Recebendo…")
        App.app.escopo.launch {
            val novas = lista.mapNotNull { u -> try { guardar(ctx, u) } catch (e: Exception) { null } }
            withContext(Dispatchers.Main) {
                if (novas.isEmpty()) { avisar("Não consegui ler esse arquivo"); return@withContext }
                novas.forEach { Tarefas.transcrever(app, it) }
                abaPedida.value = PASTA
                chegou.value++
                avisar(if (novas.size > 1) "${novas.size} recebidos · transcrevendo" else "Recebido · transcrevendo")
            }
        }
    }

    private fun nomeDe(ctx: Context, u: Uri): String? = try {
        ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) { null } ?: u.lastPathSegment?.substringAfterLast('/')

    private fun pastaImportados(ctx: Context): Uri {
        val arv = Uri.parse(Prefs.pasta)
        val raiz = DocumentsContract.getTreeDocumentId(arv)
        val cr = ctx.contentResolver
        cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(arv, raiz),
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
            null, null, null)?.use { c ->
            while (c.moveToNext()) if (c.getString(1) == PASTA && c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR)
                return DocumentsContract.buildDocumentUriUsingTree(arv, c.getString(0))
        }
        return DocumentsContract.createDocument(cr, DocumentsContract.buildDocumentUriUsingTree(arv, raiz), DocumentsContract.Document.MIME_TYPE_DIR, PASTA)
            ?: throw Exception("sem pasta")
    }

    /** Copia pra Recordings/Importados (vídeo vira .m4a só com o áudio). */
    private fun guardar(ctx: Context, u: Uri): Gravacao? {
        val cr = ctx.contentResolver
        val mime = cr.getType(u) ?: ""
        val nome = nomeDe(ctx, u)?.takeIf { it.isNotBlank() } ?: "Importado ${System.currentTimeMillis()}"
        val base = nome.substringBeforeLast('.').ifBlank { nome }
        val tmp = File(ctx.cacheDir, "import-${System.nanoTime()}.tmp")
        try {
            val (nomeFinal, tipo) = if (ehVideo(nome, mime)) {
                when (Audio.extrair(ctx, u, tmp)) {
                    "m4a" -> "$base.m4a" to "audio/mp4"
                    "webm" -> "$base.webm" to "audio/webm"
                    else -> { cr.openInputStream(u)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }; nome to mime.ifEmpty { "video/mp4" } }
                }
            } else {
                if (!mime.startsWith("audio") && nome.substringAfterLast('.', "").lowercase() !in setOf("m4a", "mp3", "wav", "ogg", "opus", "aac", "amr", "3gp", "flac", "webm")) return null
                cr.openInputStream(u)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                nome to mime.ifEmpty { "audio/mpeg" }
            }
            if (tmp.length() == 0L) return null
            val pasta = pastaImportados(ctx)
            val doc = DocumentsContract.createDocument(cr, pasta, tipo, nomeFinal) ?: return null
            cr.openOutputStream(doc)!!.use { o -> tmp.inputStream().use { it.copyTo(o) } }
            val real = nomeDe(ctx, doc) ?: nomeFinal
            return Gravacao(doc, real, tmp.length(), System.currentTimeMillis(), PASTA, pasta)
        } finally { tmp.delete() }
    }
}
