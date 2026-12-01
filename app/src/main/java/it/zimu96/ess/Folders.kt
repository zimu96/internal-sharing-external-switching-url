package it.zimu96.ess

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.webkit.JavascriptInterface
import org.json.JSONArray

/**
 * Caricamento di una cartella intera, con le sottocartelle.
 *
 * Il WebView di Android non sa scegliere una cartella: quando la pagina la chiede (campo "webkitdirectory")
 * l'app apre la scelta cartella di Android, elenca tutti i file e dà alla pagina anche il percorso di
 * ognuno (es. "Foto/2025/mare.jpg"), come fa un browser per PC.
 */
object FolderUpload {
    @Volatile
    private var requestedAt = 0L

    @Volatile
    private var lastPaths = "[]"

    /** La pagina sta per chiedere una cartella. */
    fun request() {
        requestedAt = SystemClock.uptimeMillis()
    }

    /** true se la scelta file appena aperta è per una cartella (richiesta negli ultimi secondi). */
    fun takeRequest(): Boolean {
        val asked = requestedAt != 0L && SystemClock.uptimeMillis() - requestedAt < 5000
        requestedAt = 0L
        return asked
    }

    fun setPaths(paths: List<String>) {
        lastPaths = JSONArray(paths).toString()
    }

    fun clearPaths() {
        lastPaths = "[]"
    }

    fun paths(): String = lastPaths

    /** Tutti i file della cartella scelta e delle sue sottocartelle, con il percorso a partire dalla cartella. */
    fun list(ctx: Context, tree: Uri): List<Pair<Uri, String>> {
        val resolver = ctx.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val rootName = resolver.query(
            DocumentsContract.buildDocumentUriUsingTree(tree, rootId),
            arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null
        )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Cartella"

        val out = mutableListOf<Pair<Uri, String>>()
        val todo = ArrayDeque<Pair<String, String>>()
        todo.add(rootId to rootName)
        while (todo.isNotEmpty()) {
            val (id, prefix) = todo.removeLast()
            resolver.query(
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, id),
                arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val childId = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val path = "$prefix/$name"
                    if (c.getString(2) == Document.MIME_TYPE_DIR) {
                        todo.add(childId to path)
                    } else {
                        out.add(DocumentsContract.buildDocumentUriUsingTree(tree, childId) to path)
                    }
                }
            }
        }
        return out.sortedBy { it.second.lowercase() }
    }

    /**
     * Script nella pagina: segnala all'app quando si apre un campo "cartella" e, appena arrivano i file,
     * scrive in ognuno il suo percorso (webkitRelativePath) prima che la pagina li legga.
     */
    const val SCRIPT = """
(function () {
  if (window.__isesuFolders) return;
  window.__isesuFolders = true;
  var B = window.IsesuFolders;
  if (!B) return;
  function isDir(el) {
    return !!el && el.tagName === 'INPUT' && el.type === 'file' &&
      (el.webkitdirectory || el.hasAttribute('webkitdirectory') || el.hasAttribute('directory'));
  }
  function fix(e) {
    var el = e.target;
    if (!isDir(el) || !el.files || !el.files.length) return;
    var paths;
    try { paths = JSON.parse(B.paths() || '[]'); } catch (x) { paths = []; }
    if (!paths.length) return;
    var used = [];
    for (var i = 0; i < el.files.length; i++) {
      var f = el.files[i];
      if (f.webkitRelativePath) continue;
      var p = null;
      if (i < paths.length && !used[i] && paths[i].split('/').pop() === f.name) {
        p = paths[i];
        used[i] = true;
      } else {
        for (var k = 0; k < paths.length; k++) {
          if (!used[k] && paths[k].split('/').pop() === f.name) { p = paths[k]; used[k] = true; break; }
        }
      }
      if (p) {
        try { Object.defineProperty(f, 'webkitRelativePath', { value: p, configurable: true }); } catch (x) {}
      }
    }
  }
  function mark(el) {
    if (!isDir(el)) return;
    try { B.next(); } catch (x) {}
    if (!el.__isesuFix) {
      el.__isesuFix = true;
      el.addEventListener('input', fix, true);
      el.addEventListener('change', fix, true);
    }
  }
  var P = HTMLInputElement.prototype;
  var click = P.click;
  P.click = function () { mark(this); return click.apply(this, arguments); };
  if (P.showPicker) {
    var show = P.showPicker;
    P.showPicker = function () { mark(this); return show.apply(this, arguments); };
  }
  document.addEventListener('click', function (e) {
    var t = e.target;
    if (t && t.tagName === 'LABEL' && t.control) t = t.control;
    mark(t);
  }, true);
  window.addEventListener('input', fix, true);
  window.addEventListener('change', fix, true);
})();
"""
}

/** Ponte tra la pagina e l'app per il caricamento delle cartelle. */
class FolderBridge {
    @JavascriptInterface
    fun next() = FolderUpload.request()

    @JavascriptInterface
    fun paths(): String = FolderUpload.paths()
}
