package it.zimu96.ess

import android.content.Context
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.net.HttpURLConnection
import java.net.URL

/** Rete fisica attiva. key: "wifi:<ssid>", "eth" oppure null se non riconoscibile. */
data class CurrentNetwork(val key: String?, val label: String)

/** Indirizzo scelto per una condivisione. internal = true se è quello interno. */
data class Resolved(val url: String, val internal: Boolean, val reason: String)

object NetworkSwitch {

    /** Trova la rete fisica (Wi-Fi o Ethernet) anche quando sopra c'è una VPN. */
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
                        if (ita) "Wi-Fi (nome non leggibile, serve il permesso di posizione)"
                        else "Wi-Fi (name not readable, location permission needed)"
                    )
                }
            }
        }
        return CurrentNetwork(
            null,
            if (ita) "Dati mobili o nessuna rete" else "Mobile data or no network"
        )
    }

    @Suppress("DEPRECATION")
    private fun wifiSsid(context: Context, caps: NetworkCapabilities): String? {
        val raw = if (Build.VERSION.SDK_INT >= 31) {
            (caps.transportInfo as? WifiInfo)?.ssid
        } else {
            context.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid
        } ?: return null
        val clean = raw.removeSurrounding("\"")
        return if (clean.isBlank() || clean == "<unknown ssid>") null else clean
    }

    /** Operazione bloccante di rete: chiamarla fuori dal thread principale. */
    fun resolve(context: Context, entry: Entry, ita: Boolean): Resolved {
        val cur = currentNetwork(context, ita)
        if (entry.homeNetwork.isNotBlank() && cur.key != null && cur.key == entry.homeNetwork) {
            return Resolved(
                entry.internalUrl,
                true,
                if (ita) "Sei sulla rete di casa (${cur.label})" else "You are on the home network (${cur.label})"
            )
        }
        // Controllo di raggiungibilità: copre VPN, Tailscale e reti non riconosciute
        if (entry.internalUrl.isNotBlank() && reachable(entry.internalUrl)) {
            return Resolved(
                entry.internalUrl,
                true,
                if (ita) "Indirizzo interno raggiungibile" else "Internal address reachable"
            )
        }
        return Resolved(
            entry.externalUrl,
            false,
            if (ita) "Uso l'indirizzo esterno" else "Using the external address"
        )
    }

    /** Icona del sito: prova /favicon.ico sull'indirizzo esterno, poi su quello interno. */
    fun fetchFavicon(entry: Entry): ImageBitmap? {
        for (base in listOf(entry.externalUrl, entry.internalUrl)) {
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

    /** Qualunque risposta HTTP conta come raggiungibile (anche 401). */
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
        } catch (e: Exception) {
            false
        }
}
