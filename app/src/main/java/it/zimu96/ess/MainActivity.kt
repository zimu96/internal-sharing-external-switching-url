package it.zimu96.ess

import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.pm.ShortcutManagerCompat
import java.io.File

/** Scelta di una cartella intera (valore di Android, pubblico solo dalle versioni più nuove). */
private const val MODE_OPEN_FOLDER = 2

/** Quante cartelle consentite ricordare per il caricamento. */
private const val MAX_UPLOAD_FOLDERS = 8

/** Di quanti file salvati con «Salva come» tenere il permesso (per aprirli dalla notifica). */
private const val MAX_SAVED_FILES = 40

/**
 * L'app con l'elenco degli indirizzi. È anche la base delle sotto-app ([SubAppActivity]):
 * stessa pagina, ma da sola e senza la barra in alto.
 */
open class MainActivity : ComponentActivity() {

    /** Indirizzo della sotto-app, oppure null per l'app normale con l'elenco. */
    protected open fun subAppId(): String? = null

    private lateinit var store: Store

    // File arrivati dal menu Condividi: li riceve il tasto di caricamento della pagina
    private var sharedFiles by mutableStateOf<List<SharedFile>>(emptyList())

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

    // Indirizzo da aprire, arrivato da una scorciatoia sulla schermata Home
    private var openEntry by mutableStateOf<String?>(null)

    // Finestra dell'app per scegliere la cartella da caricare, e cartelle già consentite
    private var folderChoice by mutableStateOf(false)
    private var uploadFolders by mutableStateOf<List<Uri>>(emptyList())

    // Cartella intera con le sottocartelle scelta con Android: l'app se la ricorda (niente «Consenti» la prossima volta)
    private val folderUploadPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) {
            cancelFiles()
        } else {
            rememberUploadFolder(tree)
            uploadFolder { FolderUpload.list(this, tree) }
        }
    }

    /** Elenca i file in sottofondo e li passa alla pagina, con il loro percorso. */
    private fun uploadFolder(list: () -> List<Pair<Uri, String>>) {
        val cb = pendingFiles ?: return
        pendingFiles = null
        Thread {
            val found = try {
                list()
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

    private fun cancelFiles() {
        pendingFiles?.onReceiveValue(null)
        pendingFiles = null
    }

    private fun openFolderPicker() {
        try {
            folderUploadPicker.launch(null)
        } catch (e: Exception) {
            cancelFiles()
        }
    }

    /** Cartelle consentite in passato e ancora valide (Android può togliere il permesso). */
    private fun loadUploadFolders(): List<Uri> {
        val granted = contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri }.toSet()
        return store.uploadFolders().filter { it in granted }
    }

    private fun releaseUploadFolder(uri: Uri) {
        if (uri == store.downloadFolder()) return // serve ancora per i download
        try {
            contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            // già tolto
        }
    }

    private fun rememberUploadFolder(tree: Uri) {
        try {
            contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            Log.w("ISESU", "permesso cartella non salvato: $e")
            return
        }
        val all = listOf(tree) + loadUploadFolders().filter { it != tree }
        all.drop(MAX_UPLOAD_FOLDERS).forEach { releaseUploadFolder(it) }
        uploadFolders = all.take(MAX_UPLOAD_FOLDERS)
        store.setUploadFolders(uploadFolders)
    }

    private fun forgetUploadFolder(tree: Uri) {
        releaseUploadFolder(tree)
        uploadFolders = uploadFolders.filter { it != tree }
        store.setUploadFolders(uploadFolders)
    }

    // "Salva come": l'utente sceglie cartella e nome del file da scaricare
    private val saveAs = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = if (res.resultCode == RESULT_OK) res.data?.data else null
        if (uri != null) keepSavedFile(uri)
        pendingDest?.invoke(uri)
        pendingDest = null
    }

    /** Tiene il permesso sul file salvato, così la notifica lo apre anche dopo (anche dopo un riavvio). */
    private fun keepSavedFile(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: Exception) {
            Log.w("ISESU", "permesso del file salvato non tenuto: $e")
            return
        }
        val all = listOf(uri) + store.savedFiles().filter { it != uri }
        all.drop(MAX_SAVED_FILES).forEach { old ->
            try {
                contentResolver.releasePersistableUriPermission(old, flags)
            } catch (e: Exception) {
                // già tolto
            }
        }
        store.setSavedFiles(all.take(MAX_SAVED_FILES))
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
        val sub = subAppId()
        if (sub != null) {
            sharedFiles = SubApp.sharedFiles(this, intent)
            store.load().firstOrNull { it.id == sub }?.let { e ->
                showInRecents(e)
                try {
                    Shortcuts.listId(this, e)?.let { ShortcutManagerCompat.reportShortcutUsed(this, it) }
                } catch (x: Exception) {
                    // non importante
                }
            }
            setContent {
                SubAppRoot(
                    store = store,
                    entryId = sub,
                    sharedFiles = sharedFiles,
                    onClearShared = { sharedFiles = emptyList() },
                    onPickFiles = { callback, params -> pickFiles(callback, params) },
                    onChooseDestination = { name, mime, onResult -> chooseDestination(name, mime, onResult) },
                    onRequestNotifications = { onResult -> requestNotifications(onResult) },
                    onRequestLocation = { onResult ->
                        pendingLocation = onResult
                        locationPermission.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    },
                    // Indietro dalla prima pagina: come le altre app, la sotto-app va in sottofondo e resta pronta
                    onClose = { moveTaskToBack(true) },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    overlay = { FolderOverlay() }
                )
            }
            return
        }
        openEntry = intent?.getStringExtra(Shortcuts.EXTRA_ENTRY)
        setContent {
            AppRoot(
                store = store,
                openEntry = openEntry,
                onEntryOpened = { openEntry = null },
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
                onRequestNotifications = { onResult -> requestNotifications(onResult) },
                overlay = { FolderOverlay() }
            )
        }
    }

    private fun requestNotifications(onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            pendingNotifications = onResult
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(WebNotifications.allowed(this))
        }
    }

    /** Nome e icona della sotto-app nella sua scheda delle app recenti. */
    @Suppress("DEPRECATION")
    private fun setTask(e: Entry, icon: Bitmap) {
        try {
            setTaskDescription(ActivityManager.TaskDescription(e.name, icon))
        } catch (x: Exception) {
            // non importante
        }
    }

    private fun showInRecents(e: Entry) {
        setTask(e, SiteIcons.badge(this, e))
        Thread {
            val icon = SiteIcons.badge(this, e, download = true)
            runOnUiThread { if (!isFinishing) setTask(e, icon) }
        }.start()
    }

    /** Con "Tutta la memoria" scelto e "Accesso a tutti i file" concesso: cartelle scelte dentro l'app. */
    private fun allFilesActive(): Boolean = store.folderMode() == FolderMode.ALL && FolderUpload.hasAllFiles(this)

    @Composable
    private fun FolderOverlay() {
        if (!folderChoice) return
        FolderUploadDialog(
            allFiles = allFilesActive(),
            remembered = uploadFolders,
            onDir = { dir: File ->
                folderChoice = false
                uploadFolder { FolderUpload.listDir(dir) }
            },
            onTree = { tree ->
                folderChoice = false
                rememberUploadFolder(tree)
                uploadFolder { FolderUpload.list(this@MainActivity, tree) }
            },
            onForget = { forgetUploadFolder(it) },
            onAndroidPicker = {
                folderChoice = false
                openFolderPicker()
            },
            onCancel = {
                folderChoice = false
                cancelFiles()
            }
        )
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
            uploadFolders = loadUploadFolders()
            // Con "Tutta la memoria" o cartelle già consentite: scelta dentro l'app, senza «Consenti»
            if (allFilesActive() || uploadFolders.isNotEmpty()) folderChoice = true else openFolderPicker()
            return
        }
        // File arrivati dal menu Condividi: vanno alla pagina subito, senza aprire la scelta dei file
        val shared = sharedFiles
        if (shared.isNotEmpty() && mode != MODE_OPEN_FOLDER && mode != WebChromeClient.FileChooserParams.MODE_SAVE) {
            val give = if (mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) shared else shared.take(1)
            sharedFiles = shared.drop(give.size)
            pendingFiles = null
            Log.i("ISESU", "file condivisi passati alla pagina: ${give.size}")
            // Quelli scaricati dall'app (collegamenti, testo) si cancellano appena la pagina ha finito di caricare
            SharedCache.markHanded(this, give.map { it.uri })
            callback?.onReceiveValue(give.map { it.uri }.toTypedArray())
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
            // ACTION_OPEN_DOCUMENT apre subito il selettore file di Android; ACTION_GET_CONTENT prima fa cercare a
            // Android tutte le app che sanno scegliere file, e questo è uno dei motivi dell'attesa di qualche secondo
            else -> Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).apply {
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

    // Scorciatoia, notifica o Condividi con l'app (o la sotto-app) già aperta
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (subAppId() != null) {
            val shared = SubApp.sharedFiles(this, intent)
            if (shared.isNotEmpty()) sharedFiles = shared
        } else {
            intent.getStringExtra(Shortcuts.EXTRA_ENTRY)?.let { openEntry = it }
        }
    }

    override fun onPause() {
        super.onPause()
        // Salva subito i cookie, così i login restano anche se Android chiude l'app
        CookieManager.getInstance().flush()
    }
}
