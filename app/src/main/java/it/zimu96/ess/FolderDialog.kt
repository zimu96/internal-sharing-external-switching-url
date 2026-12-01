package it.zimu96.ess

import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.io.File

/**
 * Scelta della cartella da caricare, dentro l'app.
 * Con "Accesso a tutti i file" si sfogliano memoria e scheda SD senza il «Consenti» di Android;
 * altrimenti si riusano le cartelle già consentite oppure si apre la scelta di Android.
 */
@Composable
fun FolderUploadDialog(
    allFiles: Boolean,
    remembered: List<Uri>,
    onDir: (File) -> Unit,
    onTree: (Uri) -> Unit,
    onForget: (Uri) -> Unit,
    onAndroidPicker: () -> Unit,
    onCancel: () -> Unit
) {
    if (allFiles) BrowseDialog(onDir, onAndroidPicker, onCancel) else RememberedDialog(remembered, onTree, onForget, onAndroidPicker, onCancel)
}

@Composable
private fun BrowseDialog(onDir: (File) -> Unit, onAndroidPicker: () -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    val roots = remember { FolderUpload.storageRoots(ctx) }
    var dir by remember { mutableStateOf<File?>(null) }
    val subdirs = remember(dir) { dir?.let { FolderUpload.subfolders(it) } ?: emptyList() }

    // Una cartella più su; dalla radice si torna all'elenco memoria / scheda SD
    fun up(d: File): File? = if (roots.any { it.second.path == d.path }) null else d.parentFile

    AlertDialog(
        // Il tasto indietro sale di una cartella; dall'elenco iniziale chiude
        onDismissRequest = { val d = dir; if (d == null) onCancel() else dir = up(d) },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(tr("Carica una cartella", "Upload a folder")) },
        text = {
            Column {
                Text(
                    dir?.let { FolderUpload.label(it, roots) } ?: tr("Scegli dove cercare", "Choose where to look"),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.size(8.dp))
                HorizontalDivider()
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    val d = dir
                    if (d == null) {
                        items(roots) { root -> FolderRow(root.first, Icons.AutoMirrored.Filled.KeyboardArrowRight) { dir = root.second } }
                    } else {
                        item { FolderRow(tr("Indietro", "Up"), Icons.AutoMirrored.Filled.ArrowBack, iconFirst = true) { dir = up(d) } }
                        items(subdirs) { f -> FolderRow(f.name, Icons.AutoMirrored.Filled.KeyboardArrowRight) { dir = f } }
                        if (subdirs.isEmpty()) {
                            item {
                                Text(
                                    tr("Nessuna sottocartella", "No subfolders"),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider()
                TextButton(onClick = onAndroidPicker) { Text(tr("Usa la scelta di Android", "Use Android's picker")) }
            }
        },
        confirmButton = {
            TextButton(enabled = dir != null, onClick = { dir?.let(onDir) }) { Text(tr("Carica questa cartella", "Upload this folder")) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(tr("Annulla", "Cancel")) } }
    )
}

@Composable
private fun RememberedDialog(
    remembered: List<Uri>,
    onTree: (Uri) -> Unit,
    onForget: (Uri) -> Unit,
    onAndroidPicker: () -> Unit,
    onCancel: () -> Unit
) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(tr("Carica una cartella", "Upload a folder")) },
        text = {
            Column {
                if (remembered.isNotEmpty()) {
                    Text(tr("Cartelle già consentite", "Folders already allowed"), style = MaterialTheme.typography.labelLarge)
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(remembered) { u ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onTree(u) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(FolderUpload.treeLabel(ctx, u), modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                                IconButton(onClick = { onForget(u) }) {
                                    Icon(Icons.Default.Close, contentDescription = tr("Togli dall'elenco", "Remove from list"))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                }
                Text(
                    tr(
                        "Per non dover mai premere «Consenti»: Impostazioni → Autorizzazioni → Accesso a tutti i file.",
                        "To never have to press «Allow»: Settings → Permissions → All files access."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onAndroidPicker) { Text(tr("Scegli un'altra cartella", "Choose another folder")) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(tr("Annulla", "Cancel")) } }
    )
}

@Composable
private fun FolderRow(text: String, icon: ImageVector, iconFirst: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconFirst) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.size(12.dp))
        }
        Text(text, modifier = Modifier.weight(1f))
        if (!iconFirst) Icon(icon, contentDescription = null)
    }
}
