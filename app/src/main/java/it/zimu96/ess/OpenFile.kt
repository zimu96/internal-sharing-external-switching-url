package it.zimu96.ess

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import java.util.Locale

/**
 * Aprire i file scaricati: come l'«Apri con» di Android, ma l'app si ricorda la scelta «Sempre»
 * per ogni tipo di file (zip con un'app, png con un'altra...). Le scelte si cambiano nelle Impostazioni.
 */
object OpenWith {
    const val EXTRA_NAME = "it.zimu96.ess.NOME_FILE"

    /** Tipo di file per ricordare l'app: l'estensione (zip, png...), altrimenti il tipo MIME. */
    fun kind(name: String, mime: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext.isNotEmpty() && ext.length <= 10 && ext.all { it.isLetterOrDigit() }) ext else mime.lowercase(Locale.ROOT)
    }

    fun kindLabel(kind: String): String = if ('/' in kind) kind else kind.uppercase(Locale.ROOT)

    fun viewIntent(uri: Uri, mime: String): Intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

    /** App del telefono che aprono questo file. */
    fun apps(ctx: Context, uri: Uri, mime: String): List<ResolveInfo> {
        val pm = ctx.packageManager
        val i = viewIntent(uri, mime)
        val list = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return list
            .filter { it.activityInfo.packageName != ctx.packageName }
            .distinctBy { it.activityInfo.packageName + "/" + it.activityInfo.name }
            .sortedBy { it.loadLabel(pm).toString().lowercase(Locale.ROOT) }
    }

    fun component(ri: ResolveInfo) = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name)

    /** Nome dell'app salvata (es. "RAR"), o null se non è più installata. */
    fun appLabel(ctx: Context, flat: String): String? {
        val comp = ComponentName.unflattenFromString(flat) ?: return null
        return try {
            val pm = ctx.packageManager
            pm.getActivityInfo(comp, 0).loadLabel(pm).toString()
        } catch (e: Exception) {
            null
        }
    }

    /** true se il file c'è ancora e l'app ha il permesso di leggerlo. */
    fun readable(ctx: Context, uri: Uri): Boolean =
        try {
            ctx.contentResolver.openFileDescriptor(uri, "r")?.close()
            true
        } catch (e: Exception) {
            Log.w("ISESU", "file non leggibile: $e")
            false
        }
}

/** Si apre toccando la notifica «Download completato». */
class OpenFileActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ita = Downloads.italian(this)
        val uri = intent.data
        val mime = intent.type ?: "application/octet-stream"
        val name = intent.getStringExtra(OpenWith.EXTRA_NAME) ?: uri?.lastPathSegment ?: ""
        if (uri == null || !OpenWith.readable(this, uri)) {
            toast(if (ita) "Il file non c'è più (spostato o cancellato)" else "The file is gone (moved or deleted)")
            finish()
            return
        }
        val store = Store(this)
        val kind = OpenWith.kind(name, mime)
        val apps = OpenWith.apps(this, uri, mime)
        // App scelta con «Sempre» per questo tipo di file: si apre subito
        store.openWith()[kind]?.let { ComponentName.unflattenFromString(it) }?.let { saved ->
            if (apps.any { OpenWith.component(it) == saved } && launch(uri, mime, saved)) {
                finish()
                return
            }
            store.setOpenWith(kind, null) // app tolta dal telefono: si richiede
        }
        when (apps.size) {
            0 -> {
                toast(
                    if (ita) "Nessuna app del telefono apre i file ${OpenWith.kindLabel(kind)}"
                    else "No app on the phone opens ${OpenWith.kindLabel(kind)} files"
                )
                finish()
            }
            1 -> {
                if (!launch(uri, mime, OpenWith.component(apps[0]))) toast(if (ita) "File non aperto" else "File not opened")
                finish()
            }
            else -> setContent {
                CompositionLocalProvider(LocalItalian provides ita) {
                    AppTheme(store.theme()) {
                        OpenWithDialog(
                            name = name,
                            kindLabel = OpenWith.kindLabel(kind),
                            apps = apps,
                            onOpen = { ri, always ->
                                val comp = OpenWith.component(ri)
                                if (always) store.setOpenWith(kind, comp.flattenToString())
                                if (!launch(uri, mime, comp)) toast(if (ita) "File non aperto" else "File not opened")
                                finish()
                            },
                            onCancel = { finish() }
                        )
                    }
                }
            }
        }
    }

    private fun toast(text: String) = Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show()

    private fun launch(uri: Uri, mime: String, comp: ComponentName): Boolean =
        try {
            startActivity(OpenWith.viewIntent(uri, mime).setComponent(comp))
            true
        } catch (e: Exception) {
            Log.w("ISESU", "apertura file non riuscita: $e")
            false
        }
}

@Composable
private fun OpenWithDialog(
    name: String,
    kindLabel: String,
    apps: List<ResolveInfo>,
    onOpen: (ResolveInfo, Boolean) -> Unit,
    onCancel: () -> Unit
) {
    val pm = LocalContext.current.packageManager
    var chosen by remember { mutableStateOf<ResolveInfo?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(tr("Apri con", "Open with")) },
        text = {
            Column {
                Text(name, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.size(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(apps) { ri ->
                        val selected = chosen === ri
                        val icon = remember(ri) {
                            try {
                                ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
                            } catch (e: Exception) {
                                null
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                                .clickable { chosen = ri }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (icon != null) Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(40.dp))
                            else Spacer(Modifier.size(40.dp))
                            Spacer(Modifier.size(14.dp))
                            Text(
                                ri.loadLabel(pm).toString(),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            RadioButton(selected = selected, onClick = { chosen = ri })
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    tr(
                        "«Sempre»: i file $kindLabel si apriranno con questa app senza chiedere. Si cambia nelle Impostazioni.",
                        "«Always»: $kindLabel files will open with this app without asking. You can change it in Settings."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(enabled = chosen != null, onClick = { chosen?.let { onOpen(it, true) } }) { Text(tr("Sempre", "Always")) }
        },
        dismissButton = {
            TextButton(enabled = chosen != null, onClick = { chosen?.let { onOpen(it, false) } }) {
                Text(tr("Solo questa volta", "Just once"))
            }
        }
    )
}
