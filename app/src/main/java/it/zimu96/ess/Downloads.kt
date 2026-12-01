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

    /** Notifica "download completato": toccandola si apre il file con l'app giusta. */
    fun notifyDone(ctx: Context, name: String, uri: Uri, mime: String) {
        val ita = italian(ctx)
        ensureChannels(ctx)
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val id = uri.toString().hashCode()
        val pi = PendingIntent.getActivity(ctx, id, view, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(ctx, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(if (ita) "Download completato" else "Download complete")
            .setContentText(name)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        post(ctx, id, n)
        toast(ctx, (if (ita) "Scaricato: " else "Downloaded: ") + name)
        Log.i(TAG, "download completato: $name")
    }

    fun notifyFailed(ctx: Context, name: String, reason: String?) {
        val ita = italian(ctx)
        ensureChannels(ctx)
        val n = Notification.Builder(ctx, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(if (ita) "Download non riuscito" else "Download failed")
            .setContentText(name + (reason?.let { " · $it" } ?: ""))
            .setAutoCancel(true)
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
        cookie: String?
    ) {
        Log.i(TAG, "download: $name")
        when {
            // File creato dalla pagina: lo legge la pagina stessa e lo passa all'app a pezzi
            url.startsWith("blob:") -> {
                val token = files.begin(dest, name, mime)
                if (token == null) {
                    finish(ctx, dest, false)
                    notifyFailed(ctx, name, null)
                } else {
                    web.evaluateJavascript(blobScript(url, token), null)
                }
            }
            url.startsWith("data:") -> Thread {
                val ok = writeDataUrl(ctx, url, dest)
                finish(ctx, dest, ok)
                if (ok) notifyDone(ctx, name, dest, mime) else notifyFailed(ctx, name, null)
            }.start()
            else -> DownloadService.enqueue(ctx, url, dest, name, mime, userAgent, referer, insecureHost, cookie)
        }
    }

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
class FilesBridge(private val ctx: Context) {
    private class Open(val out: OutputStream, val dest: Uri, val name: String, val mime: String)

    private val open = ConcurrentHashMap<String, Open>()

    fun begin(dest: Uri, name: String, mime: String): String? {
        return try {
            val out = ctx.contentResolver.openOutputStream(dest, "w") ?: return null
            val token = UUID.randomUUID().toString()
            open[token] = Open(out, dest, name, mime)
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
        val good = try {
            o.out.close()
            ok
        } catch (e: Exception) {
            false
        }
        Downloads.finish(ctx, o.dest, good)
        if (good) Downloads.notifyDone(ctx, o.name, o.dest, o.mime) else Downloads.notifyFailed(ctx, o.name, error)
    }
}

/**
 * Scarica i file in sottofondo (continua anche se chiudi l'app), uno alla volta,
 * con la notifica di avanzamento e il tasto Annulla.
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
        val cookie: String?
    )

    private class Cancelled : Exception()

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
            cookie = intent.getStringExtra(EXTRA_COOKIE)
        )
        Downloads.ensureChannels(this)
        ServiceCompat.startForeground(this, FG_ID, progress(job, 0, -1), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        pending.incrementAndGet()
        executor.execute {
            run(job)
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

    private fun open(job: Job): HttpURLConnection {
        var current = URL(job.url)
        var hops = 0
        while (true) {
            val conn = current.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            // Certificato fatto in proprio: accettato solo per il server di casa a cui hai già detto di fidarti
            if (conn is HttpsURLConnection && job.insecureHost != null && current.host == job.insecureHost) {
                conn.sslSocketFactory = trustAll.socketFactory
                conn.hostnameVerifier = HostnameVerifier { h, _ -> h == job.insecureHost }
            }
            job.userAgent?.let { conn.setRequestProperty("User-Agent", it) }
            job.referer?.let { conn.setRequestProperty("Referer", it) }
            val cookie = if (hops == 0) {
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
            val code = conn.responseCode
            if (code in 300..399 && hops < 8) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location == null) throw IOException("HTTP $code")
                current = URL(current, location)
                hops++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IOException("HTTP $code")
            }
            return conn
        }
    }

    private fun run(job: Job) {
        var ok = false
        var wasCancelled = false
        var error: String? = null
        try {
            val conn = open(job)
            val total = conn.contentLengthLong
            val nm = getSystemService(NotificationManager::class.java)
            try {
                contentResolver.openOutputStream(job.dest, "w")!!.use { out ->
                    conn.inputStream.use { input ->
                        val buf = ByteArray(128 * 1024)
                        var done = 0L
                        var last = 0L
                        while (true) {
                            if (stopAll || job.id in cancelled) throw Cancelled()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = SystemClock.elapsedRealtime()
                            if (now - last > 700) {
                                last = now
                                try {
                                    nm.notify(FG_ID, progress(job, done, total))
                                } catch (e: SecurityException) {
                                    // notifiche non permesse
                                }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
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
            ok -> Downloads.notifyDone(this, job.name, job.dest, job.mime)
            wasCancelled -> Downloads.toast(this, (if (ita) "Download annullato: " else "Download cancelled: ") + job.name)
            else -> Downloads.notifyFailed(this, job.name, error)
        }
    }

    private fun progress(job: Job, done: Long, total: Long): Notification {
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
        val waiting = pending.get() - 1
        val queue = if (waiting > 0) (if (ita) " · altri $waiting in coda" else " · $waiting more queued") else ""
        return Notification.Builder(this, Downloads.CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(job.name)
            .setContentText(size + queue)
            .setProgress(100, if (total > 0) (done * 100 / total).toInt() else 0, total <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null as Icon?, if (ita) "Annulla" else "Cancel", cancel).build())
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
        private val nextId = AtomicInteger(0)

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
            cookie: String?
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
            ContextCompat.startForegroundService(ctx, i)
        }
    }
}
