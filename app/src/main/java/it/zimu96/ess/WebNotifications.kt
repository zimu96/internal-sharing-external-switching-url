package it.zimu96.ess

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView

/**
 * Notifiche dei siti: le pagine aperte nell'app possono usare la normale API "Notification"
 * del browser e qui diventano notifiche di Android (funzionano finché l'app è aperta o in sottofondo).
 */
object WebNotifications {
    private const val CHANNEL = "siti"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Notifiche dei siti", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "Notifiche mandate dalle pagine aperte nell'app"
            nm.createNotificationChannel(ch)
        }
    }

    fun allowed(ctx: Context): Boolean {
        val perm = Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return perm && ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    fun show(ctx: Context, site: String, title: String, body: String, tag: String) {
        if (!allowed(ctx)) return
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title.ifBlank { site })
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setSubText(site)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        val id = (site + "|" + tag.ifBlank { title + body }).hashCode()
        try {
            ctx.getSystemService(NotificationManager::class.java).notify(id, n)
        } catch (e: SecurityException) {
            // permesso tolto nel frattempo
        }
    }

    /** Sostituisce window.Notification della pagina con una versione che passa dall'app. */
    const val SCRIPT = """
(function () {
  var B = window.IsesuBridge;
  if (!B) return;
  function N(title, opts) {
    opts = opts || {};
    this.title = String(title);
    this.body = opts.body ? String(opts.body) : '';
    this.tag = opts.tag ? String(opts.tag) : '';
    this.onclick = null; this.onshow = null; this.onclose = null; this.onerror = null;
    B.show(this.title, this.body, this.tag);
    var self = this;
    setTimeout(function () { if (typeof self.onshow === 'function') self.onshow(); }, 0);
  }
  N.prototype.close = function () {};
  N.prototype.addEventListener = function () {};
  N.prototype.removeEventListener = function () {};
  Object.defineProperty(N, 'permission', { get: function () { return B.permission(); } });
  N.requestPermission = function (cb) {
    return new Promise(function (resolve) {
      window.__isesuPerm = function (state) { if (typeof cb === 'function') cb(state); resolve(state); };
      B.requestPermission();
    });
  };
  N.maxActions = 0;
  try { window.Notification = N; } catch (e) {}
})();
"""
}

/** Ponte JavaScript -> Android usato dallo script qui sopra. */
class WebNotificationBridge(
    private val ctx: Context,
    private val site: String,
    private val webView: WebView,
    private val onRequest: ((Boolean) -> Unit) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun permission(): String = if (WebNotifications.allowed(ctx)) "granted" else "default"

    @JavascriptInterface
    fun requestPermission() {
        main.post {
            if (WebNotifications.allowed(ctx)) answer(true) else onRequest { answer(it) }
        }
    }

    @JavascriptInterface
    fun show(title: String?, body: String?, tag: String?) {
        WebNotifications.show(ctx, site, title ?: "", body ?: "", tag ?: "")
    }

    private fun answer(granted: Boolean) {
        main.post {
            webView.evaluateJavascript(
                "window.__isesuPerm && window.__isesuPerm('${if (granted) "granted" else "denied"}')",
                null
            )
        }
    }
}
