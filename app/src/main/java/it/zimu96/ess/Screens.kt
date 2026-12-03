package it.zimu96.ess

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.net.http.SslError
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.mutableFloatStateOf
import android.os.SystemClock
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Locale
import java.util.UUID

// Nome breve (sta intero sotto l'icona e nei menu di Android): sigla di Internal Sharing External Switching URL
const val APP_TITLE = "ISESURL"
const val APP_FULL_NAME = "Internal Sharing External Switching URL"
const val APP_SOURCE = "https://github.com/zimu96/internal-sharing-external-switching-url"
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

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

// ---------- Tema: bianco, nero o come il sistema ----------

/**
 * Contesto per la WebView con il tema scelto nell'app: così anche le pagine dei siti (prefers-color-scheme)
 * diventano chiare o scure come l'app, non come il sistema.
 */
private fun webContext(c: Context, mode: ThemeMode): Context = when (mode) {
    ThemeMode.SYSTEM -> c
    ThemeMode.DARK -> android.view.ContextThemeWrapper(c, R.style.Theme_App_Web_Dark)
    ThemeMode.LIGHT -> android.view.ContextThemeWrapper(c, R.style.Theme_App_Web_Light)
}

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
    onSurfaceVariant = Color(0xFFBBBBBB),
    // Finestre, menu e strisce: grigi neutri (senza questi Material usa un grigio-lilla che non è dell'app)
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0C),
    surfaceContainer = Color(0xFF161616),
    surfaceContainerHigh = Color(0xFF1E1E1E),
    surfaceContainerHighest = Color(0xFF282828),
    surfaceBright = Color(0xFF2C2C2C),
    surfaceDim = Color.Black,
    surfaceTint = Color(0xFF888888),
    primaryContainer = Color(0xFF2A2A2A),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF2A2A2A),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFFDDDDDD),
    onTertiary = Color.Black,
    outline = Color(0xFF5A5A5A),
    outlineVariant = Color(0xFF3A3A3A),
    inverseSurface = Color(0xFFEEEEEE),
    inverseOnSurface = Color.Black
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
    onSurfaceVariant = Color(0xFF444444),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F8F8),
    surfaceContainer = Color(0xFFF3F3F3),
    surfaceContainerHigh = Color(0xFFEDEDED),
    surfaceContainerHighest = Color(0xFFE6E6E6),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDDDDDD),
    surfaceTint = Color(0xFF888888),
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = Color.Black,
    secondaryContainer = Color(0xFFE6E6E6),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF222222),
    onTertiary = Color.White,
    outline = Color(0xFF9A9A9A),
    outlineVariant = Color(0xFFD0D0D0),
    inverseSurface = Color(0xFF222222),
    inverseOnSurface = Color.White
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
    onPickFiles: (ValueCallback<Array<Uri>>?, FileChooserParams?) -> Unit,
    onChooseDestination: (String, String, (Uri?) -> Unit) -> Unit,
    onPickFolder: ((Uri?) -> Unit) -> Unit,
    onRequestLocation: ((Boolean) -> Unit) -> Unit,
    onRequestNotifications: ((Boolean) -> Unit) -> Unit,
    // Indirizzo da aprire subito (scorciatoia sulla schermata Home); onEntryOpened lo segna come fatto
    openEntry: String? = null,
    onEntryOpened: () -> Unit = {},
    // Finestre dell'app sopra le schermate (es. scelta della cartella da caricare)
    overlay: @Composable () -> Unit = {}
) {
    val ctx = LocalContext.current
    var themeMode by remember { mutableStateOf(store.theme()) }
    var langMode by remember { mutableStateOf(store.lang()) }
    var entries by remember { mutableStateOf(store.load()) }
    var defaultId by remember { mutableStateOf(store.defaultId()) }
    var downloadMode by remember { mutableStateOf(store.downloadMode()) }
    var downloadFolder by remember { mutableStateOf(store.downloadFolder()) }

    fun setDownloadMode(mode: DownloadMode) {
        downloadMode = mode
        store.setDownloadMode(mode)
    }

    // Sceglie la cartella fissa per i download e la imposta
    fun pickDownloadFolder() {
        onPickFolder { uri ->
            if (uri != null) {
                downloadFolder = uri
                store.setDownloadFolder(uri)
                setDownloadMode(DownloadMode.FOLDER)
            }
        }
    }
    // All'avvio si apre l'indirizzo della scorciatoia o quello predefinito, se c'è; altrimenti l'elenco
    var screen by remember {
        mutableStateOf<Screen>(
            (entries.firstOrNull { it.id == openEntry } ?: entries.firstOrNull { it.id == defaultId })?.let { Screen.Viewer(it) }
                ?: Screen.Home
        )
    }
    // Scorciatoia toccata con l'app già aperta: passa a quell'indirizzo
    LaunchedEffect(openEntry) {
        val id = openEntry ?: return@LaunchedEffect
        entries.firstOrNull { it.id == id }?.let { screen = Screen.Viewer(it) }
        onEntryOpened()
    }
    // Ordine visibile: prima quello che si apre all'avvio, poi gli altri nell'ordine scelto
    val shown = entries.ordered(defaultId)
    // Indirizzi che compaiono tenendo premuta l'icona dell'app e nel menu Condividi, nello stesso ordine
    LaunchedEffect(entries, defaultId) { Shortcuts.refreshList(ctx, entries.ordered(defaultId)) }
    var toDelete by remember { mutableStateOf<Entry?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val drawerOpen = drawerState.isOpen

    fun go(target: Screen) {
        screen = target
        scope.launch { drawerState.close() }
    }
    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }

    fun setDefault(id: String?) {
        defaultId = id
        store.setDefaultId(id)
    }

    // Sposta un indirizzo su (-1) o giù (+1). Quello che si apre all'avvio resta sempre primo.
    fun canMove(e: Entry, delta: Int): Boolean {
        val now = entries.ordered(defaultId)
        val i = now.indexOfFirst { it.id == e.id }
        val j = i + delta
        return i >= 0 && j in now.indices && e.id != defaultId && now[j].id != defaultId
    }

    fun move(e: Entry, delta: Int) {
        if (!canMove(e, delta)) return
        val list = entries.ordered(defaultId).toMutableList()
        val i = list.indexOfFirst { it.id == e.id }
        list[i] = list[i + delta].also { list[i + delta] = list[i] }
        entries = list
        store.save(list)
    }

    // Spostamento tenendo premuto e trascinando (menu laterale ed elenco)
    val drawerDrag = remember { ReorderState() }
    val firstStays = tr("Quello che si apre all'avvio resta sempre primo", "The one that opens at start always stays first")
    val onBlocked: () -> Unit = { Toast.makeText(ctx, firstStays, Toast.LENGTH_SHORT).show() }

    // Mostra o toglie l'indirizzo dal menu Condividi di Android
    fun toggleShare(e: Entry) {
        entries = entries.map { if (it.id == e.id) it.copy(share = !it.share) else it }
        store.save(entries)
    }

    fun deleteEntry(e: Entry) {
        entries = entries.filterNot { it.id == e.id }
        store.save(entries)
        Shortcuts.removed(ctx, e)
        SiteIcons.forget(ctx, e)
        if (defaultId == e.id) setDefault(null)
        val s = screen
        if ((s is Screen.Viewer && s.entry.id == e.id) || (s is Screen.Edit && s.entry?.id == e.id)) screen = Screen.Home
    }

    val italian = when (langMode) {
        LangMode.IT -> true
        LangMode.EN -> false
        LangMode.SYSTEM -> Locale.getDefault().language == "it"
    }

    CompositionLocalProvider(LocalItalian provides italian) {
        AppTheme(themeMode) {
            // Se su GitHub c'è una versione più nuova: avviso con il tasto per scaricarla e installarla
            UpdatePrompt()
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
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                tr("Indirizzi", "Addresses"),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = if (entries.size > 1) 2.dp else 12.dp)
                            )
                            if (entries.size > 1) {
                                Text(
                                    tr("Tieni premuto un indirizzo e trascinalo per cambiare l'ordine", "Long-press an address and drag it to change the order"),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = 10.dp)
                                )
                            }
                            NavigationDrawerItem(
                                label = { Text(tr("Elenco indirizzi", "Address list")) },
                                icon = { Icon(Icons.Default.Home, contentDescription = null) },
                                selected = screen is Screen.Home,
                                onClick = { go(Screen.Home) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                            if (entries.isEmpty()) {
                                Text(
                                    tr("Ancora nessun indirizzo.", "No addresses yet."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 28.dp)
                                )
                            }
                            shown.forEach { e ->
                                NavigationDrawerItem(
                                    label = { EntryLabel(e, e.id == defaultId) },
                                    icon = { EntryIcon(e, 24) },
                                    badge = {
                                        EntryMenu(
                                            isDefault = e.id == defaultId,
                                            inShare = e.share,
                                            onEdit = { go(Screen.Edit(e)) },
                                            onToggleDefault = { setDefault(if (defaultId == e.id) null else e.id) },
                                            onShortcut = { Shortcuts.pin(ctx, e) },
                                            onToggleShare = { toggleShare(e) },
                                            onUp = if (canMove(e, -1)) ({ move(e, -1) }) else null,
                                            onDown = if (canMove(e, 1)) ({ move(e, 1) }) else null,
                                            onDelete = { toDelete = e }
                                        )
                                    },
                                    selected = (screen as? Screen.Viewer)?.entry?.id == e.id,
                                    onClick = { if (!drawerDrag.blocksClick()) go(Screen.Viewer(e)) },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp)
                                        .dragToReorder(e, drawerDrag, 0.dp, ::canMove, ::move, onBlocked)
                                )
                            }
                            NavigationDrawerItem(
                                label = { Text(tr("Aggiungi indirizzo", "Add address")) },
                                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                selected = false,
                                onClick = { go(Screen.Edit(null)) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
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
                            entries = shown,
                            defaultId = defaultId,
                            onMenu = openMenu,
                            onAdd = { screen = Screen.Edit(null) },
                            onOpen = { screen = Screen.Viewer(it) },
                            onEdit = { screen = Screen.Edit(it) },
                            onToggleDefault = { e -> setDefault(if (defaultId == e.id) null else e.id) },
                            onShortcut = { Shortcuts.pin(ctx, it) },
                            onToggleShare = { toggleShare(it) },
                            onMove = { e, d -> move(e, d) },
                            canMove = { e, d -> canMove(e, d) },
                            onBlocked = onBlocked,
                            onDelete = { toDelete = it }
                        )

                        Screen.Settings -> SettingsScreen(
                            current = themeMode,
                            currentLang = langMode,
                            entries = shown,
                            defaultId = defaultId,
                            onMenu = openMenu,
                            onTheme = {
                                themeMode = it
                                store.setTheme(it)
                            },
                            onLang = {
                                langMode = it
                                store.setLang(it)
                            },
                            onDefault = { setDefault(it) },
                            downloadMode = downloadMode,
                            downloadFolder = downloadFolder,
                            onDownloadMode = { m ->
                                if (m == DownloadMode.FOLDER && downloadFolder == null) pickDownloadFolder() else setDownloadMode(m)
                            },
                            onPickFolder = { pickDownloadFolder() },
                            onRequestLocation = onRequestLocation,
                            onRequestNotifications = onRequestNotifications,
                            onCredits = { screen = Screen.Credits }
                        )

                        Screen.Credits -> CreditsScreen(onMenu = openMenu)

                        is Screen.Edit -> EditScreen(
                            store = store,
                            original = s.entry,
                            isDefault = s.entry != null && s.entry.id == defaultId,
                            onRequestLocation = onRequestLocation,
                            onSave = { e, startHere ->
                                entries = if (entries.any { it.id == e.id }) {
                                    entries.map { if (it.id == e.id) e else it }
                                } else {
                                    entries + e
                                }
                                store.save(entries)
                                Shortcuts.updatePinned(ctx, e)
                                if (startHere) setDefault(e.id) else if (defaultId == e.id) setDefault(null)
                                screen = Screen.Home
                            },
                            onDelete = { toDelete = it },
                            onBack = { screen = Screen.Home }
                        )

                        // key: passando da un indirizzo all'altro si riparte da zero (rete e pagina)
                        is Screen.Viewer -> key(s.entry.id) {
                            ViewerScreen(
                                entry = s.entry,
                                drawerOpen = drawerOpen,
                                onPickFiles = onPickFiles,
                                onChooseDestination = onChooseDestination,
                                onRequestNotifications = onRequestNotifications,
                                onMenu = openMenu,
                                onBack = { screen = Screen.Home }
                            )
                        }
                    }
                }
            }

            toDelete?.let { e ->
                AlertDialog(
                    onDismissRequest = { toDelete = null },
                    title = { Text(tr("Eliminare \"${e.name}\"?", "Delete \"${e.name}\"?")) },
                    text = { Text(tr("L'indirizzo viene tolto dall'app. Il servizio non viene toccato.", "The address is removed from the app. The service itself is not touched.")) },
                    confirmButton = {
                        TextButton(onClick = {
                            deleteEntry(e)
                            toDelete = null
                        }) { Text(tr("Elimina", "Delete")) }
                    },
                    dismissButton = { TextButton(onClick = { toDelete = null }) { Text(tr("Annulla", "Cancel")) } }
                )
            }

            overlay()
        }
    }
}

// ---------- Sotto-app: un indirizzo da solo, come un'app vera ----------

/**
 * Sotto-app aperta dalla scorciatoia sulla Home, dal menu Condividi o da una notifica:
 * solo la pagina, senza la barra dell'app (restano orologio, batteria e rete di Android).
 */
@Composable
fun SubAppRoot(
    store: Store,
    entryId: String,
    sharedFiles: List<SharedFile>,
    onClearShared: () -> Unit,
    onPickFiles: (ValueCallback<Array<Uri>>?, FileChooserParams?) -> Unit,
    onChooseDestination: (String, String, (Uri?) -> Unit) -> Unit,
    onRequestNotifications: ((Boolean) -> Unit) -> Unit,
    onRequestLocation: ((Boolean) -> Unit) -> Unit,
    onClose: () -> Unit,
    onOpenApp: () -> Unit,
    overlay: @Composable () -> Unit = {}
) {
    val ctx = LocalContext.current
    val italian = remember { Downloads.italian(ctx) }
    val entry = remember(entryId) { store.load().firstOrNull { it.id == entryId } }
    // Sotto-app con una Wi-Fi di casa ma senza permesso di posizione: una domanda sola, con il popup di Android
    val permPrefs = remember { ctx.getSharedPreferences("ess_perm", Context.MODE_PRIVATE) }
    var askLocation by remember {
        mutableStateOf(
            entry != null && entry.homeNetwork.startsWith("wifi:") &&
                !NetworkSwitch.hasLocationPermission(ctx) && !permPrefs.getBoolean("locPromptDone", false)
        )
    }
    // Il tema si può cambiare dall'app principale mentre la sotto-app resta aperta
    var theme by remember { mutableStateOf(store.theme()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { theme = store.theme() }
    CompositionLocalProvider(LocalItalian provides italian) {
        AppTheme(theme) {
            // Anche aprendo una sotto-app: avviso se c'è una versione nuova dell'app
            UpdatePrompt()
            if (askLocation) {
                AlertDialog(
                    onDismissRequest = {
                        permPrefs.edit().putBoolean("locPromptDone", true).apply()
                        askLocation = false
                    },
                    title = { Text(tr("Posizione precisa", "Precise location")) },
                    text = {
                        Text(
                            tr(
                                "Per capire se sei a casa l'app deve leggere il nome della Wi-Fi, e Android lo permette solo con la posizione precisa. La posizione non viene salvata né inviata. Senza, l'app usa comunque il controllo di raggiungibilità.",
                                "To know whether you are at home the app must read the Wi-Fi name, and Android only allows it with precise location. Your location is never saved or sent. Without it, the app still uses the reachability check."
                            )
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            permPrefs.edit().putBoolean("locPromptDone", true).apply()
                            askLocation = false
                            onRequestLocation { }
                        }) { Text(tr("Consenti", "Allow")) }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            permPrefs.edit().putBoolean("locPromptDone", true).apply()
                            askLocation = false
                        }) { Text(tr("Non ora", "Not now")) }
                    }
                )
            }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if (entry == null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(tr("Questo indirizzo non c'è più nell'app.", "This address is no longer in the app."), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.size(16.dp))
                        Button(onClick = onOpenApp) { Text(tr("Apri l'app", "Open the app")) }
                    }
                } else {
                    ViewerScreen(
                        entry = entry,
                        drawerOpen = false,
                        onPickFiles = onPickFiles,
                        onChooseDestination = onChooseDestination,
                        onRequestNotifications = onRequestNotifications,
                        onMenu = {},
                        onBack = onClose,
                        standalone = true,
                        sharedFiles = sharedFiles,
                        onClearShared = onClearShared
                    )
                }
            }
            overlay()
        }
    }
}

// ---------- Elementi comuni degli indirizzi ----------

/** Indirizzo che si sta trascinando (tenuto premuto) e di quanto si è spostato il dito. */
class ReorderState {
    var dragId by mutableStateOf<String?>(null)
    var offset by mutableFloatStateOf(0f)
    var endedAt = 0L
    var warned = false

    /** true mentre si trascina o subito dopo: il tocco non apre l'indirizzo. */
    fun blocksClick(): Boolean = dragId != null || SystemClock.uptimeMillis() - endedAt < 500
}

/**
 * Tieni premuto e trascina per spostare l'indirizzo su o giù, come le icone sul telefono.
 * Quello che si apre all'avvio non si sposta e resta primo (onBlocked lo spiega se ci provi).
 * gap = spazio tra un elemento e l'altro.
 */
@Composable
private fun Modifier.dragToReorder(
    e: Entry,
    state: ReorderState,
    gap: Dp,
    canMove: (Entry, Int) -> Boolean,
    move: (Entry, Int) -> Unit,
    onBlocked: () -> Unit
): Modifier {
    val haptic = LocalHapticFeedback.current
    val canMoveNow by rememberUpdatedState(canMove)
    val moveNow by rememberUpdatedState(move)
    val blocked by rememberUpdatedState(onBlocked)
    val gapPx = with(LocalDensity.current) { gap.toPx() }
    var height by remember { mutableIntStateOf(0) }
    val dragging = state.dragId == e.id
    return this
        .onSizeChanged { height = it.height }
        .zIndex(if (dragging) 1f else 0f)
        .graphicsLayer {
            translationY = if (dragging) state.offset else 0f
            val sc = if (dragging) 1.03f else 1f
            scaleX = sc
            scaleY = sc
            alpha = if (dragging) 0.92f else 1f
        }
        .pointerInput(e.id) {
            fun end() {
                state.dragId = null
                state.offset = 0f
                state.endedAt = SystemClock.uptimeMillis()
            }
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    state.dragId = e.id
                    state.offset = 0f
                    state.warned = false
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDragEnd = { end() },
                onDragCancel = { end() },
                onDrag = { change, amount ->
                    change.consume()
                    state.offset += amount.y
                    val step = height + gapPx
                    if (step > 0f) {
                        val dir = when {
                            state.offset > step / 2 -> 1
                            state.offset < -step / 2 -> -1
                            else -> 0
                        }
                        if (dir != 0) {
                            if (canMoveNow(e, dir)) {
                                moveNow(e, dir)
                                state.offset -= dir * step
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else if (!state.warned) {
                                state.warned = true
                                blocked()
                            }
                        }
                    }
                }
            )
        }
}

@Composable
fun EntryIcon(entry: Entry, sizeDp: Int) {
    // Sempre la stessa icona (salvata la prima volta), uguale a quella delle scorciatoie sulla Home
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(initialValue = null, entry.id, entry.externalUrl, entry.internalUrl) {
        value = withContext(Dispatchers.IO) { SiteIcons.get(ctx, entry)?.asImageBitmap() }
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

/** Nome dell'indirizzo, con la stellina se si apre all'avvio. */
@Composable
private fun EntryLabel(entry: Entry, isDefault: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (isDefault) {
            Spacer(Modifier.size(6.dp))
            Icon(Icons.Default.Star, contentDescription = tr("Si apre all'avvio", "Opens at start"), modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Menu ⋮ di un indirizzo: modifica, apri all'avvio, sposta su/giù, menu Condividi, scorciatoia sulla Home, elimina.
 * onUp/onDown null = non si può spostare da quella parte.
 */
@Composable
private fun EntryMenu(
    isDefault: Boolean,
    inShare: Boolean,
    onEdit: () -> Unit,
    onToggleDefault: () -> Unit,
    onShortcut: () -> Unit,
    onToggleShare: () -> Unit,
    onUp: (() -> Unit)?,
    onDown: (() -> Unit)?,
    onDelete: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = tr("Opzioni", "Options"))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(tr("Modifica", "Edit")) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = {
                    open = false
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (isDefault) tr("Non aprire più all'avvio", "Do not open at start")
                        else tr("Apri all'avvio dell'app", "Open when the app starts")
                    )
                },
                leadingIcon = { Icon(Icons.Default.Star, contentDescription = null) },
                onClick = {
                    open = false
                    onToggleDefault()
                }
            )
            if (onUp != null) {
                DropdownMenuItem(
                    text = { Text(tr("Sposta su", "Move up")) },
                    leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) },
                    onClick = {
                        open = false
                        onUp()
                    }
                )
            }
            if (onDown != null) {
                DropdownMenuItem(
                    text = { Text(tr("Sposta giù", "Move down")) },
                    leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) },
                    onClick = {
                        open = false
                        onDown()
                    }
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        if (inShare) tr("Togli dal menu Condividi", "Remove from the Share menu")
                        else tr("Mostra nel menu Condividi", "Show in the Share menu")
                    )
                },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                onClick = {
                    open = false
                    onToggleShare()
                }
            )
            DropdownMenuItem(
                text = { Text(tr("Aggiungi alla schermata Home", "Add to Home screen")) },
                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                onClick = {
                    open = false
                    onShortcut()
                }
            )
            DropdownMenuItem(
                text = { Text(tr("Elimina", "Delete")) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                onClick = {
                    open = false
                    onDelete()
                }
            )
        }
    }
}

// ---------- Home: elenco indirizzi ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    entries: List<Entry>,
    defaultId: String?,
    onMenu: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Entry) -> Unit,
    onEdit: (Entry) -> Unit,
    onToggleDefault: (Entry) -> Unit,
    onShortcut: (Entry) -> Unit,
    onToggleShare: (Entry) -> Unit,
    onMove: (Entry, Int) -> Unit,
    canMove: (Entry, Int) -> Boolean,
    onBlocked: () -> Unit,
    onDelete: (Entry) -> Unit
) {
    val note = tr(NOTE_IT, NOTE_EN)
    val drag = remember { ReorderState() }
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
                item {
                    Column(modifier = Modifier.padding(4.dp)) {
                        Text(note, style = MaterialTheme.typography.bodySmall)
                        if (entries.size > 1) {
                            Spacer(Modifier.size(6.dp))
                            Text(
                                tr("Tieni premuto un indirizzo e trascinalo per cambiare l'ordine.", "Long-press an address and drag it to change the order."),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                items(entries, key = { it.id }) { e ->
                    val isDefault = e.id == defaultId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .dragToReorder(e, drag, 8.dp, canMove, onMove, onBlocked)
                            .clickable { if (!drag.blocksClick()) onOpen(e) }
                    ) {
                        Row(modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            EntryIcon(e, 40)
                            Spacer(Modifier.size(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                EntryLabel(e, isDefault)
                                Text(
                                    tr("Interno: ", "Internal: ") + e.internalUrl.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    tr("Esterno: ", "External: ") + e.externalUrl,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (isDefault) {
                                    Text(tr("Si apre all'avvio dell'app", "Opens when the app starts"), style = MaterialTheme.typography.labelSmall)
                                }
                                if (!e.share) {
                                    Text(tr("Non compare nel menu Condividi", "Not shown in the Share menu"), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            EntryMenu(
                                isDefault = isDefault,
                                inShare = e.share,
                                onEdit = { onEdit(e) },
                                onToggleDefault = { onToggleDefault(e) },
                                onShortcut = { onShortcut(e) },
                                onToggleShare = { onToggleShare(e) },
                                onUp = if (canMove(e, -1)) ({ onMove(e, -1) }) else null,
                                onDown = if (canMove(e, 1)) ({ onMove(e, 1) }) else null,
                                onDelete = { onDelete(e) }
                            )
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

/** Apre una pagina delle impostazioni di Android (forApp = quella di questa app). */
private fun openAndroidSettings(ctx: Context, action: String, forApp: Boolean) {
    try {
        val i = Intent(action)
        if (forApp) i.data = Uri.fromParts("package", ctx.packageName, null)
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // pagina non disponibile su questo telefono
    }
}

/**
 * Toglie delle autorizzazioni dell'app. Da Android 13 le toglie l'app stessa (Android le toglie quando l'app
 * si chiude); prima, o se non riesce, apre la pagina delle impostazioni di Android dell'app.
 */
private fun revokePermissions(ctx: Context, perms: List<String>) {
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        try {
            ctx.revokeSelfPermissionsOnKill(perms)
            Toast.makeText(
                ctx,
                if (Downloads.italian(ctx)) "Autorizzazione tolta: Android la toglie quando chiudi l'app." else "Permission removed: Android applies it when you close the app.",
                Toast.LENGTH_LONG
            ).show()
            return
        } catch (e: Exception) {
            // si passa alle impostazioni di Android
        }
    }
    openAndroidSettings(ctx, android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true)
}

/** Una riga della sezione Autorizzazioni: a cosa serve, stato, tasto per concederla e (se concessa) per toglierla. */
@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    why: String,
    ok: Boolean,
    status: String,
    button: String,
    onClick: () -> Unit,
    onRevoke: (() -> Unit)? = null
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(why, style = MaterialTheme.typography.bodySmall)
            Text(status, style = MaterialTheme.typography.labelMedium)
        }
        if (!ok) {
            Spacer(Modifier.size(8.dp))
            OutlinedButton(onClick = onClick) { Text(button) }
        } else if (onRevoke != null) {
            Spacer(Modifier.size(8.dp))
            OutlinedButton(onClick = onRevoke) { Text(tr("Togli", "Remove")) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    current: ThemeMode,
    currentLang: LangMode,
    entries: List<Entry>,
    defaultId: String?,
    onMenu: () -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onLang: (LangMode) -> Unit,
    onDefault: (String?) -> Unit,
    downloadMode: DownloadMode,
    downloadFolder: Uri?,
    onDownloadMode: (DownloadMode) -> Unit,
    onPickFolder: () -> Unit,
    onRequestLocation: ((Boolean) -> Unit) -> Unit,
    onRequestNotifications: ((Boolean) -> Unit) -> Unit,
    onCredits: () -> Unit
) {
    val ctx = LocalContext.current
    // Stato delle autorizzazioni, aggiornato anche quando torni dalle impostazioni di Android
    var check by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { check++ }
    val locPerm = remember(check) { NetworkSwitch.hasLocationPermission(ctx) }
    val locOn = remember(check) { NetworkSwitch.isLocationOn(ctx) }
    val notifOn = remember(check) { WebNotifications.allowed(ctx) }
    val allFilesOn = remember(check) { FolderUpload.hasAllFiles(ctx) }
    val store = remember { Store(ctx) }
    var folderMode by remember { mutableStateOf(store.folderMode()) }
    var switchMode by remember { mutableStateOf(store.switchMode()) }
    var iconTopFirst by remember { mutableStateOf(store.iconMenuTopFirst()) }
    fun setIconTopFirst(on: Boolean) {
        iconTopFirst = on
        store.setIconMenuTopFirst(on)
        Shortcuts.refreshList(ctx, entries)
    }
    var openWith by remember(check) { mutableStateOf(store.openWith()) }
    // Esce sempre il popup di Android. Solo se Android non lo mostra (risposta immediata e rifiuto: l'hai già
    // rifiutata troppe volte e Android la blocca) si apre la pagina delle impostazioni dell'app.
    @Suppress("UNUSED_PARAMETER")
    fun ask(what: String, request: (((Boolean) -> Unit) -> Unit)) {
        val t0 = System.currentTimeMillis()
        request { granted ->
            check++
            if (!granted && System.currentTimeMillis() - t0 < 500) {
                openAndroidSettings(ctx, android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true)
            }
        }
    }
    val granted = tr("Concessa", "Granted")
    val notGranted = tr("Non concessa", "Not granted")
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
            Text(tr("All'avvio apri", "At start open"), style = MaterialTheme.typography.titleMedium)
            OptionRow(defaultId == null, tr("L'elenco degli indirizzi", "The address list")) { onDefault(null) }
            entries.forEach { e ->
                OptionRow(defaultId == e.id, e.name) { onDefault(e.id) }
            }

            Spacer(Modifier.size(20.dp))

            Text(tr("File scaricati", "Downloaded files"), style = MaterialTheme.typography.titleMedium)
            Text(
                tr(
                    "Dove salvare i file scaricati dalle pagine (es. FileBrowser). Il download continua anche se chiudi l'app.",
                    "Where to save files downloaded from pages (e.g. FileBrowser). Downloads continue even if you close the app."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            OptionRow(downloadMode == DownloadMode.ASK, tr("Chiedi ogni volta dove salvare", "Ask where to save every time")) {
                onDownloadMode(DownloadMode.ASK)
            }
            OptionRow(downloadMode == DownloadMode.DOWNLOADS, tr("Sempre nella cartella Download", "Always in the Download folder")) {
                onDownloadMode(DownloadMode.DOWNLOADS)
            }
            OptionRow(
                downloadMode == DownloadMode.FOLDER,
                tr("Sempre in una cartella scelta da te", "Always in a folder you choose") +
                    (downloadFolder?.let { "\n" + Downloads.folderLabel(ctx, it) } ?: "")
            ) { onDownloadMode(DownloadMode.FOLDER) }
            OutlinedButton(onClick = onPickFolder, modifier = Modifier.fillMaxWidth()) {
                Text(if (downloadFolder == null) tr("Scegli la cartella", "Choose folder") else tr("Cambia cartella", "Change folder"))
            }
            Text(
                tr(
                    "Per caricare: nella pagina premi il tasto di caricamento e scegli uno o più file dal telefono, dalla scheda SD o da altre app. " +
                        "Oppure da un'altra app usa Condividi e scegli il servizio.",
                    "To upload: press the page's upload button and pick one or more files from the phone, the SD card or other apps. " +
                        "Or use Share in another app and pick the service."
                ),
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.size(20.dp))

            Text(tr("App per aprire i file", "Apps to open files"), style = MaterialTheme.typography.titleMedium)
            if (openWith.isEmpty()) {
                Text(
                    tr(
                        "Nessuna. Quando tocchi la notifica di un file scaricato scegli l'app: con «Sempre» quel tipo di file si aprirà sempre con lei.",
                        "None. When you tap the notification of a downloaded file, pick the app: with «Always» that file type will always open with it."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                openWith.toSortedMap().forEach { (kind, comp) ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(OpenWith.kindLabel(kind), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(0.35f))
                        Text(
                            OpenWith.appLabel(ctx, comp) ?: tr("app non più installata", "app no longer installed"),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(0.65f)
                        )
                        IconButton(onClick = {
                            store.setOpenWith(kind, null)
                            openWith = store.openWith()
                        }) { Icon(Icons.Default.Close, contentDescription = tr("Dimentica", "Forget")) }
                    }
                }
                Text(
                    tr("Togliendo una scelta, la prossima volta l'app chiede di nuovo.", "Remove a choice and the app will ask again next time."),
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = {
                    store.clearOpenWith()
                    openWith = emptyMap()
                }) { Text(tr("Dimentica tutte le scelte", "Forget all choices")) }
            }

            Spacer(Modifier.size(20.dp))

            Text(tr("Caricare cartelle", "Uploading folders"), style = MaterialTheme.typography.titleMedium)
            Text(
                tr(
                    "Quando una pagina chiede una cartella intera (es. «Carica cartella» di FileBrowser).",
                    "When a page asks for a whole folder (e.g. FileBrowser's «Upload folder»)."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            OptionRow(
                folderMode == FolderMode.ALL,
                tr("Tutta la memoria: scegli la cartella da un elenco dell'app, senza «Consenti»", "All storage: pick the folder from the app's list, without «Allow»")
            ) {
                folderMode = FolderMode.ALL
                store.setFolderMode(FolderMode.ALL)
                if (!allFilesOn) FolderUpload.openAllFilesSettings(ctx)
            }
            if (folderMode == FolderMode.ALL && !allFilesOn) {
                Text(
                    tr(
                        "Serve «Accesso a tutti i file» (qui sotto, in Autorizzazioni). Finché manca si usa la scelta di Android.",
                        "Needs «All files access» (below, in Permissions). Until then Android's picker is used."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            OptionRow(
                folderMode == FolderMode.ALLOWED,
                tr("Solo le cartelle che consenti tu: scelta di Android, le cartelle consentite restano in un elenco", "Only folders you allow: Android's picker, allowed folders stay in a list")
            ) {
                folderMode = FolderMode.ALLOWED
                store.setFolderMode(FolderMode.ALLOWED)
            }

            Spacer(Modifier.size(20.dp))

            if (entries.size > 1) {
                Text(tr("Menu dell'icona dell'app", "App icon menu"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr(
                        "Tenendo premuta l'icona dell'app compaiono gli indirizzi, nell'ordine dell'app. Il telefono mette il primo " +
                            "vicino all'icona: se l'icona sta in basso il menu si apre sopra e si legge al contrario.",
                        "Long-pressing the app icon shows the addresses, in the app's order. The phone puts the first one next to " +
                            "the icon: if the icon is low on the screen the menu opens above it and reads upside down."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                OptionRow(!iconTopFirst, tr("Il primo vicino all'icona (come Android)", "First one next to the icon (like Android)")) {
                    setIconTopFirst(false)
                }
                OptionRow(iconTopFirst, tr("Il primo in alto (icona nella parte bassa dello schermo)", "First one at the top (icon low on the screen)")) {
                    setIconTopFirst(true)
                }
                Spacer(Modifier.size(20.dp))
            }

            Text(tr("Cambio di rete", "Network change"), style = MaterialTheme.typography.titleMedium)
            Text(
                tr("Quando esci di casa o rientri con una pagina aperta.", "When you leave or come back home with a page open."),
                style = MaterialTheme.typography.bodySmall
            )
            OptionRow(switchMode == SwitchMode.AUTO, tr("Automatico: passa da solo all'altro indirizzo", "Automatic: switches to the other address by itself")) {
                switchMode = SwitchMode.AUTO
                store.setSwitchMode(SwitchMode.AUTO)
            }
            OptionRow(switchMode == SwitchMode.ASK, tr("Avvisami: compare un avviso in alto e passi tu con un tocco", "Tell me: a notice appears at the top and you switch with one tap")) {
                switchMode = SwitchMode.ASK
                store.setSwitchMode(SwitchMode.ASK)
            }
            Text(
                tr(
                    "Mentre la pagina carica file o l'app scarica, l'indirizzo non cambia mai da solo: compare solo l'avviso. " +
                        "I download dell'app, se la rete cambia, riprendono dall'altro indirizzo dal punto in cui erano arrivati.",
                    "While the page uploads files or the app downloads, the address never changes by itself: only the notice appears. " +
                        "App downloads resume from the other address where they stopped if the network changes."
                ),
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.size(20.dp))

            Text(tr("Autorizzazioni", "Permissions"), style = MaterialTheme.typography.titleMedium)
            PermissionRow(
                icon = Icons.Default.LocationOn,
                title = tr("Posizione precisa", "Precise location"),
                why = tr(
                    "Serve solo a leggere il nome della Wi-Fi per capire se sei a casa. La posizione non viene salvata né inviata.",
                    "Only used to read the Wi-Fi name to know if you are at home. Your location is never saved or sent."
                ),
                ok = locPerm,
                status = if (locPerm) granted else notGranted,
                button = tr("Concedi", "Allow"),
                onClick = { ask("loc", onRequestLocation) },
                onRevoke = {
                    revokePermissions(
                        ctx,
                        listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                }
            )
            PermissionRow(
                icon = Icons.Default.LocationOn,
                title = tr("Posizione del telefono", "Phone location"),
                why = tr(
                    "Android dice il nome della Wi-Fi solo con la Posizione accesa.",
                    "Android tells the Wi-Fi name only with Location turned on."
                ),
                ok = locOn,
                status = if (locOn) tr("Accesa", "On") else tr("Spenta", "Off"),
                button = tr("Accendi", "Turn on"),
                onClick = { openAndroidSettings(ctx, android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS, false) }
            )
            PermissionRow(
                icon = Icons.Default.Notifications,
                title = tr("Notifiche", "Notifications"),
                why = tr(
                    "Le notifiche delle pagine aperte nell'app arrivano come notifiche di Android (con l'app aperta o in sottofondo). Servono anche per vedere l'avanzamento dei download.",
                    "Notifications from pages open in the app arrive as Android notifications (while the app is open or in the background). Also used to show download progress."
                ),
                ok = notifOn,
                status = if (notifOn) granted else notGranted,
                button = tr("Concedi", "Allow"),
                onClick = { ask("notif", onRequestNotifications) },
                onRevoke = { revokePermissions(ctx, listOf(android.Manifest.permission.POST_NOTIFICATIONS)) }
            )
            PermissionRow(
                icon = Icons.AutoMirrored.Filled.List,
                title = tr("Accesso a tutti i file", "All files access"),
                why = tr(
                    "Facoltativa. Dà all'app la lettura e la scrittura di tutta la memoria. Serve per caricare cartelle intere senza premere «Consenti» ogni volta: scegli la cartella da un elenco dell'app (memoria e scheda SD). Le pagine ricevono solo i file della cartella che scegli tu. Android non la mette in «Autorizzazioni app»: si toglie dalla sua pagina speciale, che si apre con «Togli».",
                    "Optional. Gives the app read and write access to all storage. Used to upload whole folders without pressing «Allow» every time: pick the folder from the app's own list (storage and SD card). Pages only receive the files of the folder you choose. Android does not list it under “App permissions”: it is removed from its own special page, which «Remove» opens."
                ),
                ok = allFilesOn,
                status = if (allFilesOn) granted else notGranted,
                button = tr("Concedi", "Allow"),
                onClick = { FolderUpload.openAllFilesSettings(ctx) },
                onRevoke = { FolderUpload.openAllFilesSettings(ctx) }
            )
            Text(
                tr(
                    "Wi-Fi, rete, Internet e download in sottofondo sono autorizzazioni normali di Android: si concedono all'installazione, non si possono togliere e non compaiono nell'elenco di Android. Il nome della Wi-Fi si legge solo con la Posizione precisa: se la togli, l'app non lo legge più.",
                    "Wi-Fi, network, Internet and background downloads are normal Android permissions: they are granted at install, cannot be removed and are not listed by Android. The Wi-Fi name can only be read with Precise location: if you remove it, the app can no longer read it."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = {
                openAndroidSettings(ctx, android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true)
            }) { Text(tr("Apri le impostazioni di Android per questa app", "Open Android settings for this app")) }

            Spacer(Modifier.size(20.dp))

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

            UpdateSection()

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
    val ctx = LocalContext.current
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
            Text(APP_FULL_NAME, style = MaterialTheme.typography.bodySmall)
            Text(tr("Versione $APP_VERSION", "Version $APP_VERSION"))
            Text(tr("Creato da zimu96, insieme a Claude Code (Anthropic).", "Created by zimu96, together with Claude Code (Anthropic)."))
            Text(
                tr(
                    "Software libero con licenza GNU GPL v3: puoi usarlo, modificarlo e ridistribuirlo, " +
                        "ma le versioni modificate devono restare aperte con la stessa licenza e citare l'autore.",
                    "Free software under the GNU GPL v3: you can use, modify and redistribute it, " +
                        "but modified versions must stay open under the same license and credit the author."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                tr("Codice sorgente: ", "Source code: ") + APP_SOURCE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable { openInBrowser(ctx, APP_SOURCE) }
            )
            Spacer(Modifier.size(8.dp))
            Text(tr("Librerie e componenti usati:", "Libraries and components used:"), style = MaterialTheme.typography.titleSmall)
            Text("Jetpack Compose e Material 3 (Apache 2.0)")
            Text("AndroidX WebKit (Apache 2.0)")
            Text("Material Icons (Apache 2.0)")
            Text(tr("PDF.js di Mozilla (Apache 2.0): anteprima dei PDF", "Mozilla PDF.js (Apache 2.0): PDF preview"))
            Text("Android System WebView (Chromium)")
        }
    }
}

// ---------- Aggiungi / modifica indirizzo ----------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditScreen(
    store: Store,
    original: Entry?,
    isDefault: Boolean,
    onRequestLocation: ((Boolean) -> Unit) -> Unit,
    onSave: (Entry, Boolean) -> Unit,
    onDelete: (Entry) -> Unit,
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
    // Opzioni avanzate: Cloudflare Access con token di servizio (menu nascosto, si apre a mano)
    var accessOn by remember { mutableStateOf(original?.usesAccess == true) }
    var accessId by remember { mutableStateOf(original?.accessId ?: "") }
    var accessSecret by remember { mutableStateOf(original?.accessSecret ?: "") }
    // Il menu avanzato parte sempre chiuso (anche se Cloudflare Access è già attivo): si apre a mano
    var advancedOpen by remember { mutableStateOf(false) }
    // Compare nel menu Condividi di Android (da togliere per i servizi che non ricevono file, es. n8n)
    var inShare by remember { mutableStateOf(original?.share ?: true) }
    var startHere by remember { mutableStateOf(isDefault) }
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
                .consumeWindowInsets(padding)
                .imePadding()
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

            // Menu nascosto: serve solo a chi protegge il servizio con Cloudflare Access (login via email)
            TextButton(onClick = { advancedOpen = !advancedOpen }) {
                Text(
                    t("Opzioni avanzate", "Advanced options") + if (advancedOpen) "  ▲" else "  ▼"
                )
            }
            AnimatedVisibility(visible = advancedOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { accessOn = !accessOn },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = accessOn, onCheckedChange = { accessOn = it })
                        Text(t("Usa Cloudflare Access (token di servizio)", "Use Cloudflare Access (service token)"))
                    }
                    Text(
                        t(
                            "Funziona SOLO con Cloudflare. Serve se rendi raggiungibile il servizio da fuori casa con Cloudflare (Tunnel) e lo hai protetto con Cloudflare Access, cioè il login con il codice via email: senza questa opzione i caricamenti di file grossi possono fallire con «Network error».\n\nL'app manda questi due valori a Cloudflare, solo per l'indirizzo esterno, e Cloudflare la fa entrare senza chiedere l'email. Il browser normale continua a usare l'email. Il Client Secret resta sul telefono, cifrato.\n\nQuesta funzione è pensata per Cloudflare, perché è quello che usa chi ha fatto l'app. Con altri sistemi per l'accesso da fuori (Tailscale, VPN, altri servizi) non serve e non è detto che funzioni.",
                            "Works ONLY with Cloudflare. Use it if you make the service reachable from outside your home with Cloudflare (Tunnel) and protect it with Cloudflare Access, i.e. the email code login: without this option uploads of large files can fail with “Network error”.\n\nThe app sends these two values to Cloudflare, only for the external address, and Cloudflare lets it in without asking for the email. A normal browser keeps using the email. The Client Secret stays on the phone, encrypted.\n\nThis feature is designed for Cloudflare, because that is what the app's author uses. With other systems for outside access (Tailscale, VPN, other services) it is not needed and may not work."
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = { openInBrowser(ctx, CLOUDFLARE_ACCESS_HELP_URL) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(t("Come si crea il token (pagina di Cloudflare)", "How to create the token (Cloudflare page)")) }
                    Text(
                        t(
                            "In Cloudflare Zero Trust: crea il token in Access → Service Auth, poi nell'applicazione aggiungi una regola «Service Auth» che accetta quel token. Con altri sistemi (non Cloudflare) questa opzione non serve.",
                            "In Cloudflare Zero Trust: create the token in Access → Service Auth, then add a «Service Auth» rule to the application that accepts that token. With other systems (not Cloudflare) this option is not needed."
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (accessOn) {
                        OutlinedTextField(
                            value = accessId,
                            onValueChange = { accessId = it.trim() },
                            label = { Text("Client ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = accessSecret,
                            onValueChange = { accessSecret = it.trim() },
                            label = { Text("Client Secret") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().clickable { startHere = !startHere },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = startHere, onCheckedChange = { startHere = it })
                Text(t("Apri questo indirizzo all'avvio dell'app", "Open this address when the app starts"))
            }

            Row(
                modifier = Modifier.fillMaxWidth().clickable { inShare = !inShare },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = inShare, onCheckedChange = { inShare = it })
                Column {
                    Text(t("Mostra nel menu Condividi di Android", "Show in Android's Share menu"))
                    Text(
                        t(
                            "Lascia la spunta se il servizio riceve file dal telefono (es. FileBrowser). Toglila per quelli che non servono per caricare (es. n8n): restano nell'app e sulla Home.",
                            "Keep it ticked if the service receives files from the phone (e.g. FileBrowser). Untick it for those not used for uploading (e.g. n8n): they stay in the app and on the Home screen."
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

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
                            homeNetwork = home,
                            share = inShare,
                            accessId = if (accessOn) accessId.trim() else "",
                            accessSecret = if (accessOn) accessSecret.trim() else ""
                        ),
                        startHere
                    )
                },
                enabled = name.isNotBlank() && external.isNotBlank() &&
                    (!accessOn || (accessId.isNotBlank() && accessSecret.isNotBlank())),
                modifier = Modifier.fillMaxWidth()
            ) { Text(t("Salva", "Save")) }

            if (original != null) {
                OutlinedButton(
                    onClick = { onDelete(original) },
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

/** Pagina di Cloudflare che spiega come creare il token di servizio per Access. */
private const val CLOUDFLARE_ACCESS_HELP_URL =
    "https://developers.cloudflare.com/cloudflare-one/access-controls/service-credentials/service-tokens/"

/** Risultato di evaluateJavascript (testo JSON) come stringa normale. */
private fun jsString(res: String?): String = try {
    if (res == null || res == "null") "" else (JSONTokener(res).nextValue() as? String) ?: ""
} catch (e: Exception) {
    ""
}

/** Promemoria semplice (non osservato da Compose): "alla prossima apertura ricarica la pagina". */
private class Flag(var on: Boolean = false)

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

/** true se la pagina sta caricando file (vedi [PageWatch]). */
private suspend fun pageUploading(w: WebView?): Boolean {
    if (w == null) return false
    val answer = CompletableDeferred<Boolean>()
    try {
        w.evaluateJavascript(PageWatch.BUSY_JS) { answer.complete(it == "true") }
    } catch (e: Exception) {
        return false
    }
    return withTimeoutOrNull(1500) { answer.await() } ?: false
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ViewerScreen(
    entry: Entry,
    drawerOpen: Boolean,
    onPickFiles: (ValueCallback<Array<Uri>>?, FileChooserParams?) -> Unit,
    onChooseDestination: (String, String, (Uri?) -> Unit) -> Unit,
    onRequestNotifications: ((Boolean) -> Unit) -> Unit,
    onMenu: () -> Unit,
    onBack: () -> Unit,
    // true = sotto-app: niente barra dell'app, indietro dalla prima pagina la chiude
    standalone: Boolean = false,
    // File arrivati dal menu Condividi, pronti per il tasto di caricamento della pagina
    sharedFiles: List<SharedFile> = emptyList(),
    onClearShared: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val hostView = LocalView.current
    val italian = LocalItalian.current
    fun t(ita: String, eng: String) = if (italian) ita else eng
    val pickFiles by rememberUpdatedState(onPickFiles)
    val chooseDestination by rememberUpdatedState(onChooseDestination)
    val requestNotifications by rememberUpdatedState(onRequestNotifications)
    val scope = rememberCoroutineScope()

    var attempt by remember { mutableIntStateOf(0) }
    // null = scelta automatica, true = forza interno, false = forza esterno
    var force by remember { mutableStateOf<Boolean?>(null) }
    val resolved by produceState<Resolved?>(initialValue = null, attempt, force, italian) {
        value = null
        value = withContext(Dispatchers.IO) { NetworkSwitch.resolve(ctx, entry, italian, force) }
    }

    var web by remember { mutableStateOf<WebView?>(null) }
    var webKey by remember { mutableIntStateOf(0) }
    val store = remember { Store(ctx) }
    // Tema chiaro/scuro scelto nell'app: lo seguono anche le pagine dei siti (menu, finestre, tasti del sito)
    var webTheme by remember { mutableStateOf(store.theme()) }
    // Pagina da riaprire quando la WebView viene ricreata per il cambio di tema: [pagina, indirizzo di base]
    val restoreUrl = remember { arrayOfNulls<String>(2) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = store.theme()
        if (now != webTheme) {
            restoreUrl[0] = web?.url
            restoreUrl[1] = web?.tag as? String
            webTheme = now
            webKey++
        }
    }
    var barVisible by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var failedUrl by remember { mutableStateOf<String?>(null) }
    var autoRetried by remember { mutableStateOf(false) }
    val reloadNext = remember { Flag() }
    var menuOpen by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var sslAsk by remember { mutableStateOf<SslAsk?>(null) }
    var authAsk by remember { mutableStateOf<AuthAsk?>(null) }
    var fullView by remember { mutableStateOf<View?>(null) }
    var fullCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val trustedHosts = remember { mutableSetOf<String>() }
    // Avviso del cambio di rete: l'indirizzo giusto adesso (si passa toccando) e se c'è un caricamento in corso
    var switchOffer by remember { mutableStateOf<Resolved?>(null) }
    var switchBusy by remember { mutableStateOf(false) }
    // Colore del sito, per la striscia sotto l'orologio nelle sotto-app
    var pageColor by remember { mutableStateOf<Int?>(null) }

    // File scaricati dall'app per un collegamento condiviso: dopo il caricamento non servono più, si cancellano
    LaunchedEffect(web) {
        var seen = false
        while (true) {
            delay(2000)
            if (!SharedCache.hasHanded()) {
                seen = false
                continue
            }
            if (pageUploading(web)) seen = true
            else if (seen) {
                SharedCache.deleteHanded()
                seen = false
            }
        }
    }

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
            f != null -> w.loadUrl(f, entry.accessHeaders(f))
            // Con Cloudflare Access: ricarica rimandando il token, così riparte anche se la sessione è scaduta
            entry.usesAccess && !w.url.isNullOrBlank() -> w.loadUrl(w.url!!, entry.accessHeaders(w.url))
            else -> w.reload()
        }
    }

    // Ricontrolla la rete e apre la pagina sull'indirizzo giusto (stessa pagina, altro indirizzo).
    // reload = ricarica anche se l'indirizzo resta lo stesso.
    fun recheck(reload: Boolean = true) {
        force = null
        reloadNext.on = reload
        attempt++
    }

    // Cambio di rete (es. esci di casa: Wi-Fi -> dati): passa da solo all'altro indirizzo, senza errori
    DisposableEffect(Unit) {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        var currentNet: Network? = cm.activeNetwork
        var pending: Job? = null
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (network == currentNet) return
                currentNet = network
                changed()
            }

            override fun onLost(network: Network) {
                if (network != currentNet) return
                currentNet = null
                changed()
            }

            fun changed() {
                pending?.cancel()
                pending = scope.launch {
                    delay(1500)
                    Log.i(LOG_TAG, "rete cambiata: ricontrollo l'indirizzo")
                    val broken = pageError != null || failedUrl != null
                    val cur = resolved
                    if (cur == null) {
                        recheck(reload = broken)
                        return@launch
                    }
                    val next = withContext(Dispatchers.IO) { NetworkSwitch.resolve(ctx, entry, italian, null) }
                    if (next.url == cur.url) {
                        // Stesso indirizzo: ricarica solo se la pagina era in errore, così non perdi quello che stavi facendo
                        switchOffer = null
                        if (broken) recheck(reload = true)
                        return@launch
                    }
                    // Mai cambiare indirizzo da soli mentre la pagina carica file (o l'app scarica): solo l'avviso
                    val busy = Downloads.busy() || pageUploading(web)
                    if (store.switchMode() == SwitchMode.AUTO && !busy) {
                        switchOffer = null
                        recheck(reload = broken)
                    } else {
                        Log.i(LOG_TAG, "rete cambiata: propongo ${next.url} (caricamento in corso: $busy)")
                        switchBusy = busy
                        switchOffer = next
                    }
                }
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            Log.w(LOG_TAG, "impossibile seguire i cambi di rete: $e")
        }
        onDispose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
                // già tolto
            }
        }
    }

    LaunchedEffect(resolved) {
        val now = resolved
        if (now != null && switchOffer?.url == now.url) switchOffer = null
    }

    // Le barre di Android (orologio, batteria, rete) restano sempre visibili: scorrendo si nasconde
    // solo la barra dell'app. Spariscono solo con un video a schermo intero.
    val activity = remember(ctx) { ctx.findActivity() }
    val videoFull = fullView != null
    LaunchedEffect(videoFull) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, hostView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (!videoFull) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let {
                WindowCompat.getInsetsController(it, hostView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Sotto-app: la striscia sotto l'orologio prende il colore del sito, con orologio e icone leggibili
    val statusColor = pageColor?.let { Color(it) } ?: MaterialTheme.colorScheme.background
    val lightStatus = statusColor.luminance() > 0.5f
    LaunchedEffect(lightStatus, standalone, videoFull) {
        if (!standalone || videoFull) return@LaunchedEffect
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, hostView).isAppearanceLightStatusBars = lightStatus
    }

    BackHandler(enabled = fullView != null) { exitFullscreen() }
    BackHandler(enabled = !drawerOpen && fullView == null) {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else onBack()
    }

    val r = resolved

    Scaffold(
        containerColor = if (standalone) statusColor else MaterialTheme.colorScheme.background,
        topBar = {
            if (standalone) {
                Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(statusColor))
            } else Column {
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
                                        text = { Text(t("Torna all'elenco", "Back to the list")) },
                                        leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            onBack()
                                        }
                                    )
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
                                            recheck()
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
                                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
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
        Box(modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            key(webKey) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { c ->
                        WebView(webContext(c, webTheme)).apply {
                            // IMPORTANTE: senza MATCH_PARENT la WebView si crede "alta quanto il contenuto"
                            // e per le pagine 100vh vale 0: i siti come n8n restano neri.
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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

                            // File: i download creati dalla pagina (blob) passano da qui
                            val files = FilesBridge(c.applicationContext, entry)
                            addJavascriptInterface(files, "IsesuFiles")

                            // Notifiche dei siti -> notifiche di Android; nomi dei file scaricati
                            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                addJavascriptInterface(
                                    WebNotificationBridge(c.applicationContext, entry, this) { cb -> requestNotifications(cb) },
                                    "IsesuBridge"
                                )
                                WebViewCompat.addDocumentStartJavaScript(this, WebNotifications.SCRIPT, setOf("*"))
                                WebViewCompat.addDocumentStartJavaScript(this, Downloads.SCRIPT, setOf("*"))
                                // Caricamento di cartelle intere con le sottocartelle
                                addJavascriptInterface(FolderBridge(), "IsesuFolders")
                                WebViewCompat.addDocumentStartJavaScript(this, FolderUpload.SCRIPT, setOf("*"))
                                // Caricamenti in corso (per non cambiare indirizzo nel mezzo)
                                WebViewCompat.addDocumentStartJavaScript(this, PageWatch.SCRIPT, setOf("*"))
                                // PDF: il WebView non li mostra da solo, li disegna PDF.js (dentro l'app)
                                WebViewCompat.addDocumentStartJavaScript(this, PdfView.SCRIPT, setOf("*"))
                            }

                            // true se l'ultima apertura della pagina principale è fallita
                            var loadFailed = false

                            webViewClient = object : WebViewClient() {
                                // File di PDF.js serviti dall'app (percorso /__isesurl/pdfjs/ sullo stesso sito della pagina)
                                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                                    PdfView.intercept(view.context, request)

                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val scheme = request.url.scheme?.lowercase() ?: return false
                                    if (scheme in listOf("http", "https", "about", "data", "blob", "javascript")) return false
                                    openOtherScheme(view.context, request.url)
                                    return true
                                }

                                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                    pageError = null
                                    loadFailed = false
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    CookieManager.getInstance().flush()
                                    if (standalone) {
                                        view.evaluateJavascript(PageWatch.COLOR_JS) { res -> pageColor = PageWatch.parseColor(jsString(res)) }
                                    }
                                    // Pagina aperta davvero: al prossimo errore si potrà riprovare di nuovo da soli
                                    if (!loadFailed) autoRetried = false
                                }

                                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                    Log.w(LOG_TAG, "errore ${error.errorCode} ${error.description} su ${request.url} (principale=${request.isForMainFrame})")
                                    if (!request.isForMainFrame) return
                                    val desc = error.description?.toString() ?: ""
                                    if (desc.contains("ERR_ABORTED")) return
                                    loadFailed = true
                                    failedUrl = request.url.toString()
                                    // Prima di mostrare l'errore riprova una volta da solo: forse è cambiata la rete
                                    if (force == null && !autoRetried) {
                                        autoRetried = true
                                        recheck()
                                        return
                                    }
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
                                    pickFiles(callback, params)
                                    return true
                                }

                                // Video a schermo intero (es. Jellyfin)
                                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                    view.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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

                            // Download: nome giusto del file, poi "dove salvare" (secondo le Impostazioni),
                            // poi scaricamento in sottofondo con i cookie del login (interno o esterno)
                            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                val view = this
                                val referer = view.url
                                Log.i(LOG_TAG, "download richiesto: $url ($mimeType)")
                                view.evaluateJavascript("window.__isesuName ? window.__isesuName(${JSONObject.quote(url)}) : ''") { res ->
                                    val name = Downloads.clean(jsString(res).ifBlank { Downloads.fileName(url, contentDisposition, mimeType) })
                                    val mime = Downloads.mimeFor(name, mimeType)
                                    chooseDestination(name, mime) { dest ->
                                        if (dest != null) {
                                            val host = Uri.parse(url).host
                                            val insecure = if (host != null && host in trustedHosts) host else null
                                            val cookie = try {
                                                CookieManager.getInstance().getCookie(url)
                                            } catch (e: Exception) {
                                                null
                                            }
                                            Downloads.start(c, view, files, url, dest, name, mime, userAgent, referer, insecure, cookie, entry)
                                            val note = if (WebNotifications.allowed(c)) "" else t(
                                                " (attiva le notifiche nelle Impostazioni per vedere l'avanzamento)",
                                                " (turn on notifications in Settings to see progress)"
                                            )
                                            Toast.makeText(c, t("Download avviato: ", "Download started: ") + name + note, Toast.LENGTH_LONG).show()
                                        }
                                    }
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
                        if (r != null && (v.tag != r.url || reloadNext.on)) {
                            val oldBase = v.tag as? String
                            reloadNext.on = false
                            v.tag = r.url
                            pageError = null
                            failedUrl = null
                            val target = if (oldBase == null && restoreUrl[0] != null) {
                                NetworkSwitch.switchUrl(restoreUrl[0], restoreUrl[1], r.url)
                            } else {
                                NetworkSwitch.switchUrl(v.url, oldBase, r.url)
                            }
                            restoreUrl[0] = null
                            restoreUrl[1] = null
                            Log.i(LOG_TAG, "apro $target")
                            // Cloudflare Access: il token va solo all'indirizzo esterno; Cloudflare risponde con il
                            // cookie di accesso e da lì in poi caricamenti e download passano da soli
                            v.loadUrl(target, entry.accessHeaders(target))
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
                    Button(onClick = { recheck() }, modifier = Modifier.fillMaxWidth()) { Text(t("Ricontrolla la rete", "Recheck network")) }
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
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                        Text(if (standalone) t("Chiudi", "Close") else t("Torna all'elenco", "Back to the list"))
                    }
                }
            }

            // Cambio di rete: avviso semplice in alto, si passa all'altro indirizzo con un tocco
            switchOffer?.let { offer ->
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (offer.internal) "🏠" else "📶", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.size(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (offer.internal) t("Sei a casa", "You are at home") else t("Sei fuori casa", "You are away from home"),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                when {
                                    switchBusy -> t("Caricamento in corso: passa quando ha finito", "Upload in progress: switch when it is done")
                                    offer.internal -> t("Con l'indirizzo interno va più veloce", "The internal address is faster")
                                    else -> t("L'indirizzo interno non risponde più", "The internal address no longer answers")
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(
                            onClick = {
                                switchOffer = null
                                recheck(reload = false)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                        ) { Text(if (offer.internal) t("Passa all'interno", "Use internal") else t("Passa all'esterno", "Use external")) }
                        IconButton(onClick = { switchOffer = null }) {
                            Icon(Icons.Default.Close, contentDescription = t("Chiudi", "Close"))
                        }
                    }
                }
            }

            // File arrivati dal menu Condividi: si caricano con il tasto di caricamento della pagina
            if (sharedFiles.isNotEmpty()) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (sharedFiles.size == 1) t("1 file pronto da caricare", "1 file ready to upload")
                                else t("${sharedFiles.size} file pronti da caricare", "${sharedFiles.size} files ready to upload"),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                sharedFiles.joinToString(", ") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                t(
                                    "Entra nella cartella che vuoi, tieni premuto sulla cartella (o su uno spazio vuoto dentro) e scegli Carica",
                                    "Open the folder you want, long-press the folder (or an empty spot inside) and choose Upload"
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(
                            onClick = onClearShared,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                        ) { Text(t("Annulla", "Cancel")) }
                    }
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
                    AuthCache.put(a.host, user, pass)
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
