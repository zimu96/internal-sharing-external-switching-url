package it.zimu96.ess

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * Scorciatoie degli indirizzi (aprono la sotto-app a schermo pieno, con la sua scheda nelle app recenti):
 * - sulla schermata Home del telefono (menu ⋮ → "Aggiungi alla schermata Home");
 * - tenendo premuta l'icona dell'app compaiono i primi indirizzi dell'elenco;
 * - nel menu Condividi di Android compaiono le sotto-app, per caricarci file.
 */
object Shortcuts {
    const val EXTRA_ENTRY = "it.zimu96.ess.ENTRY"

    /** Categoria delle sotto-app nel menu Condividi (vedi res/xml/shortcuts.xml). */
    private const val SHARE_CATEGORY = "it.zimu96.ess.category.SERVIZIO"

    private val main = Handler(Looper.getMainLooper())

    private fun pinId(e: Entry) = "pin-" + e.id
    fun listId(e: Entry) = "list-" + e.id

    /** Indirizzo di una scorciatoia (anche quelle scelte nel menu Condividi). */
    fun entryIdOf(shortcutId: String): String? = when {
        shortcutId.startsWith("list-") -> shortcutId.removePrefix("list-")
        shortcutId.startsWith("pin-") -> shortcutId.removePrefix("pin-")
        else -> null
    }

    private fun intent(ctx: Context, e: Entry): Intent = SubApp.intent(ctx, e.id)

    /**
     * La stessa icona che l'indirizzo ha dentro l'app (o la lettera nel cerchio, se il sito non ha icona),
     * su sfondo bianco nella forma del launcher. Da usare fuori dal thread principale.
     */
    private fun icon(ctx: Context, e: Entry): IconCompat {
        val site = try {
            SiteIcons.get(ctx, e)
        } catch (x: Exception) {
            null
        }
        // Icona adattiva: 108 unità, il disegno sta nelle 72 centrali, così il launcher non la taglia
        val size = 432
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val inner = if (site != null) 200 else 240
        val start = (size - inner) / 2
        val src = site ?: SiteIcons.letter(e, inner)
        canvas.drawBitmap(src, null, Rect(start, start, start + inner, start + inner), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return IconCompat.createWithAdaptiveBitmap(out)
    }

    private fun info(ctx: Context, id: String, e: Entry, icon: IconCompat, rank: Int = 0, share: Boolean = false): ShortcutInfoCompat =
        ShortcutInfoCompat.Builder(ctx, id)
            .setShortLabel(e.name.ifBlank { "?" })
            .setLongLabel(e.name.ifBlank { "?" })
            .setIcon(icon)
            .setIntent(intent(ctx, e))
            .setRank(rank)
            .apply {
                if (share) {
                    setCategories(setOf(SHARE_CATEGORY))
                    setLongLived(true)
                }
            }
            .build()

    /** Chiede al launcher di mettere l'indirizzo sulla schermata Home (il launcher mostra la sua conferma). */
    fun pin(ctx: Context, e: Entry) {
        val app = ctx.applicationContext
        val ita = Downloads.italian(app)
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(app)) {
            Toast.makeText(app, if (ita) "Il launcher del telefono non permette di aggiungere scorciatoie" else "The phone's launcher does not allow adding shortcuts", Toast.LENGTH_LONG).show()
            return
        }
        Thread {
            val ic = icon(app, e)
            main.post {
                try {
                    ShortcutManagerCompat.requestPinShortcut(app, info(app, pinId(e), e, ic), null)
                } catch (x: Exception) {
                    Log.w("ISESU", "scorciatoia non creata: $x")
                    Toast.makeText(app, if (ita) "Scorciatoia non creata" else "Shortcut not created", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    /** Aggiorna nome e icona della scorciatoia sulla schermata Home, se c'è (es. dopo una modifica). */
    fun updatePinned(ctx: Context, e: Entry) {
        val app = ctx.applicationContext
        val pinned = try {
            ShortcutManagerCompat.getShortcuts(app, ShortcutManagerCompat.FLAG_MATCH_PINNED).any { it.id == pinId(e) }
        } catch (x: Exception) {
            false
        }
        if (!pinned) return
        Thread {
            val ic = icon(app, e)
            try {
                ShortcutManagerCompat.updateShortcuts(app, listOf(info(app, pinId(e), e, ic)))
            } catch (x: Exception) {
                Log.w("ISESU", "scorciatoia non aggiornata: $x")
            }
        }.start()
    }

    /** Indirizzo eliminato: la scorciatoia sulla Home resta ma non si apre più. */
    fun removed(ctx: Context, e: Entry) {
        val app = ctx.applicationContext
        try {
            ShortcutManagerCompat.disableShortcuts(
                app, listOf(pinId(e)),
                if (Downloads.italian(app)) "Indirizzo eliminato dall'app" else "Address removed from the app"
            )
        } catch (x: Exception) {
            // nessuna scorciatoia
        }
    }

    /**
     * Indirizzi che compaiono tenendo premuta l'icona dell'app e nel menu Condividi (entries già in ordine).
     * Aggiorna anche le scorciatoie già sulla schermata Home (nome, icona, apertura come sotto-app).
     */
    fun refreshList(ctx: Context, entries: List<Entry>) {
        val app = ctx.applicationContext
        Thread {
            try {
                val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(app).coerceIn(1, 10)
                // Nell'ordine dell'app (prima quello che si apre all'avvio); nel menu Condividi solo quelli scelti
                // Il launcher mette il rank 0 vicino all'icona: con «primo in alto» (icona in basso) si inverte
                val shown = entries.take(max)
                val topFirst = Store(app).iconMenuTopFirst()
                val list = shown.mapIndexed { i, e ->
                    info(app, listId(e), e, icon(app, e), if (topFirst) shown.size - 1 - i else i, share = e.share)
                }
                ShortcutManagerCompat.setDynamicShortcuts(app, list)
            } catch (x: Exception) {
                Log.w("ISESU", "scorciatoie dell'icona non aggiornate: $x")
            }
            try {
                val pinned = ShortcutManagerCompat.getShortcuts(app, ShortcutManagerCompat.FLAG_MATCH_PINNED).map { it.id }.toSet()
                val update = entries.filter { pinId(it) in pinned }.map { info(app, pinId(it), it, icon(app, it)) }
                if (update.isNotEmpty()) ShortcutManagerCompat.updateShortcuts(app, update)
            } catch (x: Exception) {
                Log.w("ISESU", "scorciatoie sulla Home non aggiornate: $x")
            }
        }.start()
    }
}
