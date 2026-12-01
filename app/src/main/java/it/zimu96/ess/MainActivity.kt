package it.zimu96.ess

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.Settings
import android.util.Log
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts

/** Scelta di una cartella intera (valore di Android, pubblico solo dalle versioni più nuove). */
private const val MODE_OPEN_FOLDER = 2

class MainActivity : ComponentActivity() {

    private lateinit var store: Store

    // Cosa fare quando l'utente ha risposto (file scelti, permessi, dove salvare)
    private var pendingFiles: ValueCallback<Array<Uri>>? = null
    private var pendingLocation: ((Boolean) -> Unit)? = null
    private var pendingNotifications: ((Boolean) -> Unit)? = null
    private var pendingDest: ((Uri?) -> Unit)? = null
    private var pendingFolder: ((Uri?) -> Unit)? = null

    // Caricamento file dalle pagine: file singoli, più file, cartelle o "salva con nome"
    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val cb = pendingFiles ?: return@registerForActivityResult
        pendingFiles = null
        val data = res.data
        val uris = mutableListOf<Uri>()
        if (res.resultCode == RESULT_OK && data != null) {
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) clip.getItemAt(i)?.uri?.let { uris.add(it) }
            }
            if (uris.isEmpty()) data.data?.let { uris.add(it) }
        }
        Log.i("ISESU", "file scelti: ${uris.size}")
        cb.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    // Cartella intera con le sottocartelle: l'app elenca i file e passa alla pagina anche il loro percorso
    private val folderUploadPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        val cb = pendingFiles ?: return@registerForActivityResult
        pendingFiles = null
        if (tree == null) {
            cb.onReceiveValue(null)
            return@registerForActivityResult
        }
        Thread {
            val found = try {
                FolderUpload.list(this, tree)
            } catch (e: Exception) {
                Log.w("ISESU", "cartella non letta: $e")
                emptyList()
            }
            runOnUiThread {
                FolderUpload.setPaths(found.map { it.second })
                Log.i("ISESU", "cartella scelta: ${found.size} file")
                if (found.isEmpty()) {
                    Toast.makeText(this, if (Downloads.italian(this)) "La cartella è vuota" else "The folder is empty", Toast.LENGTH_LONG).show()
                }
                cb.onReceiveValue(if (found.isEmpty()) null else found.map { it.first }.toTypedArray())
            }
        }.start()
    }

    // "Salva come": l'utente sceglie cartella e nome del file da scaricare
    private val saveAs = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = if (res.resultCode == RESULT_OK) res.data?.data else null
        pendingDest?.invoke(uri)
        pendingDest = null
    }

    // Cartella fissa per i download: il permesso resta anche dopo il riavvio del telefono
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                contentResolver.takePersistableUriPermission(uri, flags)
            } catch (e: Exception) {
                Log.w("ISESU", "permesso cartella non salvato: $e")
            }
            store.downloadFolder()?.takeIf { it != uri }?.let { old ->
                try {
                    contentResolver.releasePersistableUriPermission(old, flags)
                } catch (e: Exception) {
                    // già tolto
                }
            }
        }
        pendingFolder?.invoke(uri)
        pendingFolder = null
    }

    // Da Android 12 la posizione precisa va chiesta insieme a quella approssimativa, altrimenti Android ignora la richiesta
    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            pendingLocation?.invoke(result.values.any { it })
            pendingLocation = null
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingNotifications?.invoke(granted && WebNotifications.allowed(this))
            pendingNotifications = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ispezione delle pagine da PC (chrome://inspect) solo quando il telefono ha il debug USB acceso
        val adbOn = Settings.Global.getInt(contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        WebView.setWebContentsDebuggingEnabled(adbOn)
        WebNotifications.ensureChannel(this)
        Downloads.ensureChannels(this)
        store = Store(this)
        setContent {
            AppRoot(
                store = store,
                onPickFiles = { callback, params -> pickFiles(callback, params) },
                onChooseDestination = { name, mime, onResult -> chooseDestination(name, mime, onResult) },
                onPickFolder = { onResult ->
                    pendingFolder = onResult
                    folderPicker.launch(store.downloadFolder())
                },
                onRequestLocation = { onResult ->
                    pendingLocation = onResult
                    locationPermission.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                },
                onRequestNotifications = { onResult ->
                    if (Build.VERSION.SDK_INT >= 33) {
                        pendingNotifications = onResult
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onResult(WebNotifications.allowed(this))
                    }
                }
            )
        }
    }

    /** Tipi di file accettati dalla pagina (es. immagini, ".pdf"); vuoto = tutti. */
    private fun acceptMimeTypes(params: WebChromeClient.FileChooserParams?): List<String> {
        val out = linkedSetOf<String>()
        val types = params?.acceptTypes?.flatMap { it.split(',') }?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }
            ?: return emptyList()
        for (t in types) {
            when {
                t == "*/*" -> return emptyList()
                t.startsWith(".") -> out.add(MimeTypeMap.getSingleton().getMimeTypeFromExtension(t.drop(1)) ?: return emptyList())
                '/' in t -> out.add(t)
            }
        }
        return out.toList()
    }

    private fun pickFiles(callback: ValueCallback<Array<Uri>>?, params: WebChromeClient.FileChooserParams?) {
        pendingFiles?.onReceiveValue(null)
        pendingFiles = callback
        val mode = params?.mode ?: WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        // La pagina ha chiesto una cartella ma il WebView la tratta come "più file": la sceglie l'app
        val folder = mode != MODE_OPEN_FOLDER && mode != WebChromeClient.FileChooserParams.MODE_SAVE && FolderUpload.takeRequest()
        FolderUpload.clearPaths()
        Log.i("ISESU", "scelta file: modo $mode${if (folder) " (cartella)" else ""}, tipi ${params?.acceptTypes?.joinToString()}")
        if (folder) {
            try {
                folderUploadPicker.launch(null)
            } catch (e: Exception) {
                pendingFiles?.onReceiveValue(null)
                pendingFiles = null
            }
            return
        }
        val intent = when (mode) {
            MODE_OPEN_FOLDER -> Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            WebChromeClient.FileChooserParams.MODE_SAVE -> {
                val hint = params?.filenameHint ?: ""
                Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(Downloads.mimeFor(hint, null))
                    .putExtra(Intent.EXTRA_TITLE, hint)
            }
            else -> Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).apply {
                val types = acceptMimeTypes(params)
                if (types.size == 1) {
                    type = types[0]
                } else {
                    type = "*/*"
                    if (types.isNotEmpty()) putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
                }
                if (mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }
        try {
            filePicker.launch(intent)
        } catch (e: Exception) {
            pendingFiles?.onReceiveValue(null)
            pendingFiles = null
        }
    }

    /** Dove salvare un file scaricato, secondo l'impostazione scelta. */
    private fun chooseDestination(name: String, mime: String, onResult: (Uri?) -> Unit) {
        val folder = store.downloadFolder()
        when (store.downloadMode()) {
            DownloadMode.DOWNLOADS -> {
                val uri = Downloads.createInDownloads(this, name, mime)
                if (uri != null) onResult(uri) else askWhere(name, mime, onResult)
            }
            DownloadMode.FOLDER -> {
                val uri = if (Downloads.folderUsable(this, folder)) Downloads.createInFolder(this, folder!!, name, mime) else null
                if (uri != null) {
                    onResult(uri)
                } else {
                    // Cartella non più disponibile (es. scheda SD tolta): chiede dove salvare
                    Toast.makeText(this, if (Downloads.italian(this)) "Cartella dei download non disponibile: scegli dove salvare" else "Download folder not available: choose where to save", Toast.LENGTH_LONG).show()
                    askWhere(name, mime, onResult)
                }
            }
            DownloadMode.ASK -> askWhere(name, mime, onResult)
        }
    }

    private fun askWhere(name: String, mime: String, onResult: (Uri?) -> Unit) {
        pendingDest?.invoke(null)
        pendingDest = onResult
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mime)
            .putExtra(Intent.EXTRA_TITLE, name)
        // Parte dalla cartella dei download scelta, se c'è
        store.downloadFolder()?.takeIf { Downloads.folderUsable(this, it) }?.let { tree ->
            try {
                intent.putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                )
            } catch (e: Exception) {
                // si apre nella cartella predefinita
            }
        }
        try {
            saveAs.launch(intent)
        } catch (e: Exception) {
            pendingDest = null
            onResult(null)
        }
    }

    override fun onPause() {
        super.onPause()
        // Salva subito i cookie, così i login restano anche se Android chiude l'app
        CookieManager.getInstance().flush()
    }
}
