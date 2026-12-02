package it.zimu96.ess

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Una condivisione da aprire.
 * homeNetwork: "wifi:<nome rete>" oppure "eth" (cavo/USB Ethernet) oppure "" (nessuna rete di casa).
 */
data class Entry(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val internalUrl: String,
    val externalUrl: String,
    val homeNetwork: String,
    // false = non compare nel menu Condividi di Android (es. servizi che non ricevono file, come n8n)
    val share: Boolean = true,
    // Opzione avanzata: Cloudflare Access con token di servizio (Client ID + Client Secret).
    // Vuoti = non usato. Il secret sul telefono è cifrato (vedi Secrets).
    val accessId: String = "",
    val accessSecret: String = ""
) {
    /** Cloudflare Access attivo per questo indirizzo (servono tutti e due i valori). */
    val usesAccess: Boolean get() = accessId.isNotBlank() && accessSecret.isNotBlank()

    /**
     * Intestazioni di Cloudflare Access da mandare insieme alla richiesta, SOLO se [url] è sul server
     * esterno di questo indirizzo: mai verso l'indirizzo interno né verso altri siti (a cui Cloudflare
     * non serve e a cui non si devono dare i valori).
     */
    fun accessHeaders(url: String?): Map<String, String> {
        if (!usesAccess || url.isNullOrBlank()) return emptyMap()
        val want = try { Uri.parse(externalUrl).host } catch (e: Exception) { null }
        val got = try { Uri.parse(url).host } catch (e: Exception) { null }
        if (want.isNullOrBlank() || !want.equals(got, ignoreCase = true)) return emptyMap()
        return mapOf(
            "CF-Access-Client-Id" to accessId.trim(),
            "CF-Access-Client-Secret" to accessSecret.trim()
        )
    }
}

/**
 * Ordine in cui si vedono gli indirizzi (elenco, menu laterale, menu Condividi, icona dell'app):
 * prima quello che si apre all'avvio, poi gli altri nell'ordine scelto dall'utente.
 */
fun List<Entry>.ordered(defaultId: String?): List<Entry> {
    val first = firstOrNull { it.id == defaultId } ?: return this
    return listOf(first) + filterNot { it.id == defaultId }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class LangMode { SYSTEM, IT, EN }

/** Dove salvare i file scaricati: chiedi ogni volta, sempre in Download, sempre in una cartella scelta. */
enum class DownloadMode { ASK, DOWNLOADS, FOLDER }

/** Caricare cartelle: da tutta la memoria (serve "Accesso a tutti i file") o solo da quelle consentite. */
enum class FolderMode { ALL, ALLOWED }

/** Cambio di rete: l'app passa da sola all'altro indirizzo, oppure mostra un avviso e passa quando tocchi. */
enum class SwitchMode { AUTO, ASK }

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("ess", Context.MODE_PRIVATE)

    fun load(): List<Entry> {
        val raw = prefs.getString("entries", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Entry(
                id = o.getString("id"),
                name = o.getString("name"),
                internalUrl = o.optString("internal"),
                externalUrl = o.optString("external"),
                homeNetwork = o.optString("home"),
                share = o.optBoolean("share", true),
                accessId = o.optString("accessId"),
                accessSecret = Secrets.decrypt(o.optString("accessSecret"))
            )
        }
    }

    fun save(entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("name", e.name)
                    .put("internal", e.internalUrl)
                    .put("external", e.externalUrl)
                    .put("home", e.homeNetwork)
                    .put("share", e.share)
                    .put("accessId", e.accessId)
                    .put("accessSecret", Secrets.encrypt(e.accessSecret))
            )
        }
        prefs.edit().putString("entries", arr.toString()).apply()
    }

    fun theme(): ThemeMode =
        try {
            ThemeMode.valueOf(prefs.getString("theme", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        } catch (e: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun lang(): LangMode =
        try {
            LangMode.valueOf(prefs.getString("lang", LangMode.SYSTEM.name) ?: LangMode.SYSTEM.name)
        } catch (e: IllegalArgumentException) {
            LangMode.SYSTEM
        }

    fun setLang(mode: LangMode) {
        prefs.edit().putString("lang", mode.name).apply()
    }

    fun knownNetworks(): List<String> =
        (prefs.getStringSet("networks", emptySet()) ?: emptySet()).sorted()

    fun rememberNetwork(ssid: String) {
        val set = (prefs.getStringSet("networks", emptySet()) ?: emptySet()).toMutableSet()
        if (set.add(ssid)) {
            prefs.edit().putStringSet("networks", set).apply()
        }
    }

    /** Indirizzo da aprire subito all'avvio dell'app (null = elenco). */
    fun defaultId(): String? = prefs.getString("default", null)

    fun setDefaultId(id: String?) {
        val edit = prefs.edit()
        if (id == null) edit.remove("default") else edit.putString("default", id)
        edit.apply()
    }

    fun downloadMode(): DownloadMode =
        try {
            DownloadMode.valueOf(prefs.getString("download_mode", DownloadMode.ASK.name) ?: DownloadMode.ASK.name)
        } catch (e: IllegalArgumentException) {
            DownloadMode.ASK
        }

    fun setDownloadMode(mode: DownloadMode) {
        prefs.edit().putString("download_mode", mode.name).apply()
    }

    /** Cartella scelta per i download (permesso Android salvato). */
    fun downloadFolder(): Uri? = prefs.getString("download_folder", null)?.let { Uri.parse(it) }

    fun setDownloadFolder(uri: Uri?) {
        val edit = prefs.edit()
        if (uri == null) edit.remove("download_folder") else edit.putString("download_folder", uri.toString())
        edit.apply()
    }

    /** Cartelle già consentite per il caricamento (la più recente per prima). */
    fun uploadFolders(): List<Uri> {
        val arr = JSONArray(prefs.getString("upload_folders", "[]") ?: "[]")
        return (0 until arr.length()).map { Uri.parse(arr.getString(it)) }
    }

    fun setUploadFolders(list: List<Uri>) {
        prefs.edit().putString("upload_folders", JSONArray(list.map { it.toString() }).toString()).apply()
    }

    fun folderMode(): FolderMode =
        try {
            FolderMode.valueOf(prefs.getString("folder_mode", FolderMode.ALL.name) ?: FolderMode.ALL.name)
        } catch (e: IllegalArgumentException) {
            FolderMode.ALL
        }

    fun setFolderMode(mode: FolderMode) {
        prefs.edit().putString("folder_mode", mode.name).apply()
    }

    fun switchMode(): SwitchMode =
        try {
            SwitchMode.valueOf(prefs.getString("switch_mode", SwitchMode.AUTO.name) ?: SwitchMode.AUTO.name)
        } catch (e: IllegalArgumentException) {
            SwitchMode.AUTO
        }

    fun setSwitchMode(mode: SwitchMode) {
        prefs.edit().putString("switch_mode", mode.name).apply()
    }

    /**
     * Menu che esce tenendo premuta l'icona dell'app: il launcher mette il primo indirizzo vicino all'icona,
     * quindi con l'icona in basso il menu si legge al contrario. true = primo in alto (ordine invertito).
     */
    fun iconMenuTopFirst(): Boolean = prefs.getBoolean("icon_menu_top_first", false)

    fun setIconMenuTopFirst(on: Boolean) {
        prefs.edit().putBoolean("icon_menu_top_first", on).apply()
    }

    /** App scelte con «Sempre» per aprire i file scaricati: tipo di file (es. "zip") -> app (pacchetto/attività). */
    fun openWith(): Map<String, String> {
        val o = JSONObject(prefs.getString("open_with", "{}") ?: "{}")
        return o.keys().asSequence().associateWith { o.getString(it) }
    }

    fun setOpenWith(kind: String, component: String?) {
        val o = JSONObject(prefs.getString("open_with", "{}") ?: "{}")
        if (component == null) o.remove(kind) else o.put(kind, component)
        prefs.edit().putString("open_with", o.toString()).apply()
    }

    fun clearOpenWith() {
        prefs.edit().remove("open_with").apply()
    }

    /** File salvati con «Salva come» di cui l'app tiene il permesso (per aprirli dalla notifica), il più recente per primo. */
    fun savedFiles(): List<Uri> {
        val arr = JSONArray(prefs.getString("saved_files", "[]") ?: "[]")
        return (0 until arr.length()).map { Uri.parse(arr.getString(it)) }
    }

    fun setSavedFiles(list: List<Uri>) {
        prefs.edit().putString("saved_files", JSONArray(list.map { it.toString() }).toString()).apply()
    }
}
