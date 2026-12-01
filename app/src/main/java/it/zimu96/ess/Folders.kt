package it.zimu96.ess

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.Settings
import android.webkit.JavascriptInterface
import androidx.core.content.ContextCompat
import org.json.JSONArray
import java.io.File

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

    // ---------- "Accesso a tutti i file": cartelle scelte dentro l'app, senza il «Consenti» di Android ----------

    fun hasAllFiles(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }

    /** Apre la pagina di Android dove si attiva "Accesso a tutti i file" per questa app. */
    fun openAllFilesSettings(ctx: Context) {
        val pkg = Uri.fromParts("package", ctx.packageName, null)
        val tries = if (Build.VERSION.SDK_INT >= 30) {
            listOf(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg),
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
            )
        } else {
            listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg))
        }
        for (i in tries) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: Exception) {
                // pagina non disponibile su questo telefono: prova la prossima
            }
        }
    }

    /** Memoria interna e schede SD inserite. */
    fun storageRoots(ctx: Context): List<Pair<String, File>> {
        val out = mutableListOf<Pair<String, File>>()
        out.add((if (Downloads.italian(ctx)) "Memoria interna" else "Internal storage") to Environment.getExternalStorageDirectory())
        if (Build.VERSION.SDK_INT >= 30) {
            val sm = ctx.getSystemService(StorageManager::class.java)
            sm?.storageVolumes?.filter { !it.isPrimary && it.state == Environment.MEDIA_MOUNTED }?.forEach { v ->
                v.directory?.let { out.add(v.getDescription(ctx) to it) }
            }
        } else {
            ctx.getExternalFilesDirs(null).drop(1).filterNotNull().forEach { f ->
                out.add((if (Downloads.italian(ctx)) "Scheda SD" else "SD card") to File(f.absolutePath.substringBefore("/Android/data/")))
            }
        }
        return out
    }

    /** Sottocartelle visibili (senza quelle nascoste che iniziano con il punto). */
    fun subfolders(dir: File): List<File> =
        dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()

    /** Tutti i file della cartella e delle sottocartelle, letti direttamente (serve "Accesso a tutti i file"). */
    fun listDir(dir: File): List<Pair<Uri, String>> =
        dir.walkTopDown()
            .filter { it.isFile && it.canRead() }
            .map { Uri.fromFile(it) to dir.name + "/" + it.relativeTo(dir).invariantSeparatorsPath }
            .sortedBy { it.second.lowercase() }
            .toList()

    /** Percorso leggibile, es. "Memoria interna/DCIM/Camera". */
    fun label(dir: File, roots: List<Pair<String, File>>): String {
        val root = roots.firstOrNull { dir.path == it.second.path || dir.path.startsWith(it.second.path + "/") }
            ?: return dir.path
        return root.first + dir.path.removePrefix(root.second.path)
    }

    /** Nome leggibile di una cartella consentita con la scelta di Android. */
    fun treeLabel(ctx: Context, tree: Uri): String {
        if (tree.authority == "com.android.externalstorage.documents") return Downloads.folderLabel(ctx, tree)
        return try {
            ctx.contentResolver.query(
                DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)),
                arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: Downloads.folderLabel(ctx, tree)
        } catch (e: Exception) {
            Downloads.folderLabel(ctx, tree)
        }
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
