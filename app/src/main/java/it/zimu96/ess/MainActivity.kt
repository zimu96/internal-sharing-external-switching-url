package it.zimu96.ess

import android.Manifest
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {

    // Callback del selettore file della WebView, da completare quando l'utente sceglie i file
    private var pendingFiles: ValueCallback<Array<Uri>>? = null

    private val filePicker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        pendingFiles?.onReceiveValue(uris.toTypedArray())
        pendingFiles = null
    }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        setContent {
            AppRoot(
                store = store,
                onPickFiles = { callback ->
                    pendingFiles?.onReceiveValue(null)
                    pendingFiles = callback
                    filePicker.launch("*/*")
                },
                onRequestLocation = {
                    locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            )
        }
    }
}
