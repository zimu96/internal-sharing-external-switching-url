package it.zimu96.ess

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Condivisione di qualcosa che non è un file vero (un collegamento a un file su internet, o del testo).
 * Il file non è sul telefono, quindi FileBrowser non lo può prendere da solo: l'app lo scarica nella sua cache
 * (o salva il testo in un .txt) e poi lo passa alla sotto-app come un file normale, con un indirizzo
 * «content://» della propria cartella condivisa (FileProvider). La cache si svuota dei file vecchi a ogni uso.
 */
object SharedCache {
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000

    private fun dir(ctx: Context): File = File(ctx.cacheDir, "shared").apply { mkdirs() }

    /** Cancella i file condivisi più vecchi di un giorno. */
    fun cleanup(ctx: Context) {
        try {
            val now = System.currentTimeMillis()
            dir(ctx).listFiles()?.filter { now - it.lastModified() > MAX_AGE_MS }?.forEach { it.delete() }
        } catch (e: Exception) {
            // non importante
        }
    }

    fun uriFor(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.shared", f)

    // File passati alla pagina per il caricamento: si cancellano appena la pagina ha finito di caricare
    private val handed = mutableSetOf<File>()

    /** Segna come «passati alla pagina» i file di questa cartella condivisa (gli altri indirizzi si ignorano). */
    @Synchronized
    fun markHanded(ctx: Context, uris: List<Uri>) {
        uris.filter { it.authority == "${ctx.packageName}.shared" }.forEach { u ->
            u.lastPathSegment?.let { handed.add(File(dir(ctx), it)) }
        }
    }

    @Synchronized
    fun hasHanded(): Boolean = handed.isNotEmpty()

    /** Cancella dal telefono i file già caricati. */
    @Synchronized
    fun deleteHanded() {
        handed.forEach { try { it.delete() } catch (e: Exception) { /* non importante */ } }
        handed.clear()
    }

    /** Testo condiviso (EXTRA_TEXT o ClipData di tipo testo), se c'è. */
    fun textOf(ctx: Context, i: Intent): String? {
        i.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { return it }
        val clip = i.clipData ?: return null
        for (k in 0 until clip.itemCount) {
            val t = try { clip.getItemAt(k)?.coerceToText(ctx)?.toString() } catch (e: Exception) { null }
            if (!t.isNullOrBlank() && clip.getItemAt(k)?.uri == null) return t
        }
        return null
    }

    /** Primo indirizzo http/https dentro un testo, se c'è. */
    fun firstUrl(text: String?): String? =
        text?.let { Regex("https?://[^\\s<>\"']+").find(it)?.value?.trimEnd('.', ',', ')', ';') }

    /** Descrizione breve di cosa è arrivato, per il messaggio quando non c'è niente da caricare. */
    fun describe(i: Intent): String {
        val parts = mutableListOf<String>()
        parts.add("azione ${i.action?.substringAfterLast('.') ?: "?"}")
        parts.add("tipo ${i.type ?: "?"}")
        parts.add(
            when {
                i.hasExtra(Intent.EXTRA_STREAM) -> "con un allegato non utilizzabile"
                i.hasExtra(Intent.EXTRA_TEXT) -> "con testo vuoto"
                else -> "senza file né testo"
            }
        )
        return parts.joinToString(", ")
    }

    private fun safeName(raw: String?): String {
        val n = (raw ?: "").substringAfterLast('/').replace(Regex("[\\u0000-\\u001f\\\\:*?\"<>|]"), "_").trim().take(120)
        return n.ifBlank { "download" }
    }

    private fun uniqueFile(ctx: Context, name: String): File {
        var f = File(dir(ctx), name)
        var n = 1
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        while (f.exists()) {
            f = File(dir(ctx), name.substring(0, dot) + " ($n)" + name.substring(dot))
            n++
        }
        return f
    }

    /** Nome del file dal server (Content-Disposition) o dalla fine dell'indirizzo. */
    private fun nameFrom(url: URL, disposition: String?): String {
        disposition?.let { d ->
            Regex("filename\\*=(?:UTF-8|utf-8)''([^;]+)").find(d)?.groupValues?.get(1)?.let {
                return safeName(try { URLDecoder.decode(it, "UTF-8") } catch (e: Exception) { it })
            }
            Regex("filename=\"?([^\";]+)\"?").find(d)?.groupValues?.get(1)?.let { return safeName(it) }
        }
        val last = url.path.substringAfterLast('/')
        return safeName(try { URLDecoder.decode(last, "UTF-8") } catch (e: Exception) { last })
    }

    /** Salva un testo in un file .txt nella cache. */
    suspend fun writeText(ctx: Context, text: String): File = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val f = uniqueFile(ctx, "Testo-$stamp.txt")
        f.writeText(text)
        f
    }

    /** Scarica un indirizzo http/https nella cache. onProgress = 0..100, o -1 se la dimensione non è nota. */
    suspend fun download(ctx: Context, address: String, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        var url = URL(address)
        if (url.protocol != "http" && url.protocol != "https") throw java.io.IOException("indirizzo non valido")
        var hops = 0
        while (true) {
            ensureActive()
            val conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) ISESURL")
            val code = conn.responseCode
            if (code in 300..399 && hops < 8) {
                val loc = conn.getHeaderField("Location") ?: throw java.io.IOException("HTTP $code")
                conn.disconnect()
                url = URL(url, loc)
                if (url.protocol != "http" && url.protocol != "https") throw java.io.IOException("indirizzo non valido")
                hops++
                continue
            }
            if (code != 200) {
                conn.disconnect()
                throw java.io.IOException("HTTP $code")
            }
            val out = uniqueFile(ctx, nameFrom(url, conn.getHeaderField("Content-Disposition")))
            val total = conn.contentLengthLong
            var done = 0L
            try {
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            onProgress(if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else -1)
                        }
                    }
                }
            } catch (e: Exception) {
                out.delete()
                throw e
            } finally {
                conn.disconnect()
            }
            return@withContext out
        }
        throw java.io.IOException("download non riuscito")
    }
}

/**
 * Finestra di conferma per un collegamento o un testo condiviso: scarica (o salva) il file e lo passa alla sotto-app.
 * [fixed] = servizio già scelto (sotto-app del menu Condividi o unico servizio); altrimenti prima si sceglie dall'elenco.
 */
@Composable
fun LinkShareDialog(
    targets: List<Entry>,
    fixed: Entry?,
    url: String?,
    text: String,
    onDone: (Entry, Uri) -> Unit,
    onCancel: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf(fixed ?: targets.singleOrNull()) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val sFail = tr(
        "Non riesco a scaricare il file. Controlla il collegamento e la rete.",
        "Cannot download the file. Check the link and the network."
    )
    val t = target
    if (t == null) {
        ShareDialog(targets, 1, onPick = { target = it }, onCancel = onCancel)
        return
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        title = {
            Text(
                if (url != null) tr("Scaricare e caricare?", "Download and upload?")
                else tr("Caricare il testo come file?", "Upload the text as a file?")
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (url != null) {
                        tr(
                            "Quello che hai condiviso è un collegamento, non un file: non è sul telefono. L'app lo scarica sul telefono e poi lo carica su ${t.name}:",
                            "What you shared is a link, not a file: it is not on the phone. The app downloads it to the phone and then uploads it to ${t.name}:"
                        )
                    } else {
                        tr(
                            "Quello che hai condiviso è del testo. Diventa un file .txt e viene caricato su ${t.name}:",
                            "What you shared is text. It becomes a .txt file and is uploaded to ${t.name}:"
                        )
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Text(url ?: text.take(300), style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
                if (busy) {
                    if (progress in 0..100) {
                        LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    error = null
                    job = scope.launch {
                        try {
                            val f = if (url != null) SharedCache.download(ctx, url) { p -> progress = p } else SharedCache.writeText(ctx, text)
                            onDone(t, SharedCache.uriFor(ctx, f))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = sFail
                            busy = false
                        }
                    }
                }
            ) { Text(if (url != null) tr("Scarica e carica", "Download and upload") else tr("Carica", "Upload")) }
        },
        dismissButton = {
            TextButton(onClick = {
                job?.cancel()
                onCancel()
            }) { Text(tr("Annulla", "Cancel")) }
        }
    )
}
