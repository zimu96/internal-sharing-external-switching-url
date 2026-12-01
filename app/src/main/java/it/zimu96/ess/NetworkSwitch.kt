package it.zimu96.ess

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.SSLException

/** Rete fisica attiva. key: "wifi:<ssid>", "eth" oppure null se non riconoscibile. */
data class CurrentNetwork(val key: String?, val label: String)

/** Indirizzo scelto per una condivisione. internal = true se è quello interno. */
data class Resolved(val url: String, val internal: Boolean, val reason: String)

object NetworkSwitch {

    fun hasLocationPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Android dice il nome della Wi-Fi solo con la Posizione accesa. */
    fun isLocationOn(context: Context): Boolean =
        context.getSystemService(LocationManager::class.java)?.isLocationEnabled == true

    /** Aggiunge http:// (interno) o https:// (esterno) se l'indirizzo è scritto senza. */
    fun normalizeUrl(raw: String, internal: Boolean): String {
        val s = raw.trim()
        if (s.isEmpty() || s.contains("://")) return s
        return (if (internal) "http://" else "https://") + s
    }

    /** true per gli indirizzi di casa: IP privati, Tailscale, nomi .local/.lan, nomi senza dominio. */
    fun isPrivateHost(rawHost: String): Boolean {
        val h = rawHost.lowercase().trim().removePrefix("[").removeSuffix("]")
        if (h.isEmpty()) return false
        if (h == "localhost") return true
        if (listOf(".local", ".lan", ".home", ".internal", ".home.arpa", ".ts.net").any { h.endsWith(it) }) return true
        if (h.contains(':')) return h.startsWith("fd") || h.startsWith("fc") || h.startsWith("fe80")
        if (!h.contains('.')) return true
        val p = h.split('.')
        if (p.size == 4 && p.all { (it.toIntOrNull() ?: -1) in 0..255 }) {
            val a = p[0].toInt()
            val b = p[1].toInt()
            return a == 10 || a == 127 || (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
                (a == 100 && b in 64..127) || (a == 169 && b == 254)
        }
        return false
    }

    /** Trova la rete fisica (Wi-Fi o Ethernet) anche quando sopra c'è una VPN. */
    @Suppress("DEPRECATION")
    fun currentNetwork(context: Context, ita: Boolean): CurrentNetwork {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        for (net in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(net) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                return CurrentNetwork("eth", if (ita) "Ethernet / cavo" else "Ethernet / cable")
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val ssid = wifiSsid(context, caps)
                return if (ssid != null) {
                    CurrentNetwork("wifi:$ssid", "Wi-Fi: $ssid")
                } else {
                    CurrentNetwork(
                        null,
                        if (ita) "Wi-Fi (nome non leggibile: servono permesso e Posizione accesa)"
                        else "Wi-Fi (name not readable: permission and Location on needed)"
                    )
                }
            }
        }
        return CurrentNetwork(
            null,
            if (ita) "Dati mobili o nessuna rete" else "Mobile data or no network"
        )
    }

    /**
     * Nome della Wi-Fi. Da Android 12 getNetworkCapabilities() nasconde il nome,
     * quindi si prova anche WifiManager, che lo dà con il permesso di posizione.
     */
    @Suppress("DEPRECATION")
    private fun wifiSsid(context: Context, caps: NetworkCapabilities): String? {
        val fromCaps = if (Build.VERSION.SDK_INT >= 31) (caps.transportInfo as? WifiInfo)?.ssid else null
        val fromManager = context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid
        for (raw in listOf(fromCaps, fromManager)) {
            val clean = raw?.removeSurrounding("\"") ?: continue
            if (clean.isNotBlank() && clean != "<unknown ssid>") return clean
        }
        return null
    }

    /**
     * Operazione bloccante di rete: chiamarla fuori dal thread principale.
     * force: null = automatico, true = interno, false = esterno.
     */
    fun resolve(context: Context, entry: Entry, ita: Boolean, force: Boolean? = null): Resolved {
        val internal = normalizeUrl(entry.internalUrl, true)
        val external = normalizeUrl(entry.externalUrl, false)
        val chosen = if (ita) "Scelto da te" else "Chosen by you"
        if (force == true && internal.isNotBlank()) return Resolved(internal, true, chosen)
        if (force == false && external.isNotBlank()) return Resolved(external, false, chosen)

        val cur = currentNetwork(context, ita)
        if (internal.isNotBlank() && entry.homeNetwork.isNotBlank() && cur.key != null && cur.key == entry.homeNetwork) {
            return Resolved(
                internal,
                true,
                if (ita) "Sei sulla rete di casa (${cur.label})" else "You are on the home network (${cur.label})"
            )
        }
        // Controllo di raggiungibilità: copre VPN, Tailscale e reti non riconosciute
        if (internal.isNotBlank() && reachable(internal)) {
            return Resolved(
                internal,
                true,
                if (ita) "Indirizzo interno raggiungibile" else "Internal address reachable"
            )
        }
        return Resolved(
            external,
            false,
            if (ita) "Uso l'indirizzo esterno" else "Using the external address"
        )
    }

    /** Icona del sito: prova /favicon.ico sull'indirizzo esterno, poi su quello interno. */
    fun fetchFavicon(entry: Entry): ImageBitmap? {
        for (base in listOf(normalizeUrl(entry.externalUrl, false), normalizeUrl(entry.internalUrl, true))) {
            if (base.isBlank()) continue
            try {
                val u = URL(base)
                val port = if (u.port != -1) ":${u.port}" else ""
                val icon = URL("${u.protocol}://${u.host}$port/favicon.ico")
                val conn = icon.openConnection() as HttpURLConnection
                conn.connectTimeout = 2000
                conn.readTimeout = 2000
                val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                conn.disconnect()
                if (bmp != null) return bmp.asImageBitmap()
            } catch (e: Exception) {
                // provo la prossima origine
            }
        }
        return null
    }

    /**
     * Qualunque risposta HTTP conta come raggiungibile (anche 401 o un redirect).
     * Anche un certificato HTTPS fatto in casa conta: il server c'è, la WebView chiederà se fidarsi.
     */
    private fun reachable(url: String): Boolean =
        try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 1500
            conn.readTimeout = 1500
            conn.requestMethod = "HEAD"
            conn.instanceFollowRedirects = false
            val code = conn.responseCode
            conn.disconnect()
            code in 100..599
        } catch (e: SSLException) {
            true
        } catch (e: Exception) {
            false
        }
}
