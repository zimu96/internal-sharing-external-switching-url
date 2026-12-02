package it.zimu96.ess

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.text.format.Formatter
import android.util.Base64
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebView
import android.widget.Toast
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val TAG = "ISESU"

/** Nome e icona della sotto-app da cui arriva la notifica (es. FileBrowser Quantum). */
fun Notification.Builder.fromEntry(ctx: Context, entry: Entry?, icon: Icon? = null): Notification.Builder {
    if (entry == null) return this
    setSubText(entry.name)
    val large = icon ?: try {
        Icon.createWithBitmap(SiteIcons.badge(ctx, entry))
    } catch (e: Exception) {
        null
    }
    if (large != null) setLargeIcon(large)
    return this
}

/**
 * Download dei file dalle pagine (es. FileBrowser): nome giusto del file, scelta di dove salvarlo,
 * download in sottofondo con notifica, file "blob:" e "data:" creati dalla pagina.
 */
object Downloads {
    const val CHANNEL_PROGRESS = "download_in_corso"
    const val CHANNEL_DONE = "download_finiti"

    fun italian(ctx: Context): Boolean = when (Store(ctx).lang()) {
        LangMode.IT -> true
        LangMode.EN -> false
        LangMode.SYSTEM -> Locale.getDefault().language == "it"
    }

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ita = italian(ctx)
        if (nm.getNotificationChannel(CHANNEL_PROGRESS) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_PROGRESS, if (ita) "Download in corso" else "Downloads in progress", NotificationManager.IMPORTANCE_LOW)
            )
        }
        if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, if (ita) "Download finiti" else "Finished downloads", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    /** Toglie i caratteri che Android non accetta nei nomi dei file. */
    fun clean(name: String): String {
        val n = name.trim().replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_").trim()
        return if (n.isBlank() || n == "." || n == "..") "download" else n.take(200)
    }

    /** Nome del file dal Content-Disposition (anche "filename*=UTF-8''..." con accenti), altrimenti dall'indirizzo. */
    fun fileName(url: String, contentDisposition: String?, mime: String?): String {
        val cd = contentDisposition ?: ""
        Regex("filename\\*\\s*=\\s*([^']*)'[^']*'([^;]+)", RegexOption.IGNORE_CASE).find(cd)?.let { m ->
            val charset = m.groupValues[1].ifBlank { "UTF-8" }
            val n = try {
                URLDecoder.decode(m.groupValues[2].trim().trim('"').replace("+", "%2B"), charset)
            } catch (e: Exception) {
                null
            }
            if (!n.isNullOrBlank()) return clean(n)
        }
        Regex("filename\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(cd)?.let { return clean(it.groupValues[1]) }
        Regex("filename\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE).find(cd)?.let { return clean(it.groupValues[1].trim()) }
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime ?: "")
            return "download" + (ext?.let { ".$it" } ?: "")
        }
        return clean(URLUtil.guessFileName(url, null, mime))
    }

    /** Tipo del file dall'estensione del nome (così Android non aggiunge estensioni sbagliate). */
    fun mimeFor(name: String, fallback: String?): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val byExt = if (ext.isNotEmpty()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        return byExt ?: if (ext.isEmpty() && !fallback.isNullOrBlank()) fallback else "application/octet-stream"
    }

    /** Crea il file nella cartella Download del telefono. */
    fun createInDownloads(ctx: Context, name: String, mime: String): Uri? = try {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    } catch (e: Exception) {
        Log.w(TAG, "impossibile creare il file in Download: $e")
        null
    }

    /** Crea il file nella cartella scelta dall'utente (permesso salvato). */
    fun createInFolder(ctx: Context, tree: Uri, name: String, mime: String): Uri? = try {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        DocumentsContract.createDocument(ctx.contentResolver, parent, mime, name)
    } catch (e: Exception) {
        Log.w(TAG, "impossibile creare il file nella cartella scelta: $e")
        null
    }

    /** true se l'app può ancora scrivere nella cartella scelta. */
    fun folderUsable(ctx: Context, tree: Uri?): Boolean =
        tree != null && ctx.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }

    /** Nome leggibile della cartella scelta, es. "Memoria interna/Download/NAS". */
    fun folderLabel(ctx: Context, tree: Uri?): String {
        if (tree == null) return ""
        val id = try {
            DocumentsContract.getTreeDocumentId(tree)
        } catch (e: Exception) {
            return tree.toString()
        }
        val volume = id.substringBefore(':')
        val path = id.substringAfter(':', "")
        val base = if (volume == "primary") (if (italian(ctx)) "Memoria interna" else "Internal storage") else volume
        return if (path.isEmpty()) base else "$base/$path"
    }

    /** Fine del download: rende visibile il file, oppure lo cancella se il download non è riuscito. */
    fun finish(ctx: Context, uri: Uri, ok: Boolean) {
        try {
            if (uri.authority == MediaStore.AUTHORITY) {
                if (ok) {
                    ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                } else {
                    ctx.contentResolver.delete(uri, null, null)
                }
            } else if (!ok) {
                DocumentsContract.deleteDocument(ctx.contentResolver, uri)
            }
        } catch (e: Exception) {
            Log.w(TAG, "chiusura download: $e")
        }
    }

    fun toast(ctx: Context, text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(ctx.applicationContext, text, Toast.LENGTH_LONG).show() }
    }

    private fun post(ctx: Context, id: Int, n: Notification) {
        try {
            ctx.getSystemService(NotificationManager::class.java).notify(id, n)
        } catch (e: SecurityException) {
            // notifiche non permesse
        }
    }

    fun entryById(ctx: Context, id: String?): Entry? = id?.let { i -> Store(ctx).load().firstOrNull { it.id == i } }

    /**
     * Notifica "download completato": toccandola si apre il file con l'app scelta
     * (la prima volta si sceglie, con «Sempre» l'app se la ricorda per quel tipo di file).
     */
    fun notifyDone(ctx: Context, name: String, uri: Uri, mime: String, entry: Entry?) {
        val ita = italian(ctx)
        ensureChannels(ctx)
        val open = Intent(ctx, OpenFileActivity::class.java)
            .setDataAndType(uri, mime)
            .putExtra(OpenWith.EXTRA_NAME, name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val id = uri.toString().hashCode()
        val pi = PendingIntent.getActivity(ctx, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(ctx, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(if (ita) "Download completato" else "Download complete")
            .setContentText(name)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .fromEntry(ctx, entry)
            .build()
        post(ctx, id, n)
        toast(ctx, (if (ita) "Scaricato: " else "Downloaded: ") + name)
        Log.i(TAG, "download completato: $name")
    }

    fun notifyFailed(ctx: Context, name: String, reason: String?, entry: Entry?) {
        val ita = italian(ctx)
        ensureChannels(ctx)
        val n = Notification.Builder(ctx, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(if (ita) "Download non riuscito" else "Download failed")
            .setContentText(name + (reason?.let { " · $it" } ?: ""))
            .setAutoCancel(true)
            .fromEntry(ctx, entry)
            .build()
        post(ctx, (name + "errore").hashCode(), n)
        toast(ctx, (if (ita) "Download non riuscito: " else "Download failed: ") + name)
        Log.w(TAG, "download non riuscito: $name ($reason)")
    }

    private fun writeDataUrl(ctx: Context, url: String, dest: Uri): Boolean = try {
        val comma = url.indexOf(',')
        val meta = url.substring(5, comma)
        val payload = url.substring(comma + 1)
        val bytes = if (meta.endsWith(";base64", ignoreCase = true)) {
            Base64.decode(payload, Base64.DEFAULT)
        } else {
            URLDecoder.decode(payload.replace("+", "%2B"), "UTF-8").toByteArray()
        }
        ctx.contentResolver.openOutputStream(dest, "w")!!.use { it.write(bytes) }
        true
    } catch (e: Exception) {
        Log.w(TAG, "file data: non salvato: $e")
        false
    }

    /** Avvia il download di [url] nel file [dest] già creato. */
    fun start(
        ctx: Context,
        web: WebView,
        files: FilesBridge,
        url: String,
        dest: Uri,
        name: String,
        mime: String,
        userAgent: String?,
        referer: String?,
        insecureHost: String?,
        cookie: String?,
        entry: Entry?
    ) {
        Log.i(TAG, "download: $name")
        when {
            // File creato dalla pagina: lo legge la pagina stessa e lo passa all'app a pezzi
            url.startsWith("blob:") -> {
                val token = files.begin(dest, name, mime)
                if (token == null) {
                    finish(ctx, dest, false)
                    notifyFailed(ctx, name, null, entry)
                } else {
                    web.evaluateJavascript(blobScript(url, token), null)
                }
            }
            url.startsWith("data:") -> Thread {
                val ok = writeDataUrl(ctx, url, dest)
                finish(ctx, dest, ok)
                if (ok) notifyDone(ctx, name, dest, mime, entry) else notifyFailed(ctx, name, null, entry)
            }.start()
            else -> DownloadService.enqueue(ctx, url, dest, name, mime, userAgent, referer, insecureHost, cookie, entry?.id)
        }
    }

    /** true se l'app sta scaricando qualcosa (allora al cambio di rete la pagina non si ricarica da sola). */
    fun busy(): Boolean = DownloadService.active.get() > 0 || FilesBridge.active.get() > 0

    private fun blobScript(url: String, token: String): String = """
(async function (u, t) {
  try {
    var b = (window.__isesuBlob && window.__isesuBlob(u)) || await (await fetch(u)).blob();
    var step = 786432, pos = 0;
    while (pos < b.size) {
      var buf = new Uint8Array(await b.slice(pos, pos + step).arrayBuffer());
      var s = '';
      for (var i = 0; i < buf.length; i += 32768) s += String.fromCharCode.apply(null, buf.subarray(i, i + 32768));
      if (!IsesuFiles.chunk(t, btoa(s))) return;
      pos += step;
    }
    IsesuFiles.end(t, true, '');
  } catch (e) {
    IsesuFiles.end(t, false, String(e));
  }
})(${JSONObject.quote(url)}, ${JSONObject.quote(token)});
"""

    /**
     * Script messo in ogni pagina: ricorda il nome dei file dei link "download" e tiene da parte
     * i file creati dalla pagina (blob), che spesso vengono cancellati subito dopo il clic.
     */
    const val SCRIPT = """
(function () {
  if (window.__isesuFiles) return;
  window.__isesuFiles = true;
  var blobs = new Map(), names = {};
  try {
    var cou = URL.createObjectURL, rev = URL.revokeObjectURL;
    URL.createObjectURL = function (o) {
      var u = cou.apply(URL, arguments);
      try { if (o instanceof Blob) blobs.set(u, o); } catch (e) {}
      return u;
    };
    URL.revokeObjectURL = function (u) {
      setTimeout(function () { blobs.delete(u); }, 120000);
      return rev.apply(URL, arguments);
    };
  } catch (e) {}
  function remember(a) {
    try { if (a && a.hasAttribute && a.hasAttribute('download')) names[a.href] = a.getAttribute('download') || ''; } catch (e) {}
  }
  document.addEventListener('click', function (e) {
    var t = e.target;
    remember(t && t.closest ? t.closest('a[download]') : null);
  }, true);
  try {
    var ac = HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click = function () { remember(this); return ac.apply(this, arguments); };
  } catch (e) {}
  window.__isesuName = function (u) { return names[u] || ''; };
  window.__isesuBlob = function (u) { return blobs.get(u); };
})();
"""
}

/** Utente e password inseriti nelle pagine con accesso del browser: servono anche ai download. */
object AuthCache {
    private val map = ConcurrentHashMap<String, String>()

    fun put(host: String, user: String, pass: String) {
        map[host] = "Basic " + Base64.encodeToString("$user:$pass".toByteArray(), Base64.NO_WRAP)
    }

    fun header(host: String?): String? = host?.let { map[it] }
}

/** Riceve dalla pagina i pezzi dei file "blob" e li scrive nel file scelto. */
class FilesBridge(private val ctx: Context, private val entry: Entry?) {
    private class Open(val out: OutputStream, val dest: Uri, val name: String, val mime: String)

    private val open = ConcurrentHashMap<String, Open>()

    companion object {
        /** File che le pagine stanno ancora passando all'app. */
        val active = AtomicInteger(0)
    }

    fun begin(dest: Uri, name: String, mime: String): String? {
        return try {
            val out = ctx.contentResolver.openOutputStream(dest, "w") ?: return null
            val token = UUID.randomUUID().toString()
            open[token] = Open(out, dest, name, mime)
            active.incrementAndGet()
            token
        } catch (e: Exception) {
            null
        }
    }

    @JavascriptInterface
    fun chunk(token: String, b64: String): Boolean {
        val o = open[token] ?: return false
        return try {
            o.out.write(Base64.decode(b64, Base64.DEFAULT))
            true
        } catch (e: Exception) {
            end(token, false, e.toString())
            false
        }
    }

    @JavascriptInterface
    fun end(token: String, ok: Boolean, error: String?) {
        val o = open.remove(token) ?: return
        active.decrementAndGet()
        val good = try {
            o.out.close()
            ok
        } catch (e: Exception) {
            false
        }
        Downloads.finish(ctx, o.dest, good)
        if (good) Downloads.notifyDone(ctx, o.name, o.dest, o.mime, entry) else Downloads.notifyFailed(ctx, o.name, error, entry)
    }
}

/**
 * Scarica i file in sottofondo (continua anche se chiudi l'app), uno alla volta,
 * con la notifica di avanzamento e il tasto Annulla.
 * Se la rete cambia a metà (es. esci di casa) riprende dall'altro indirizzo dal punto in cui era arrivato.
 */
class DownloadService : Service() {
    private class Job(
        val id: Int,
        val url: String,
        val dest: Uri,
        val name: String,
        val mime: String,
        val userAgent: String?,
        val referer: String?,
        val insecureHost: String?,
        val cookie: String?,
        val entry: Entry?
    ) {
        /** Icona della sotto-app per le notifiche (calcolata una volta). */
        var icon: Icon? = null
    }

    private class Cancelled : Exception()

    /** Risposta del server che non si risolve riprovando (es. 401, 404). */
    private class HttpStatus(code: Int) : IOException("HTTP $code")

    private val executor = Executors.newSingleThreadExecutor()
    private val pending = AtomicInteger(0)
    private val cancelled: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var stopAll = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelled.add(intent.getIntExtra(EXTRA_ID, -1))
            if (pending.get() == 0) stopSelf()
            return START_NOT_STICKY
        }
        val url = intent?.getStringExtra(EXTRA_URL)
        val dest = intent?.data
        if (url == null || dest == null) {
            if (pending.get() == 0) stopSelf()
            return START_NOT_STICKY
        }
        val job = Job(
            id = nextId.incrementAndGet(),
            url = url,
            dest = dest,
            name = intent.getStringExtra(EXTRA_NAME) ?: "download",
            mime = intent.getStringExtra(EXTRA_MIME) ?: "application/octet-stream",
            userAgent = intent.getStringExtra(EXTRA_UA),
            referer = intent.getStringExtra(EXTRA_REFERER),
            insecureHost = intent.getStringExtra(EXTRA_INSECURE),
            cookie = intent.getStringExtra(EXTRA_COOKIE),
            entry = Downloads.entryById(this, intent.getStringExtra(EXTRA_ENTRY))
        )
        Downloads.ensureChannels(this)
        ServiceCompat.startForeground(this, FG_ID, progress(job, 0, -1, false), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        pending.incrementAndGet()
        active.incrementAndGet()
        executor.execute {
            try {
                run(job)
            } finally {
                active.decrementAndGet()
            }
            if (pending.decrementAndGet() == 0) {
                main.post {
                    if (pending.get() == 0) {
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    // Android limita il tempo dei download in sottofondo (6 ore al giorno): si ferma in modo pulito
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopAll = true
        stopSelf()
    }

    override fun onDestroy() {
        stopAll = true
        executor.shutdown()
        super.onDestroy()
    }

    /** Apre la connessione a [start]; from > 0 = chiede solo il resto del file (ripresa). */
    private fun open(job: Job, start: String, from: Long): HttpURLConnection {
        val startHost = URL(start).host
        var current = URL(start)
        var hops = 0
        while (true) {
            val conn = current.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 45000
            // Certificato fatto in proprio: accettato solo per il server di casa a cui hai già detto di fidarti
            if (conn is HttpsURLConnection && job.insecureHost != null && current.host == job.insecureHost) {
                conn.sslSocketFactory = trustAll.socketFactory
                conn.hostnameVerifier = HostnameVerifier { h, _ -> h == job.insecureHost }
            }
            job.userAgent?.let { conn.setRequestProperty("User-Agent", it) }
            job.referer?.let { conn.setRequestProperty("Referer", it) }
            if (from > 0) conn.setRequestProperty("Range", "bytes=$from-")
            // Cookie del login: quelli passati dalla pagina, oppure quelli salvati per l'altro indirizzo
            val cookie = if (hops == 0 && start == job.url) {
                job.cookie
            } else {
                try {
                    CookieManager.getInstance().getCookie(current.toString())
                } catch (e: Exception) {
                    null
                }
            }
            cookie?.let { conn.setRequestProperty("Cookie", it) }
            AuthCache.header(current.host)?.let { conn.setRequestProperty("Authorization", it) }
            // Cloudflare Access: token di servizio solo verso l'indirizzo esterno di questo servizio
            job.entry?.accessHeaders(current.toString())?.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code in 300..399 && hops < 8) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location == null) throw IOException("HTTP $code")
                current = URL(current, location)
                hops++
                continue
            }
            if (code == 416 && from > 0) return conn
            if (code !in 200..299) {
                conn.disconnect()
                if (code == 408 || code == 429 || code >= 500) throw IOException("HTTP $code")
                throw HttpStatus(code)
            }
            // Sull'altro indirizzo risponde un altro sito (es. la pagina di accesso di Cloudflare): non è il file
            if (start != job.url && !current.host.equals(startHost, ignoreCase = true)) {
                conn.disconnect()
                throw HttpStatus(401)
            }
            return conn
        }
    }

    /** Totale del file da "Content-Range: bytes 100-999/1000". */
    private fun rangeTotal(conn: HttpURLConnection): Long? =
        conn.getHeaderField("Content-Range")?.substringAfterLast('/')?.trim()?.toLongOrNull()

    /**
     * Indirizzo da cui riprendere dopo un cambio di rete: la stessa pagina sull'altro indirizzo
     * (interno <-> esterno), se adesso è quello giusto. null = riprova lo stesso.
     */
    private fun alternativeUrl(job: Job, url: String): String? {
        val entry = Downloads.entryById(this, job.entry?.id) ?: return null
        val bases = listOf(NetworkSwitch.normalizeUrl(entry.internalUrl, true), NetworkSwitch.normalizeUrl(entry.externalUrl, false))
            .filter { it.isNotBlank() }
        val old = bases.firstOrNull { url.startsWith(it.trimEnd('/')) } ?: return null
        val best = try {
            NetworkSwitch.resolve(this, entry, Downloads.italian(this)).url
        } catch (e: Exception) {
            return null
        }
        if (best.isBlank() || best.trimEnd('/') == old.trimEnd('/')) return null
        return NetworkSwitch.switchUrl(url, old, best)
    }

    private fun show(n: Notification) {
        try {
            getSystemService(NotificationManager::class.java).notify(FG_ID, n)
        } catch (e: SecurityException) {
            // notifiche non permesse
        }
    }

    /** Aspetta un po' prima di riprovare, ma si ferma subito se il download viene annullato. */
    private fun pause(job: Job, millis: Long) {
        var left = millis
        while (left > 0) {
            if (stopAll || job.id in cancelled) throw Cancelled()
            Thread.sleep(250)
            left -= 250
        }
    }

    private fun run(job: Job) {
        var ok = false
        var wasCancelled = false
        var error: String? = null
        try {
            // File aperto in modo da poter ripartire da capo se il server non sa riprendere
            val pfd = try {
                contentResolver.openFileDescriptor(job.dest, "rwt")
            } catch (e: Exception) {
                null
            }
            val out: OutputStream = pfd?.let { ParcelFileDescriptor.AutoCloseOutputStream(it) }
                ?: contentResolver.openOutputStream(job.dest, "w")
                ?: throw IOException("file non scrivibile")
            val channel = (out as? FileOutputStream)?.channel
            try {
                var url = job.url
                var done = 0L
                var total = -1L
                var lastProgress = SystemClock.elapsedRealtime()
                while (true) {
                    if (stopAll || job.id in cancelled) throw Cancelled()
                    try {
                        val conn = open(job, url, done)
                        try {
                            val code = conn.responseCode
                            if (code == 416) {
                                // Il server dice che non manca niente
                                if (total > 0 && done >= total) break
                                throw HttpStatus(416)
                            }
                            if (done > 0 && code != 206) {
                                // Il server non sa riprendere: si ricomincia da capo nello stesso file
                                if (channel == null) throw HttpStatus(code)
                                Log.i(TAG, "il server non riprende: ricomincio $url")
                                channel.truncate(0)
                                channel.position(0)
                                done = 0
                            }
                            val len = conn.contentLengthLong
                            total = if (code == 206) rangeTotal(conn) ?: (if (len > 0) done + len else total) else len
                            conn.inputStream.use { input ->
                                val buf = ByteArray(128 * 1024)
                                var last = 0L
                                while (true) {
                                    if (stopAll || job.id in cancelled) throw Cancelled()
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    done += n
                                    val now = SystemClock.elapsedRealtime()
                                    lastProgress = now
                                    if (now - last > 700) {
                                        last = now
                                        show(progress(job, done, total, false))
                                    }
                                }
                            }
                        } finally {
                            conn.disconnect()
                        }
                        if (total > 0 && done < total) throw IOException("download interrotto")
                        break
                    } catch (e: Cancelled) {
                        throw e
                    } catch (e: HttpStatus) {
                        throw e
                    } catch (e: IOException) {
                        // Rete persa o cambiata: aspetta e riprende (anche dall'altro indirizzo) per al massimo 2 minuti
                        if (SystemClock.elapsedRealtime() - lastProgress > 120_000) throw e
                        Log.i(TAG, "download interrotto ($e): riprendo da $done byte")
                        show(progress(job, done, total, true))
                        pause(job, 4000)
                        alternativeUrl(job, url)?.let {
                            Log.i(TAG, "download: passo all'altro indirizzo $it")
                            url = it
                        }
                    }
                }
                out.flush()
            } finally {
                try {
                    out.close() // chiude anche il file
                } catch (e: Exception) {
                    // già chiuso
                }
            }
            ok = true
        } catch (e: Cancelled) {
            wasCancelled = true
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        }
        Downloads.finish(this, job.dest, ok)
        val ita = Downloads.italian(this)
        when {
            ok -> Downloads.notifyDone(this, job.name, job.dest, job.mime, job.entry)
            wasCancelled -> Downloads.toast(this, (if (ita) "Download annullato: " else "Download cancelled: ") + job.name)
            else -> Downloads.notifyFailed(this, job.name, error, job.entry)
        }
    }

    private fun progress(job: Job, done: Long, total: Long, waiting: Boolean): Notification {
        val ita = Downloads.italian(this)
        val cancel = PendingIntent.getService(
            this,
            job.id,
            Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL).putExtra(EXTRA_ID, job.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val size = if (total > 0) {
            Formatter.formatShortFileSize(this, done) + " / " + Formatter.formatShortFileSize(this, total)
        } else {
            Formatter.formatShortFileSize(this, done)
        }
        val waitingFor = pending.get() - 1
        val queue = if (waitingFor > 0) (if (ita) " · altri $waitingFor in coda" else " · $waitingFor more queued") else ""
        val text = if (waiting) {
            (if (ita) "In attesa della rete… riprende da " else "Waiting for the network… resumes from ") + size
        } else {
            size + queue
        }
        if (job.entry != null && job.icon == null) {
            job.icon = try {
                Icon.createWithBitmap(SiteIcons.badge(this, job.entry))
            } catch (e: Exception) {
                null
            }
        }
        return Notification.Builder(this, Downloads.CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(job.name)
            .setContentText(text)
            .setProgress(100, if (total > 0) (done * 100 / total).toInt() else 0, total <= 0 || waiting)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null as Icon?, if (ita) "Annulla" else "Cancel", cancel).build())
            .fromEntry(this, job.entry, job.icon)
            .build()
    }

    companion object {
        private const val FG_ID = 4242
        private const val ACTION_CANCEL = "it.zimu96.ess.ANNULLA_DOWNLOAD"
        private const val EXTRA_ID = "id"
        private const val EXTRA_URL = "url"
        private const val EXTRA_NAME = "nome"
        private const val EXTRA_MIME = "tipo"
        private const val EXTRA_UA = "ua"
        private const val EXTRA_REFERER = "referer"
        private const val EXTRA_INSECURE = "insicuro"
        private const val EXTRA_COOKIE = "cookie"
        private const val EXTRA_ENTRY = "indirizzo"
        private val nextId = AtomicInteger(0)

        /** Download in corso o in coda. */
        val active = AtomicInteger(0)

        private val trustAll: SSLContext by lazy {
            SSLContext.getInstance("TLS").apply {
                init(null, arrayOf<TrustManager>(object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                    override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                    override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
                }), SecureRandom())
            }
        }

        fun enqueue(
            ctx: Context,
            url: String,
            dest: Uri,
            name: String,
            mime: String,
            userAgent: String?,
            referer: String?,
            insecureHost: String?,
            cookie: String?,
            entryId: String?
        ) {
            val i = Intent(ctx, DownloadService::class.java)
                .setData(dest)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_MIME, mime)
                .putExtra(EXTRA_UA, userAgent)
                .putExtra(EXTRA_REFERER, referer)
                .putExtra(EXTRA_INSECURE, insecureHost)
                .putExtra(EXTRA_COOKIE, cookie)
                .putExtra(EXTRA_ENTRY, entryId)
            ContextCompat.startForegroundService(ctx, i)
        }
    }
}
