package it.zimu96.ess

import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebChromeClient.FileChooserParams
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

const val APP_TITLE = "Internal Sharing External Switching URL"
const val APP_VERSION = "0.1.0"

private const val NOTE_IT =
    "Questa app non crea condivisioni verso l'esterno. Sceglie solo l'indirizzo giusto (interno o esterno) " +
        "per un servizio che è già raggiungibile con altri metodi, come Cloudflare Tunnel o Tailscale."
private const val NOTE_EN =
    "This app does not create external shares. It only picks the right address (internal or external) " +
        "for a service that is already reachable with other methods, such as Cloudflare Tunnel or Tailscale."

/** true se l'interfaccia è in italiano. Fornita da AppRoot. */
val LocalItalian = compositionLocalOf { true }

/** Sceglie il testo in italiano o in inglese in base alla lingua scelta. */
@Composable
fun tr(ita: String, eng: String): String = if (LocalItalian.current) ita else eng

// ---------- Tema: bianco, nero o come il sistema ----------

private val DarkScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    secondary = Color(0xFFDDDDDD),
    onSecondary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF111111),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFFBBBBBB)
)

private val LightScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    secondary = Color(0xFF222222),
    onSecondary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF444444)
)

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}

// ---------- Navigazione ----------

sealed class Screen {
    object Home : Screen()
    object Settings : Screen()
    object Credits : Screen()
    data class Edit(val entry: Entry?) : Screen()
    data class Viewer(val entry: Entry) : Screen()
}

@Composable
fun AppRoot(
    store: Store,
    onPickFiles: (ValueCallback<Array<Uri>>?) -> Unit,
    onRequestLocation: () -> Unit
) {
    var themeMode by remember { mutableStateOf(store.theme()) }
    var langMode by remember { mutableStateOf(store.lang()) }
    var entries by remember { mutableStateOf(store.load()) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun go(target: Screen) {
        screen = target
        scope.launch { drawerState.close() }
    }
    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }

    val italian = when (langMode) {
        LangMode.IT -> true
        LangMode.EN -> false
        LangMode.SYSTEM -> Locale.getDefault().language == "it"
    }

    CompositionLocalProvider(LocalItalian provides italian) {
        AppTheme(themeMode) {
            BackHandler(enabled = screen !is Screen.Home && screen !is Screen.Viewer) {
                screen = Screen.Home
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        Column(modifier = Modifier.fillMaxHeight().padding(vertical = 12.dp)) {
                            Text(
                                tr("Indirizzi", "Addresses"),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                            )
                            if (entries.isEmpty()) {
                                Text(
                                    tr("Ancora nessun indirizzo.", "No addresses yet."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 28.dp)
                                )
                            }
                            entries.forEach { e ->
                                NavigationDrawerItem(
                                    label = { Text(e.name) },
                                    icon = { EntryIcon(e, 24) },
                                    selected = (screen as? Screen.Viewer)?.entry?.id == e.id,
                                    onClick = { go(Screen.Viewer(e)) },
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                            NavigationDrawerItem(
                                label = { Text(tr("Aggiungi indirizzo", "Add address")) },
                                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                selected = false,
                                onClick = { go(Screen.Edit(null)) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            NavigationDrawerItem(
                                label = { Text(tr("Impostazioni", "Settings")) },
                                selected = screen is Screen.Settings || screen is Screen.Credits,
                                onClick = { go(Screen.Settings) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (val s = screen) {
                        Screen.Home -> HomeScreen(
                            entries = entries,
                            onMenu = openMenu,
                            onAdd = { screen = Screen.Edit(null) },
                            onOpen = { screen = Screen.Viewer(it) },
                            onEdit = { screen = Screen.Edit(it) }
                        )

                        Screen.Settings -> SettingsScreen(
                            current = themeMode,
                            currentLang = langMode,
                            onMenu = openMenu,
                            onTheme = {
                                themeMode = it
                                store.setTheme(it)
                            },
                            onLang = {
                                langMode = it
                                store.setLang(it)
                            },
                            onCredits = { screen = Screen.Credits }
                        )

                        Screen.Credits -> CreditsScreen(onMenu = openMenu)

                        is Screen.Edit -> EditScreen(
                            store = store,
                            original = s.entry,
                            onRequestLocation = onRequestLocation,
                            onSave = { e ->
                                entries = if (entries.any { it.id == e.id }) {
                                    entries.map { if (it.id == e.id) e else it }
                                } else {
                                    entries + e
                                }
                                store.save(entries)
                                screen = Screen.Home
                            },
                            onDelete = { id ->
                                entries = entries.filterNot { it.id == id }
                                store.save(entries)
                                screen = Screen.Home
                            },
                            onBack = { screen = Screen.Home }
                        )

                        is Screen.Viewer -> ViewerScreen(
                            entry = s.entry,
                            onPickFiles = onPickFiles,
                            onMenu = openMenu,
                            onBack = { screen = Screen.Home }
                        )
                    }
                }
            }
        }
    }
}

// ---------- Icona del sito ----------

@Composable
fun EntryIcon(entry: Entry, sizeDp: Int) {
    val icon by produceState<ImageBitmap?>(initialValue = null, entry.externalUrl, entry.internalUrl) {
        value = withContext(Dispatchers.IO) { NetworkSwitch.fetchFavicon(entry) }
    }
    val bmp = icon
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(sizeDp.dp))
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                entry.name.take(1).uppercase(),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

// ---------- Home: elenco indirizzi ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    entries: List<Entry>,
    onMenu: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Entry) -> Unit,
    onEdit: (Entry) -> Unit
) {
    val note = tr(NOTE_IT, NOTE_EN)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(APP_TITLE) },
                navigationIcon = {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Default.Menu, contentDescription = tr("Menu", "Menu"))
                    }
                },
                actions = {
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Default.Add, contentDescription = tr("Aggiungi indirizzo", "Add address"))
                    }
                }
            )
        }
    ) { padding ->
        if (entries.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(note, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.size(16.dp))
                Text(tr("Premi + in alto a destra per aggiungere un indirizzo.", "Press + at the top right to add an address."))
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(4.dp)) }
                items(entries, key = { it.id }) { e ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { onOpen(e) }) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            EntryIcon(e, 40)
                            Spacer(Modifier.size(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    tr("Interno: ", "Internal: ") + e.internalUrl.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    tr("Esterno: ", "External: ") + e.externalUrl,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                TextButton(onClick = { onEdit(e) }) { Text(tr("Modifica", "Edit")) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Impostazioni ----------

@Composable
private fun OptionRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    current: ThemeMode,
    currentLang: LangMode,
    onMenu: () -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onLang: (LangMode) -> Unit,
    onCredits: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Impostazioni", "Settings")) },
                navigationIcon = {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Default.Menu, contentDescription = tr("Menu", "Menu"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(tr("Lingua", "Language"), style = MaterialTheme.typography.titleMedium)
            OptionRow(currentLang == LangMode.SYSTEM, tr("Come il sistema (predefinito)", "System default")) { onLang(LangMode.SYSTEM) }
            OptionRow(currentLang == LangMode.IT, "Italiano") { onLang(LangMode.IT) }
            OptionRow(currentLang == LangMode.EN, "English") { onLang(LangMode.EN) }

            Spacer(Modifier.size(20.dp))

            Text(tr("Tema", "Theme"), style = MaterialTheme.typography.titleMedium)
            OptionRow(current == ThemeMode.SYSTEM, tr("Come il sistema (predefinito)", "System default")) { onTheme(ThemeMode.SYSTEM) }
            OptionRow(current == ThemeMode.LIGHT, tr("Bianco (chiaro)", "Light")) { onTheme(ThemeMode.LIGHT) }
            OptionRow(current == ThemeMode.DARK, tr("Nero (scuro)", "Dark")) { onTheme(ThemeMode.DARK) }

            Spacer(Modifier.size(20.dp))

            OutlinedButton(onClick = onCredits, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Crediti", "Credits"))
            }
        }
    }
}

// ---------- Crediti ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditsScreen(onMenu: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Crediti", "Credits")) },
                navigationIcon = {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Default.Menu, contentDescription = tr("Menu", "Menu"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(APP_TITLE, style = MaterialTheme.typography.titleMedium)
            Text(tr("Versione $APP_VERSION", "Version $APP_VERSION"))
            Text(tr("Creato da zimu96.", "Created by zimu96."))
            Spacer(Modifier.size(8.dp))
            Text(tr("Librerie e componenti usati:", "Libraries and components used:"), style = MaterialTheme.typography.titleSmall)
            Text("Jetpack Compose e Material 3 (Apache 2.0)")
            Text("Material Icons (Apache 2.0)")
            Text("Android System WebView (Chromium)")
        }
    }
}

// ---------- Aggiungi / modifica indirizzo ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    store: Store,
    original: Entry?,
    onRequestLocation: () -> Unit,
    onSave: (Entry) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val italian = LocalItalian.current
    var name by remember { mutableStateOf(original?.name ?: "") }
    var internal by remember { mutableStateOf(original?.internalUrl ?: "") }
    var external by remember { mutableStateOf(original?.externalUrl ?: "") }
    var home by remember { mutableStateOf(original?.homeNetwork ?: "") }
    var networks by remember { mutableStateOf(store.knownNetworks()) }
    var newSsid by remember { mutableStateOf("") }

    val current by produceState(CurrentNetwork(null, tr("Verifico la rete...", "Checking network..."))) {
        value = withContext(Dispatchers.IO) { NetworkSwitch.currentNetwork(ctx, italian) }
    }
    val cur = current

    val options = buildList<Pair<String, String>> {
        add("" to tr("Nessuna rete di casa", "No home network"))
        add("eth" to tr("Ethernet / cavo USB", "Ethernet / USB cable"))
        networks.forEach { add("wifi:$it" to "Wi-Fi: $it") }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (original == null) tr("Nuovo indirizzo", "New address")
                        else tr("Modifica indirizzo", "Edit address")
                    )
                },
                navigationIcon = { TextButton(onClick = onBack) { Text(tr("Indietro", "Back")) } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(tr(NOTE_IT, NOTE_EN), style = MaterialTheme.typography.bodySmall)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr("Nome del servizio (es. FileBrowser)", "Service name (e.g. FileBrowser)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = internal,
                onValueChange = { internal = it },
                label = { Text(tr("URL o IP interno (es. http://192.168.1.10:8080)", "Internal URL or IP (e.g. http://192.168.1.10:8080)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = external,
                onValueChange = { external = it },
                label = { Text(tr("URL esterno (es. https://files.tuodominio.it)", "External URL (e.g. https://files.yourdomain.com)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(tr("Rete di casa", "Home network"), style = MaterialTheme.typography.titleMedium)
            Text(
                tr(
                    "Quando sei su questa rete, l'app usa l'indirizzo interno. Su altre reti usa quello esterno.",
                    "When you are on this network, the app uses the internal address. On other networks it uses the external one."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            Text(tr("Rete attuale: ", "Current network: ") + cur.label, style = MaterialTheme.typography.bodySmall)

            if (cur.key != null) {
                OutlinedButton(onClick = {
                    val key = cur.key
                    if (key.startsWith("wifi:")) {
                        store.rememberNetwork(key.removePrefix("wifi:"))
                        networks = store.knownNetworks()
                    }
                    home = key
                }) { Text(tr("Prendi la rete attuale come rete di casa", "Use current network as home")) }
            } else {
                Text(
                    tr(
                        "Per leggere il nome della Wi-Fi serve il permesso di posizione. Senza, puoi scrivere il nome qui sotto.",
                        "To read the Wi-Fi name, location permission is needed. Otherwise, type the name below."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onRequestLocation) { Text(tr("Concedi permesso posizione", "Grant location permission")) }
            }

            options.forEach { (key, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { home = key }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = home == key, onClick = { home = key })
                    Text(label)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newSsid,
                    onValueChange = { newSsid = it },
                    label = { Text(tr("Nome nuova rete Wi-Fi", "New Wi-Fi name")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    val s = newSsid.trim()
                    if (s.isNotEmpty()) {
                        store.rememberNetwork(s)
                        networks = store.knownNetworks()
                        home = "wifi:$s"
                        newSsid = ""
                    }
                }) { Text(tr("Aggiungi", "Add")) }
            }

            Button(
                onClick = {
                    onSave(
                        Entry(
                            id = original?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            internalUrl = internal.trim(),
                            externalUrl = external.trim(),
                            homeNetwork = home
                        )
                    )
                },
                enabled = name.isNotBlank() && external.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("Salva", "Save")) }

            if (original != null) {
                OutlinedButton(
                    onClick = { onDelete(original.id) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Elimina", "Delete")) }
            }
        }
    }
}

// ---------- Visualizzatore: browser WebView (Chromium) con l'indirizzo scelto ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    entry: Entry,
    onPickFiles: (ValueCallback<Array<Uri>>?) -> Unit,
    onMenu: () -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val italian = LocalItalian.current
    var attempt by remember { mutableIntStateOf(0) }
    val resolved by produceState<Resolved?>(initialValue = null, attempt, italian) {
        value = null
        value = withContext(Dispatchers.IO) { NetworkSwitch.resolve(ctx, entry, italian) }
    }
    var web by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(entry.name)
                        Text(
                            resolved?.reason ?: tr("Verifico la rete...", "Checking network..."),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Default.Menu, contentDescription = tr("Menu", "Menu"))
                    }
                },
                actions = { TextButton(onClick = { attempt++ }) { Text(tr("Ricontrolla", "Recheck")) } }
            )
        }
    ) { padding ->
        val r = resolved
        if (r == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize().padding(padding),
                factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(
                                view: WebView?,
                                callback: ValueCallback<Array<Uri>>?,
                                params: FileChooserParams?
                            ): Boolean {
                                onPickFiles(callback)
                                return true
                            }
                        }
                        setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                            val request = DownloadManager.Request(Uri.parse(url))
                                .setMimeType(mimeType)
                                .setTitle(fileName)
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                            CookieManager.getInstance().getCookie(url)?.let {
                                request.addRequestHeader("cookie", it)
                            }
                            c.getSystemService(DownloadManager::class.java).enqueue(request)
                        }
                        web = this
                    }
                },
                update = { v ->
                    if (v.tag != r.url) {
                        v.tag = r.url
                        v.loadUrl(r.url)
                    }
                }
            )
        }
    }
}
