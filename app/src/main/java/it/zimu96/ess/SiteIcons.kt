package it.zimu96.ess

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Icona di ogni indirizzo, sempre la stessa dentro l'app, nel menu e nelle scorciatoie sulla schermata Home.
 * Si scarica una volta (prima dall'indirizzo interno, poi da quello esterno) e si tiene salvata;
 * si riscarica solo se cambiano gli indirizzi. Prende l'icona più grande che il sito offre.
 */
object SiteIcons {
    private val memory = ConcurrentHashMap<String, Bitmap>()

    private fun dir(ctx: Context) = File(ctx.filesDir, "icone").apply { mkdirs() }

    private fun key(e: Entry) = e.id + "-" + Integer.toHexString((e.internalUrl.trim() + "|" + e.externalUrl.trim()).hashCode())

    /** Icona dell'indirizzo, o null se il sito non ne ha. Da usare fuori dal thread principale. */
    fun get(ctx: Context, e: Entry): Bitmap? {
        val k = key(e)
        memory[k]?.let { return it }
        val file = File(dir(ctx), "$k.png")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.path)?.let {
                memory[k] = it
                return it
            }
        }
        val bmp = fetch(e) ?: return null
        try {
            forgetFiles(ctx, e)
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (x: Exception) {
            // resta solo in memoria
        }
        memory[k] = bmp
        return bmp
    }

    /** Solo l'icona già salvata, senza scaricarla: per le notifiche, che non devono aspettare la rete. */
    fun cached(ctx: Context, e: Entry): Bitmap? {
        val k = key(e)
        memory[k]?.let { return it }
        val file = File(dir(ctx), "$k.png")
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.path)?.also { memory[k] = it }
    }

    /**
     * L'icona dell'indirizzo su un quadrato bianco con gli angoli arrotondati (o la lettera nel cerchio):
     * per le notifiche e per la scheda nelle app recenti.
     */
    fun badge(ctx: Context, e: Entry, size: Int = 192, download: Boolean = false): Bitmap {
        val site = try {
            if (download) get(ctx, e) else cached(ctx, e)
        } catch (x: Exception) {
            null
        }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val radius = size * 0.22f
        c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val inner = (size * 0.68f).toInt()
        val start = (size - inner) / 2
        val src = site ?: letter(e, inner)
        c.drawBitmap(src, null, Rect(start, start, start + inner, start + inner), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** Indirizzo eliminato: via anche la sua icona. */
    fun forget(ctx: Context, e: Entry) {
        memory.keys.filter { it.startsWith(e.id + "-") }.forEach { memory.remove(it) }
        forgetFiles(ctx, e)
    }

    private fun forgetFiles(ctx: Context, e: Entry) {
        dir(ctx).listFiles()?.filter { it.name.startsWith(e.id + "-") }?.forEach { it.delete() }
    }

    /** Quando il sito non ha un'icona: la prima lettera del nome in un cerchio, come nell'elenco dell'app. */
    fun letter(e: Entry, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.5f
            textAlign = Paint.Align.CENTER
        }
        val text = e.name.take(1).uppercase().ifBlank { "?" }
        c.drawText(text, size / 2f, size / 2f - (p.descent() + p.ascent()) / 2, p)
        return out
    }

    private fun fetch(e: Entry): Bitmap? {
        val bases = listOf(NetworkSwitch.normalizeUrl(e.internalUrl, true), NetworkSwitch.normalizeUrl(e.externalUrl, false))
        for (base in bases) {
            if (base.isBlank()) continue
            val page = try {
                URL(base)
            } catch (x: Exception) {
                continue
            }
            val candidates = pageIcons(page) + listOf(URL(page, "/apple-touch-icon.png"), URL(page, "/favicon.ico"))
            var best: Bitmap? = null
            for (u in candidates.distinctBy { it.toString() }) {
                val b = download(u, page.host) ?: continue
                if (best == null || b.width > best.width) best = b
                if (best.width >= 180) break
            }
            if (best != null) return best
        }
        return null
    }

    /** Apre l'indirizzo; null se risponde un altro sito (es. la pagina di accesso di Cloudflare). */
    private fun open(u: URL, host: String): HttpURLConnection? {
        return try {
            val conn = u.openConnection() as HttpURLConnection
            conn.connectTimeout = 3000
            conn.readTimeout = 3000
            conn.instanceFollowRedirects = true
            if (conn.responseCode !in 200..299 || !conn.url.host.equals(host, ignoreCase = true)) {
                conn.disconnect()
                null
            } else {
                conn
            }
        } catch (x: Exception) {
            null
        }
    }

    private fun download(u: URL, host: String): Bitmap? {
        if (u.path.lowercase().endsWith(".svg")) return null
        val conn = open(u, host) ?: return null
        return try {
            conn.inputStream.use { BitmapFactory.decodeStream(it) }?.takeIf { it.width >= 16 }
        } catch (x: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun readText(u: URL, host: String, max: Int): Pair<URL, String>? {
        val conn = open(u, host) ?: return null
        return try {
            val bytes = conn.inputStream.use { input ->
                val buf = ByteArray(max)
                var n = 0
                while (n < max) {
                    val r = input.read(buf, n, max - n)
                    if (r < 0) break
                    n += r
                }
                buf.copyOf(n)
            }
            conn.url to String(bytes, Charsets.UTF_8)
        } catch (x: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /** Icone indicate dalla pagina (link rel=icon / apple-touch-icon / manifest), dalla più grande. */
    private fun pageIcons(page: URL): List<URL> {
        val (finalUrl, html) = readText(page, page.host, 256 * 1024) ?: return emptyList()
        val found = mutableListOf<Pair<URL, Int>>()
        val linkTag = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
        fun attr(tag: String, name: String): String? =
            Regex("\\b$name\\s*=\\s*([\"'])(.*?)\\1", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(2)
        fun sizeOf(sizes: String?): Int =
            sizes?.split(' ')?.mapNotNull { it.lowercase().substringBefore('x').toIntOrNull() }?.maxOrNull() ?: 0
        for (m in linkTag.findAll(html)) {
            val tag = m.value
            val rel = attr(tag, "rel")?.lowercase() ?: continue
            val href = attr(tag, "href") ?: continue
            val url = try {
                URL(finalUrl, href.replace("&amp;", "&"))
            } catch (x: Exception) {
                continue
            }
            when {
                rel.contains("manifest") -> found += manifestIcons(url, page.host)
                rel.contains("apple-touch-icon") -> found += url to sizeOf(attr(tag, "sizes")).coerceAtLeast(180)
                rel.split(' ').contains("icon") -> found += url to sizeOf(attr(tag, "sizes"))
            }
        }
        return found.sortedByDescending { it.second }.map { it.first }
    }

    private fun manifestIcons(url: URL, host: String): List<Pair<URL, Int>> {
        val (finalUrl, text) = readText(url, host, 128 * 1024) ?: return emptyList()
        return try {
            val icons = JSONObject(text).optJSONArray("icons") ?: return emptyList()
            (0 until icons.length()).mapNotNull { i ->
                val o = icons.optJSONObject(i) ?: return@mapNotNull null
                val src = o.optString("src").ifBlank { return@mapNotNull null }
                val size = o.optString("sizes").split(' ').mapNotNull { it.lowercase().substringBefore('x').toIntOrNull() }.maxOrNull() ?: 0
                URL(finalUrl, src) to size
            }
        } catch (x: Exception) {
            emptyList()
        }
    }
}
