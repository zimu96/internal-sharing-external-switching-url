package it.zimu96.ess

import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutManagerCompat

/** Un file arrivato dal menu Condividi di Android, pronto da caricare nella pagina. */
data class SharedFile(val uri: Uri, val name: String)

/**
 * Sotto-app: un indirizzo aperto da solo, come un'app vera (scorciatoia sulla Home, Condividi, notifiche).
 * Ogni indirizzo ha la sua scheda nelle app recenti, con il suo nome e la sua icona, senza la barra dell'app.
 */
object SubApp {
    private const val SCHEME = "isesu"
    private const val EXTRA_SHARED = "it.zimu96.ess.CONDIVISI"

    fun uri(id: String): Uri = Uri.parse("$SCHEME://app/$id")

    fun entryId(data: Uri?): String? = data?.takeIf { it.scheme == SCHEME }?.lastPathSegment

    /** Intent che apre la sotto-app (stesso indirizzo = stessa scheda nelle app recenti). */
    fun intent(ctx: Context, id: String): Intent =
        Intent(ctx, SubAppActivity::class.java).setAction(Intent.ACTION_VIEW).setData(uri(id))

    /** Toccando una notifica si apre la sotto-app da cui è arrivata. */
    fun pendingIntent(ctx: Context, id: String): PendingIntent =
        PendingIntent.getActivity(
            ctx,
            id.hashCode(),
            intent(ctx, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    /** Apre la sotto-app passandole i file condivisi (con il permesso di leggerli). */
    fun open(ctx: Context, id: String, files: List<Uri> = emptyList()) {
        val i = intent(ctx, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
        if (files.isNotEmpty()) {
            val clip = ClipData.newRawUri("", files[0])
            files.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            i.clipData = clip
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            i.putExtra(EXTRA_SHARED, true)
        }
        ctx.startActivity(i)
    }

    /** File condivisi arrivati con l'intent della sotto-app. */
    fun sharedFiles(ctx: Context, intent: Intent?): List<SharedFile> {
        if (intent?.getBooleanExtra(EXTRA_SHARED, false) != true) return emptyList()
        val clip = intent.clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it)?.uri }.map { SharedFile(it, displayName(ctx, it)) }
    }

    fun displayName(ctx: Context, uri: Uri): String =
        try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        } ?: uri.lastPathSegment ?: "file"

    /**
     * File del menu Condividi. Solo content:// di altre app: mai file:// (potrebbero puntare ai dati privati di questa app).
     */
    fun streams(ctx: Context, i: Intent): List<Uri> {
        val out = linkedSetOf<Uri>()
        i.clipData?.let { c -> for (k in 0 until c.itemCount) c.getItemAt(k)?.uri?.let { out.add(it) } }
        when (i.action) {
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.let { out.add(it) }
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.let { out.addAll(it) }
        }
        return out.filter { it.scheme == "content" && it.authority?.startsWith(ctx.packageName) != true }
    }
}

/** Una sotto-app: stessa pagina dell'app ma da sola, senza la barra in alto. Vedi [SubApp]. */
class SubAppActivity : MainActivity() {
    override fun subAppId(): String? = SubApp.entryId(intent?.data)
}

/**
 * Voce «Invia a un servizio» del menu Condividi di Android, e destinazione delle sotto-app
 * che compaiono direttamente nel menu Condividi (scorciatoie di condivisione).
 */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ita = Downloads.italian(this)
        SharedCache.cleanup(this)
        val files = SubApp.streams(this, intent)
        val store = Store(this)
        val entries = store.load().ordered(store.defaultId())
        // Nella scelta compaiono solo i servizi lasciati nel menu Condividi (tutti, se sono stati tolti tutti)
        val targets = entries.filter { it.share }.ifEmpty { entries }
        // Sotto-app scelta direttamente nel menu Condividi
        val direct = intent.getStringExtra(ShortcutManagerCompat.EXTRA_SHORTCUT_ID)
            ?.let { Shortcuts.entryIdOf(it) }
            ?.let { id -> entries.firstOrNull { it.id == id } }
        if (files.isEmpty()) {
            // Non è un file vero: un collegamento a un file su internet o del testo. Il file non è sul telefono:
            // si scarica (o si salva il testo) e poi si passa alla sotto-app come un file normale.
            val text = SharedCache.textOf(this, intent)
            if (text == null || entries.isEmpty()) {
                val what = if (text == null) SharedCache.describe(intent) else ""
                Toast.makeText(
                    this,
                    if (entries.isEmpty()) {
                        if (ita) "Nessun servizio: aggiungilo prima nell'app" else "No services: add one in the app first"
                    } else if (ita) {
                        "Qui si possono inviare solo file, collegamenti o testo. Ricevuto: $what"
                    } else {
                        "Only files, links or text can be sent here. Received: $what"
                    },
                    Toast.LENGTH_LONG
                ).show()
                finish()
                return
            }
            val url = SharedCache.firstUrl(text)
            setContent {
                CompositionLocalProvider(LocalItalian provides ita) {
                    AppTheme(store.theme()) {
                        LinkShareDialog(
                            targets = targets,
                            fixed = direct,
                            url = url,
                            text = text,
                            onDone = { e, uri -> send(e, listOf(uri)) },
                            onCancel = { finish() }
                        )
                    }
                }
            }
            return
        }
        when {
            direct != null -> send(direct, files)
            entries.isEmpty() -> {
                Toast.makeText(this, if (ita) "Nessun servizio: aggiungilo prima nell'app" else "No services: add one in the app first", Toast.LENGTH_LONG).show()
                finish()
            }
            targets.size == 1 -> send(targets[0], files)
            else -> setContent {
                CompositionLocalProvider(LocalItalian provides ita) {
                    AppTheme(store.theme()) {
                        ShareDialog(targets, files.size, onPick = { send(it, files) }, onCancel = { finish() })
                    }
                }
            }
        }
    }

    private fun send(e: Entry, files: List<Uri>) {
        try {
            SubApp.open(this, e.id, files)
            Shortcuts.listId(this, e)?.let { ShortcutManagerCompat.reportShortcutUsed(this, it) }
        } catch (x: Exception) {
            Log.w("ISESU", "condivisione non riuscita: $x")
            Toast.makeText(this, if (Downloads.italian(this)) "Non riesco ad aprire ${e.name}" else "Cannot open ${e.name}", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}

@Composable
internal fun ShareDialog(entries: List<Entry>, count: Int, onPick: (Entry) -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(tr("Invia a…", "Send to…")) },
        text = {
            Column {
                Text(
                    if (count == 1) tr("1 file da caricare", "1 file to upload") else tr("$count file da caricare", "$count files to upload"),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.size(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(entries, key = { it.id }) { e ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onPick(e) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EntryIcon(e, 36)
                            Spacer(Modifier.size(14.dp))
                            Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text(tr("Annulla", "Cancel")) } }
    )
}
