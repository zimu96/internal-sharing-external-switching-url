package it.zimu96.ess

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.view.KeyEvent
import android.view.MotionEvent
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebChromeClient.FileChooserParams
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

const val APP_TITLE = "Internal Sharing External Switching URL"
private const val LOG_TAG = "ISESU"
val APP_VERSION: String get() = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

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
    onRequestLocation: ((Boolean) -> Unit) -> Unit
) {
    var themeMode by remember { mutableStateOf(store.theme()) }
    var langMode by remember { mutableStateOf(store.lang()) }
    var entries by remember { mutableStateOf(store.load()) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val drawerOpen = drawerState.isOpen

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
            // Con il menu laterale aperto, il tasto indietro di Android chiude prima il menu
            BackHandler(enabled = drawerOpen) {
                scope.launch { drawerState.close() }
            }
            BackHandler(enabled = !drawerOpen && screen !is Screen.Home && screen !is Screen.Viewer) {
                screen = Screen.Home
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                // Nella pagina web il menu si apre solo dal tasto: lo scorrimento laterale resta alla pagina
                gesturesEnabled = drawerOpen || screen !is Screen.Viewer,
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
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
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

                        // key: passando da un indirizzo all'altro si riparte da zero (rete e pagina)
                        is Screen.Viewer -> key(s.entry.id) {
                            ViewerScreen(
                                entry = s.entry,
                                drawerOpen = drawerOpen,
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
    onRequestLocation: ((Boolean) -> Unit) -> Unit,
    onSave: (Entry) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val italian = LocalItalian.current
    fun t(ita: String, eng: String) = if (italian) ita else eng
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(original?.name ?: "") }
    var internal by remember { mutableStateOf(original?.internalUrl ?: "") }
    var external by remember { mutableStateOf(original?.externalUrl ?: "") }
    var home by remember { mutableStateOf(original?.homeNetwork ?: "") }
    var networks by remember { mutableStateOf(store.knownNetworks()) }
    var newSsid by remember { mutableStateOf("") }
    var netCheck by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf<String?>(null) }

    val current by produceState(CurrentNetwork(null, t("Verifico la rete...", "Checking network...")), netCheck) {
        value = withContext(Dispatchers.IO) { NetworkSwitch.currentNetwork(ctx, italian) }
    }

    // Legge la rete a cui il telefono è collegato adesso e la imposta come rete di casa
    fun useCurrentNetwork() {
        scope.launch {
            val cn = withContext(Dispatchers.IO) { NetworkSwitch.currentNetwork(ctx, italian) }
            netCheck++
            val key = cn.key
            if (key != null) {
                if (key.startsWith("wifi:")) {
                    store.rememberNetwork(key.removePrefix("wifi:"))
                    networks = store.knownNetworks()
                }
                home = key
                hint = t("Rete di casa impostata: ", "Home network set: ") + cn.label
            } else {
                hint = when {
                    !NetworkSwitch.hasLocationPermission(ctx) -> t(
                        "Senza il permesso di posizione (precisa) Android non dice il nome della Wi-Fi. Puoi anche scriverlo a mano qui sotto.",
                        "Without the (precise) location permission Android does not tell the Wi-Fi name. You can also type it below."
                    )
                    !NetworkSwitch.isLocationOn(ctx) -> t(
                        "Attiva la Posizione dalle impostazioni rapide: Android la vuole accesa per dire il nome della Wi-Fi. Poi premi di nuovo il tasto.",
                        "Turn on Location from quick settings: Android needs it on to tell the Wi-Fi name. Then press the button again."
                    )
                    else -> t(
                        "Non risulti collegato a una Wi-Fi. Collegati alla Wi-Fi di casa e riprova, oppure scrivi il nome qui sotto.",
                        "You do not seem to be on Wi-Fi. Connect to your home Wi-Fi and retry, or type the name below."
                    )
                }
            }
        }
    }

    val options = buildList<Pair<String, String>> {
        add("" to t("Nessuna rete di casa", "No home network"))
        add("eth" to t("Ethernet / cavo USB", "Ethernet / USB cable"))
        networks.forEach { add("wifi:$it" to "Wi-Fi: $it") }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (original == null) t("Nuovo indirizzo", "New address")
                        else t("Modifica indirizzo", "Edit address")
                    )
                },
                navigationIcon = { TextButton(onClick = onBack) { Text(t("Indietro", "Back")) } }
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
            Text(t(NOTE_IT, NOTE_EN), style = MaterialTheme.typography.bodySmall)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(t("Nome del servizio (es. FileBrowser)", "Service name (e.g. FileBrowser)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = internal,
                onValueChange = { internal = it },
                label = { Text(t("URL o IP interno (es. http://192.168.1.10:8080)", "Internal URL or IP (e.g. http://192.168.1.10:8080)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = external,
                onValueChange = { external = it },
                label = { Text(t("URL esterno (es. https://files.tuodominio.it)", "External URL (e.g. https://files.yourdomain.com)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(t("Rete di casa", "Home network"), style = MaterialTheme.typography.titleMedium)
            Text(
                t(
                    "Quando sei su questa rete, l'app usa l'indirizzo interno. Su altre reti usa quello esterno.",
                    "When you are on this network, the app uses the internal address. On other networks it uses the external one."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            Text(t("Rete attuale: ", "Current network: ") + current.label, style = MaterialTheme.typography.bodySmall)

            OutlinedButton(
                onClick = {
                    if (NetworkSwitch.hasLocationPermission(ctx)) {
                        useCurrentNetwork()
                    } else {
                        onRequestLocation { useCurrentNetwork() }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(t("Usa la Wi-Fi a cui sei collegato adesso", "Use the Wi-Fi you are connected to now")) }

            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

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
                    label = { Text(t("Nome nuova rete Wi-Fi", "New Wi-Fi name")) },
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
                }) { Text(t("Aggiungi", "Add")) }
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
            ) { Text(t("Salva", "Save")) }

            if (original != null) {
                OutlinedButton(
                    onClick = { onDelete(original.id) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(t("Elimina", "Delete")) }
            }
        }
    }
}

// ---------- Visualizzatore: browser WebView (Chromium) con l'indirizzo scelto ----------

/** Certificato HTTPS non riconosciuto su un server di casa: in attesa della risposta dell'utente. */
private class SslAsk(val host: String) {
    val handlers = mutableListOf<SslErrorHandler>()
}

/** Pagina che chiede utente e password del browser (autenticazione HTTP). */
private class AuthAsk(val handler: HttpAuthHandler, val host: String, val realm: String?)

/** Apre un indirizzo nel browser del telefono (Chrome o quello predefinito). */
private fun openInBrowser(ctx: Context, url: String?) {
    if (url.isNullOrBlank()) return
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(ctx, url, Toast.LENGTH_SHORT).show()
    }
}

/** Link che non sono pagine web (mailto:, tel:, intent:, app): li apre con l'app giusta. */
private fun openOtherScheme(ctx: Context, uri: Uri) {
    try {
        val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
            Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                component = null
                selector = null
            }
        } else {
            Intent(Intent.ACTION_VIEW, uri)
        }
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // nessuna app adatta: il link viene ignorato
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    entry: Entry,
    drawerOpen: Boolean,
    onPickFiles: (ValueCallback<Array<Uri>>?) -> Unit,
    onMenu: () -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val italian = LocalItalian.current
    fun t(ita: String, eng: String) = if (italian) ita else eng
    val pickFiles by rememberUpdatedState(onPickFiles)

    var attempt by remember { mutableIntStateOf(0) }
    // null = scelta automatica, true = forza interno, false = forza esterno
    var force by remember { mutableStateOf<Boolean?>(null) }
    val resolved by produceState<Resolved?>(initialValue = null, attempt, force, italian) {
        value = null
        value = withContext(Dispatchers.IO) { NetworkSwitch.resolve(ctx, entry, italian, force) }
    }

    var web by remember { mutableStateOf<WebView?>(null) }
    var webKey by remember { mutableIntStateOf(0) }
    var barVisible by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var failedUrl by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var sslAsk by remember { mutableStateOf<SslAsk?>(null) }
    var authAsk by remember { mutableStateOf<AuthAsk?>(null) }
    var fullView by remember { mutableStateOf<View?>(null) }
    var fullCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val trustedHosts = remember { mutableSetOf<String>() }

    fun exitFullscreen() {
        fullCallback?.onCustomViewHidden()
        fullView = null
        fullCallback = null
        barVisible = true
    }

    fun retry() {
        pageError = null
        val w = web
        val f = failedUrl
        failedUrl = null
        when {
            w == null -> webKey++
            f != null -> w.loadUrl(f)
            else -> w.reload()
        }
    }

    BackHandler(enabled = fullView != null) { exitFullscreen() }
    BackHandler(enabled = !drawerOpen && fullView == null) {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else onBack()
    }

    val r = resolved

    Scaffold(
        topBar = {
            Column {
                // La barra si nasconde scorrendo la pagina verso il basso e torna scorrendo verso l'alto
                AnimatedVisibility(visible = barVisible, enter = expandVertically(), exit = shrinkVertically()) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (r == null) {
                                        t("Verifico la rete...", "Checking network...")
                                    } else {
                                        (if (r.internal) t("Interno", "Internal") else t("Esterno", "External")) + " · " + r.reason
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onMenu) {
                                Icon(Icons.Default.Menu, contentDescription = t("Menu", "Menu"))
                            }
                        },
                        actions = {
                            IconButton(onClick = { retry() }) {
                                Icon(Icons.Default.Refresh, contentDescription = t("Ricarica la pagina", "Reload page"))
                            }
                            Box {
                                IconButton(onClick = {
                                    canForward = web?.canGoForward() == true
                                    menuOpen = true
                                }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = t("Altro", "More"))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(t("Avanti", "Forward")) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                                        enabled = canForward,
                                        onClick = {
                                            menuOpen = false
                                            web?.goForward()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(t("Ricontrolla la rete", "Recheck network")) },
                                        leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            force = null
                                            attempt++
                                        }
                                    )
                                    if (entry.internalUrl.isNotBlank() && r != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (r.internal) t("Usa l'indirizzo esterno", "Use external address")
                                                    else t("Usa l'indirizzo interno", "Use internal address")
                                                )
                                            },
                                            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                force = !r.internal
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(t("Apri nel browser", "Open in browser")) },
                                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            openInBrowser(ctx, web?.url ?: r?.url)
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
                if (!barVisible) Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            key(webKey) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { c ->
                        WebView(c).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.setSupportMultipleWindows(false)
                            // Si presenta come Chrome normale: alcuni siti rifiutano le WebView
                            settings.userAgentString = settings.userAgentString
                                .replace("; wv)", ")")
                                .replace(Regex("Version/[\\d.]+ "), "")
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val scheme = request.url.scheme?.lowercase() ?: return false
                                    if (scheme in listOf("http", "https", "about", "data", "blob", "javascript")) return false
                                    openOtherScheme(view.context, request.url)
                                    return true
                                }

                                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                    pageError = null
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    CookieManager.getInstance().flush()
                                }

                                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                    Log.w(LOG_TAG, "errore ${error.errorCode} ${error.description} su ${request.url} (principale=${request.isForMainFrame})")
                                    if (!request.isForMainFrame) return
                                    val desc = error.description?.toString() ?: ""
                                    if (desc.contains("ERR_ABORTED")) return
                                    failedUrl = request.url.toString()
                                    pageError = desc.ifBlank { t("Errore", "Error") + " ${error.errorCode}" }
                                }

                                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                    Log.w(LOG_TAG, "HTTP ${response.statusCode} su ${request.url}")
                                }

                                override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                                    val host = Uri.parse(error.url).host ?: ""
                                    val pending = sslAsk
                                    when {
                                        host in trustedHosts -> handler.proceed()
                                        NetworkSwitch.isPrivateHost(host) -> when {
                                            pending == null -> sslAsk = SslAsk(host).also { it.handlers.add(handler) }
                                            pending.host == host -> pending.handlers.add(handler)
                                            else -> handler.cancel()
                                        }
                                        else -> {
                                            handler.cancel()
                                            if (host == Uri.parse(view.url ?: "").host) {
                                                failedUrl = error.url
                                                pageError = t(
                                                    "Il certificato HTTPS di $host non è valido: per sicurezza la pagina non è stata aperta.",
                                                    "The HTTPS certificate of $host is not valid: the page was not opened for safety."
                                                )
                                            }
                                        }
                                    }
                                }

                                override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String?) {
                                    authAsk = AuthAsk(handler, host, realm)
                                }

                                // Se il motore della pagina si chiude, ricrea la WebView invece di far chiudere l'app
                                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                    webKey++
                                    return true
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                }

                                // Messaggi ed errori JavaScript della pagina nei log di Android (adb logcat -s ISESU)
                                override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                                    Log.i(LOG_TAG, "console ${msg.messageLevel()}: ${msg.message()} (${msg.sourceId()}:${msg.lineNumber()})")
                                    return true
                                }

                                override fun onShowFileChooser(
                                    view: WebView?,
                                    callback: ValueCallback<Array<Uri>>?,
                                    params: FileChooserParams?
                                ): Boolean {
                                    pickFiles(callback)
                                    return true
                                }

                                // Video a schermo intero (es. Jellyfin)
                                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                    fullView = view
                                    fullCallback = callback
                                    barVisible = false
                                }

                                override fun onHideCustomView() {
                                    fullView = null
                                    fullCallback = null
                                    barVisible = true
                                }
                            }

                            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                try {
                                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                    val request = DownloadManager.Request(Uri.parse(url))
                                        .setMimeType(mimeType)
                                        .setTitle(fileName)
                                        .addRequestHeader("User-Agent", userAgent)
                                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                    CookieManager.getInstance().getCookie(url)?.let {
                                        request.addRequestHeader("cookie", it)
                                    }
                                    c.getSystemService(DownloadManager::class.java).enqueue(request)
                                    Toast.makeText(c, t("Download avviato: ", "Download started: ") + fileName, Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        c,
                                        t("Questo file non si può scaricare da qui: prova «Apri nel browser».", "This file cannot be downloaded here: try \"Open in browser\"."),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }

                            // Nasconde/mostra la barra in alto secondo la direzione del dito (funziona anche
                            // con le pagine che scorrono al loro interno, come Immich)
                            val threshold = 40 * c.resources.displayMetrics.density
                            var lastY = 0f
                            var acc = 0f
                            setOnTouchListener { _, ev ->
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        lastY = ev.rawY
                                        acc = 0f
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        val dy = ev.rawY - lastY
                                        lastY = ev.rawY
                                        acc = if (acc * dy < 0) dy else acc + dy
                                        if (acc < -threshold && barVisible) {
                                            barVisible = false
                                            acc = 0f
                                        } else if (acc > threshold && !barVisible && fullView == null) {
                                            barVisible = true
                                            acc = 0f
                                        }
                                    }
                                }
                                false
                            }

                            // Tasto "avanti" (tastiera o mouse collegati al telefono)
                            setOnKeyListener { _, keyCode, ev ->
                                if (keyCode == KeyEvent.KEYCODE_FORWARD && ev.action == KeyEvent.ACTION_UP && canGoForward()) {
                                    goForward()
                                    true
                                } else {
                                    false
                                }
                            }

                            web = this
                        }
                    },
                    update = { v ->
                        if (r != null && v.tag != r.url) {
                            v.tag = r.url
                            pageError = null
                            failedUrl = null
                            v.loadUrl(r.url)
                        }
                    },
                    onRelease = { v ->
                        if (web === v) web = null
                        v.stopLoading()
                        v.destroy()
                    }
                )
            }

            if (r == null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
                )
            }

            // Mai una pagina bianca: se la pagina non si apre, spiega perché e propone cosa fare
            pageError?.let { msg ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(t("La pagina non si è aperta", "The page did not open"), style = MaterialTheme.typography.titleMedium)
                    Text(msg, style = MaterialTheme.typography.bodyMedium)
                    Text(failedUrl ?: r?.url ?: "", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { retry() }, modifier = Modifier.fillMaxWidth()) { Text(t("Riprova", "Retry")) }
                    if (entry.internalUrl.isNotBlank() && r != null) {
                        OutlinedButton(
                            onClick = {
                                pageError = null
                                force = !r.internal
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (r.internal) t("Usa l'indirizzo esterno", "Use external address")
                                else t("Usa l'indirizzo interno", "Use internal address")
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { openInBrowser(ctx, failedUrl ?: r?.url) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(t("Apri nel browser", "Open in browser")) }
                }
            }

            fullView?.let { fv ->
                key(fv) {
                    AndroidView(factory = { fv }, modifier = Modifier.fillMaxSize().background(Color.Black))
                }
            }
        }
    }

    sslAsk?.let { a ->
        AlertDialog(
            onDismissRequest = { },
            title = { Text(t("Certificato non verificato", "Unverified certificate")) },
            text = {
                Text(
                    t(
                        "Il server ${a.host} usa un certificato HTTPS fatto in proprio (normale per i server di casa). Continua solo se è il tuo server.",
                        "The server ${a.host} uses a self-made HTTPS certificate (normal for home servers). Continue only if it is your server."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    trustedHosts.add(a.host)
                    a.handlers.forEach { it.proceed() }
                    sslAsk = null
                }) { Text(t("Continua", "Continue")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    a.handlers.forEach { it.cancel() }
                    sslAsk = null
                    pageError = t("Apertura annullata: certificato non accettato.", "Cancelled: certificate not accepted.")
                }) { Text(t("Annulla", "Cancel")) }
            }
        )
    }

    authAsk?.let { a ->
        var user by remember(a) { mutableStateOf("") }
        var pass by remember(a) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { },
            title = { Text(t("Accesso richiesto", "Sign-in required")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(a.host + (a.realm?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        label = { Text(t("Utente", "Username")) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    a.handler.proceed(user, pass)
                    authAsk = null
                }) { Text(t("Accedi", "Sign in")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    a.handler.cancel()
                    authAsk = null
                }) { Text(t("Annulla", "Cancel")) }
            }
        )
    }
}
