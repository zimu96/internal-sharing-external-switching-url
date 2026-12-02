package it.zimu96.ess

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Una versione più nuova trovata su GitHub. */
data class UpdateInfo(val version: String, val apkUrl: String, val size: Long)

/**
 * Aggiornamento dell'app dalle Releases di GitHub.
 * L'indirizzo del progetto è FISSO (REPO): non si cambia da nessuna impostazione.
 * Il file scaricato è l'APK firmato con la chiave fissa del progetto: Android lo installa sopra
 * quello vecchio solo se la firma è la stessa, quindi un file di altri non si installa.
 */
object Updater {
    /** Indirizzo fisso del progetto su GitHub. */
    const val REPO = "zimu96/internal-sharing-external-switching-url"
    const val REPO_URL = "https://github.com/$REPO"
    private const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"

    /** "v1.0.21" o "1.0.21" -> [1, 0, 21]. Un pezzo non numerico vale 0. */
    private fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    private fun isNewer(remote: String, local: String): Boolean {
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Cerca l'ultima versione. null = nessuna più nuova di quella installata. Errore di rete = eccezione. */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        val conn = URL(API_LATEST).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "ISESURL-app")
            if (conn.responseCode != 200) throw java.io.IOException("HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            val assets = json.optJSONArray("assets") ?: return@withContext null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                    return@withContext if (isNewer(tag, BuildConfig.VERSION_NAME)) {
                        UpdateInfo(tag.removePrefix("v"), a.getString("browser_download_url"), a.optLong("size"))
                    } else {
                        null
                    }
                }
            }
            null
        } finally {
            conn.disconnect()
        }
    }

    /** Scarica l'APK nella cache dell'app. onProgress = percentuale 0..100 (o -1 se la dimensione non è nota). */
    suspend fun download(ctx: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "ISESURL-${info.version}.apk")
        var url = URL(info.apkUrl)
        var hops = 0
        while (true) {
            val conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "ISESURL-app")
            val code = conn.responseCode
            if (code in 300..399 && hops < 6) {
                val loc = conn.getHeaderField("Location") ?: throw java.io.IOException("HTTP $code")
                conn.disconnect()
                url = URL(url, loc)
                hops++
                continue
            }
            if (code != 200) throw java.io.IOException("HTTP $code")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            var done = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        onProgress(if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else -1)
                    }
                }
            }
            conn.disconnect()
            break
        }
        out
    }

    /** Android deve aver permesso a questa app di installare app (opzione «Installa app sconosciute»). */
    fun canInstall(ctx: Context): Boolean = ctx.packageManager.canRequestPackageInstalls()

    /** Apre la schermata di Android dove si dà il permesso di installare gli aggiornamenti. */
    fun openInstallPermission(ctx: Context) {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(ctx, "Android: Impostazioni → App → ISESURL → Installa app sconosciute", Toast.LENGTH_LONG).show()
        }
    }

    /** Passa l'APK al programma di installazione di Android: compare la conferma «Aggiornare l'app?». */
    fun install(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("ISESURL.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(ctx, UpdateReceiver::class.java).setPackage(ctx.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
        }
    }
}

/** Riceve l'esito dell'installazione: se serve la conferma dell'utente la mostra, se fallisce lo dice. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { context.startActivity(it) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // l'app si riavvia da sola con la versione nuova
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
                Toast.makeText(context, "Aggiornamento non riuscito / Update failed. $msg".trim(), Toast.LENGTH_LONG).show()
            }
        }
    }
}

/** Voce delle Impostazioni: controlla se c'è una versione nuova su GitHub, la scarica e la installa. */
@Composable
fun UpdateSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<UpdateInfo?>(null) }
    var progress by remember { mutableStateOf(-1) }
    var downloading by remember { mutableStateOf(false) }
    // Testi nella lingua scelta nell'app (dentro i pulsanti non si può chiamare tr)
    val sNone = tr("Hai già l'ultima versione.", "You already have the latest version.")
    val sError = tr("Non riesco a contattare GitHub. Riprova più tardi.", "Cannot reach GitHub. Try again later.")
    val sPerm = tr(
        "Prima Android deve permettere a questa app di installare aggiornamenti: attiva «Consenti da questa fonte», torna indietro e riprova.",
        "Android must first allow this app to install updates: turn on “Allow from this source”, go back and try again."
    )
    val sInstalling = tr(
        "Scaricato. Conferma l'installazione nella finestra di Android.",
        "Downloaded. Confirm the installation in the Android dialog."
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(tr("Aggiornamento dell'app", "App update"), style = MaterialTheme.typography.titleMedium)
        Text(
            tr(
                "Versione installata: ${BuildConfig.VERSION_NAME}. L'app cerca le versioni nuove nelle Releases di GitHub (${Updater.REPO_URL}), le scarica e le installa sopra quella che hai, senza perdere indirizzi e impostazioni.",
                "Installed version: ${BuildConfig.VERSION_NAME}. The app looks for new versions in the GitHub Releases (${Updater.REPO_URL}), downloads them and installs them over the current one, keeping addresses and settings."
            ),
            style = MaterialTheme.typography.bodySmall
        )

        OutlinedButton(
            onClick = {
                busy = true
                status = null
                found = null
                scope.launch {
                    try {
                        val info = Updater.check()
                        found = info
                        status = if (info == null) sNone else null
                    } catch (e: Exception) {
                        status = sError
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && !downloading,
            modifier = Modifier.fillMaxWidth()
        ) { Text(tr("Controlla se c'è una versione nuova", "Check for a new version")) }

        val info = found
        if (info != null) {
            Text(
                tr("Disponibile la versione ${info.version}.", "Version ${info.version} is available."),
                style = MaterialTheme.typography.bodyMedium
            )
            Button(
                onClick = {
                    if (!Updater.canInstall(ctx)) {
                        status = sPerm
                        Updater.openInstallPermission(ctx)
                    } else {
                        downloading = true
                        progress = -1
                        status = null
                        scope.launch {
                            try {
                                val apk = Updater.download(ctx, info) { p -> progress = p }
                                status = sInstalling
                                withContext(Dispatchers.IO) { Updater.install(ctx, apk) }
                            } catch (e: Exception) {
                                status = sError
                            } finally {
                                downloading = false
                            }
                        }
                    }
                },
                enabled = !downloading,
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("Scarica e installa", "Download and install")) }
            if (downloading) {
                if (progress in 0..100) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
    }
}
