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
    val homeNetwork: String
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class LangMode { SYSTEM, IT, EN }

/** Dove salvare i file scaricati: chiedi ogni volta, sempre in Download, sempre in una cartella scelta. */
enum class DownloadMode { ASK, DOWNLOADS, FOLDER }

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
                homeNetwork = o.optString("home")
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
}
