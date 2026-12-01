package it.zimu96.ess

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {

    // Callback del selettore file della WebView, da completare quando l'utente sceglie i file
    private var pendingFiles: ValueCallback<Array<Uri>>? = null

    // Cosa fare dopo la risposta alle richieste di permesso
    private var pendingLocation: ((Boolean) -> Unit)? = null
    private var pendingNotifications: ((Boolean) -> Unit)? = null

    private val filePicker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        pendingFiles?.onReceiveValue(uris.toTypedArray())
        pendingFiles = null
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
        val store = Store(this)
        setContent {
            AppRoot(
                store = store,
                onPickFiles = { callback ->
                    pendingFiles?.onReceiveValue(null)
                    pendingFiles = callback
                    filePicker.launch("*/*")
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

    override fun onPause() {
        super.onPause()
        // Salva subito i cookie, così i login restano anche se Android chiude l'app
        CookieManager.getInstance().flush()
    }
}
