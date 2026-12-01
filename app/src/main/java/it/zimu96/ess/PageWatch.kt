package it.zimu96.ess

/**
 * Cosa sta facendo la pagina: se sta caricando file (allora al cambio di rete l'app non la ricarica da sola)
 * e qual è il colore del sito (per la striscia sotto l'orologio nelle sotto-app).
 */
object PageWatch {
    /** Conta i caricamenti in corso (XMLHttpRequest e fetch con dentro file o dati). */
    const val SCRIPT = """
(function () {
  if (window.__isesuUp !== undefined) return;
  window.__isesuUp = 0;
  window.__isesuUpLast = 0;
  function heavy(b) {
    try {
      return !!b && ((typeof Blob !== 'undefined' && b instanceof Blob) ||
        (typeof FormData !== 'undefined' && b instanceof FormData) ||
        (typeof ArrayBuffer !== 'undefined' && (b instanceof ArrayBuffer || ArrayBuffer.isView(b))));
    } catch (e) { return false; }
  }
  function start() { window.__isesuUp++; window.__isesuUpLast = Date.now(); }
  function stop() { window.__isesuUp = Math.max(0, window.__isesuUp - 1); window.__isesuUpLast = Date.now(); }
  try {
    var send = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function (b) {
      if (heavy(b)) {
        var ended = false;
        start();
        this.addEventListener('loadend', function () { if (!ended) { ended = true; stop(); } });
      }
      return send.apply(this, arguments);
    };
  } catch (e) {}
  try {
    var f = window.fetch;
    if (f) window.fetch = function (input, init) {
      if (!(init && heavy(init.body))) return f.apply(this, arguments);
      start();
      var p = f.apply(this, arguments);
      p.then(stop, stop);
      return p;
    };
  } catch (e) {}
})();
"""

    /** true se c'è un caricamento in corso o appena finito (tra un pezzo e l'altro dei file grandi). */
    const val BUSY_JS =
        "(function(){try{return (window.__isesuUp||0)>0||(Date.now()-(window.__isesuUpLast||0))<6000}catch(e){return false}})()"

    /** Colore del sito: meta theme-color, altrimenti lo sfondo della pagina. */
    const val COLOR_JS =
        "(function(){try{var m=document.querySelector('meta[name=\"theme-color\"]');if(m&&m.content)return m.content;" +
            "var b=getComputedStyle(document.body).backgroundColor;if(b&&b!=='rgba(0, 0, 0, 0)'&&b!=='transparent')return b;" +
            "return getComputedStyle(document.documentElement).backgroundColor||''}catch(e){return ''}})()"

    /** Colore CSS (#abc, #aabbcc, rgb(), rgba(), nomi) in colore Android; null se trasparente o non valido. */
    fun parseColor(css: String): Int? {
        val t = css.trim().lowercase()
        if (t.isEmpty() || t == "transparent") return null
        Regex("rgba?\\(\\s*(\\d+)[,\\s]+(\\d+)[,\\s]+(\\d+)(?:[,\\s/]+([\\d.]+%?))?\\s*\\)").find(t)?.let { m ->
            val alpha = m.groupValues[4].let { a ->
                when {
                    a.isEmpty() -> 1f
                    a.endsWith("%") -> (a.dropLast(1).toFloatOrNull() ?: 100f) / 100f
                    else -> a.toFloatOrNull() ?: 1f
                }
            }
            if (alpha < 0.5f) return null
            val (r, g, b) = (1..3).map { (m.groupValues[it].toIntOrNull() ?: 0).coerceIn(0, 255) }
            return android.graphics.Color.rgb(r, g, b)
        }
        val hex = if (Regex("^#[0-9a-f]{3}$").matches(t)) "#" + t.drop(1).map { "$it$it" }.joinToString("") else t
        return try {
            android.graphics.Color.parseColor(hex) or (0xFF shl 24)
        } catch (e: Exception) {
            null
        }
    }
}
