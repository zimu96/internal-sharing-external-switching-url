package it.zimu96.ess

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse

/**
 * Visualizzatore PDF per le pagine dei servizi (es. FileBrowser).
 * Il WebView di Android non sa mostrare i PDF: la pagina vede un «il browser non supporta l'anteprima».
 * Qui si mette PDF.js (Apache 2.0, dentro l'app, in assets/pdfjs): uno script, iniettato in ogni pagina,
 * trova i PDF incorporati (<object>, <embed>, <iframe>) e li sostituisce con un visualizzatore a pagine.
 * I file della libreria vengono serviti dall'app con un percorso finto sullo stesso sito
 * (/__isesurl/pdfjs/...): così il PDF si scarica con lo stesso login della pagina, senza problemi di CORS.
 */
object PdfView {
    private const val PREFIX = "/__isesurl/pdfjs/"
    private val FILES = setOf("pdf.min.mjs", "pdf.worker.min.mjs")

    /** Serve i file di PDF.js dagli assets. null = non è una richiesta nostra (la pagina prosegue normale). */
    fun intercept(ctx: Context, request: WebResourceRequest): WebResourceResponse? {
        val path = request.url.path ?: return null
        if (!path.startsWith(PREFIX) || !request.method.equals("GET", ignoreCase = true)) return null
        val name = path.removePrefix(PREFIX)
        if (name !in FILES) return null
        return try {
            WebResourceResponse(
                "text/javascript", "utf-8", 200, "OK",
                mapOf("Cache-Control" to "max-age=86400", "Access-Control-Allow-Origin" to "*"),
                ctx.assets.open("pdfjs/$name")
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Script iniettato a inizio pagina (anche nei frame). Niente caratteri dollaro: è una stringa Kotlin. */
    const val SCRIPT = """
(function () {
  if (window.__isesuPdf) return;
  window.__isesuPdf = true;
  var BASE = '/__isesurl/pdfjs/';
  var libP = null;
  var IT = (navigator.language || '').toLowerCase().indexOf('it') === 0;
  function tx(it, en) { return IT ? it : en; }

  function lib() {
    if (!libP) {
      libP = import(location.origin + BASE + 'pdf.min.mjs').then(function (m) {
        m.GlobalWorkerOptions.workerSrc = location.origin + BASE + 'pdf.worker.min.mjs';
        return m;
      });
    }
    return libP;
  }

  function srcOf(el) { return el.getAttribute('data') || el.getAttribute('src') || ''; }

  function isPdf(el) {
    var u = srcOf(el);
    if (!u || el.getAttribute('data-isesu-pdf')) return false;
    var t = (el.getAttribute('type') || '').toLowerCase();
    if (t.indexOf('pdf') >= 0) return true;
    var dec = u;
    try { dec = decodeURIComponent(u); } catch (e) {}
    return /\.pdf([?#&]|${'$'})/i.test(dec) || /[?&](path|file|name)=[^&]*\.pdf(&|${'$'})/i.test(dec);
  }

  // PDF montati: se la pagina toglie l'elemento originale (cambio file), togliamo anche il nostro visualizzatore
  var mounts = [];
  function cleanup() {
    mounts = mounts.filter(function (m) {
      if (document.contains(m.el)) return true;
      if (m.box.parentNode) m.box.parentNode.removeChild(m.box);
      return false;
    });
  }

  // forced = indirizzo del file già noto (caso «anteprima non disponibile» di FileBrowser sul telefono)
  function mount(el, forced) {
    el.setAttribute('data-isesu-pdf', '1');
    var url;
    try { url = new URL(forced || srcOf(el), location.href).href; } catch (e) { return; }
    var box = document.createElement('div');
    box.setAttribute('data-isesu-pdf', '1');
    box.style.cssText = 'position:relative;width:100%;height:' + (el.clientHeight > 200 ? el.clientHeight + 'px' : '100%') +
      ';min-height:70vh;overflow:auto;background:#3a3d40;-webkit-overflow-scrolling:touch;box-sizing:border-box;';
    var bar = document.createElement('div');
    bar.style.cssText = 'position:sticky;top:0;z-index:5;display:flex;gap:8px;align-items:center;justify-content:center;' +
      'padding:6px;background:#202225;color:#fff;font:14px sans-serif;';
    function btn(txt) {
      var b = document.createElement('button');
      b.textContent = txt;
      b.style.cssText = 'min-width:44px;height:36px;border:0;border-radius:6px;background:#4a4d52;color:#fff;font-size:18px;';
      return b;
    }
    var minus = btn('−'), plus = btn('+'), info = document.createElement('span');
    info.textContent = tx('Carico il PDF...', 'Loading PDF...');
    bar.appendChild(minus); bar.appendChild(info); bar.appendChild(plus);
    var pagesBox = document.createElement('div');
    pagesBox.style.cssText = 'display:flex;flex-direction:column;align-items:center;gap:8px;padding:8px 0;';
    box.appendChild(bar); box.appendChild(pagesBox);
    // Non si toglie l'elemento della pagina (la pagina lo gestisce lei e potrebbe andare in errore): lo si nasconde
    // e il visualizzatore gli si mette accanto.
    if (!el.parentNode) return;
    el.style.display = 'none';
    el.parentNode.insertBefore(box, el.nextSibling);
    mounts.push({ el: el, box: box });

    var zoom = 1, doc = null, items = [], io = null;

    function fail() {
      pagesBox.innerHTML = '';
      info.textContent = '';
      var a = document.createElement('a');
      a.href = url;
      a.textContent = tx('Non riesco a mostrare il PDF. Tocca qui per scaricarlo e aprirlo con un’altra app.',
                         'Cannot show the PDF. Tap here to download it and open it with another app.');
      a.style.cssText = 'color:#8ab4f8;padding:16px;text-align:center;';
      pagesBox.appendChild(a);
    }

    function renderPage(it) {
      if (it.done || it.busy) return;
      it.busy = true;
      var token = it.token;
      doc.getPage(it.n).then(function (page) {
        var vp = page.getViewport({ scale: it.scale * Math.min(window.devicePixelRatio || 1, 2) });
        var c = it.canvas;
        c.width = Math.floor(vp.width); c.height = Math.floor(vp.height);
        return page.render({ canvasContext: c.getContext('2d'), viewport: vp }).promise;
      }).then(function () {
        it.busy = false;
        if (token === it.token) it.done = true;
      }).catch(function () {
        // zoom ripetuti in fretta: riprova poche volte, senza ciclare all'infinito
        it.busy = false;
        if ((it.tries = (it.tries || 0) + 1) <= 3) setTimeout(function () { renderPage(it); }, 400);
      });
    }

    function layout() {
      if (!doc) return;
      items.forEach(function (it) { it.token++; it.done = false; it.busy = false; it.tries = 0; });
      var w = Math.max(200, box.clientWidth - 16);
      var jobs = [];
      items.forEach(function (it) {
        jobs.push(doc.getPage(it.n).then(function (page) {
          var base = page.getViewport({ scale: 1 });
          it.scale = (w / base.width) * zoom;
          it.canvas.style.width = Math.floor(base.width * it.scale) + 'px';
          it.canvas.style.height = Math.floor(base.height * it.scale) + 'px';
          it.canvas.width = 1; it.canvas.height = 1;
        }));
      });
      Promise.all(jobs).then(function () {
        if (io) io.disconnect();
        io = new IntersectionObserver(function (es) {
          es.forEach(function (e) { if (e.isIntersecting) renderPage(e.target.__it); });
        }, { root: box, rootMargin: '600px 0px' });
        items.forEach(function (it) { it.canvas.__it = it; io.observe(it.canvas); });
        info.textContent = doc.numPages + ' ' + tx('pagine', 'pages') + ' · ' + Math.round(zoom * 100) + '%';
      });
    }

    minus.onclick = function () { zoom = Math.max(0.5, zoom - 0.25); layout(); };
    plus.onclick = function () { zoom = Math.min(4, zoom + 0.25); layout(); };

    lib().then(function (pdfjs) {
      return pdfjs.getDocument({ url: url, withCredentials: true }).promise;
    }).then(function (d) {
      doc = d;
      for (var i = 1; i <= d.numPages; i++) {
        var cv = document.createElement('canvas');
        cv.style.cssText = 'background:#fff;max-width:none;';
        pagesBox.appendChild(cv);
        items.push({ n: i, canvas: cv, scale: 1, done: false, busy: false, token: 0 });
      }
      layout();
    }).catch(fail);
  }

  // FileBrowser sul telefono non incorpora il PDF: mostra «il tuo browser non è in grado di visualizzare questo PDF»
  // con un pulsante di download. Lo riconosciamo dall'icona picture_as_pdf + frase + collegamento al file.
  function scanHint(root) {
    var icons = (root.querySelectorAll ? root.querySelectorAll('i') : []);
    for (var i = 0; i < icons.length; i++) {
      var ic = icons[i];
      if ((ic.textContent || '').trim() !== 'picture_as_pdf') continue;
      var hint = ic.parentElement;
      var cont = hint ? hint.parentElement : null;
      if (!cont || cont.getAttribute('data-isesu-pdf')) continue;
      var sentence = (hint.textContent || '').replace('picture_as_pdf', '').trim();
      var a = cont.querySelector('a[href]');
      if (sentence.length < 20 || !a || !a.querySelector('i')) continue;
      mount(cont, a.href);
    }
  }

  function scan(root) {
    scanHint(root);
    var list = (root.querySelectorAll ? root.querySelectorAll('object,embed,iframe') : []);
    for (var i = 0; i < list.length; i++) if (isPdf(list[i])) mount(list[i]);
    if (root.nodeType === 1 && /^(OBJECT|EMBED|IFRAME)${'$'}/.test(root.tagName) && isPdf(root)) mount(root);
  }

  function start() {
    scan(document);
    var pend = 0;
    new MutationObserver(function (muts) {
      cleanup();
      // la pagina può costruire il messaggio a pezzi: ricontrollo tutto poco dopo (una volta sola)
      if (!pend) pend = setTimeout(function () { pend = 0; scanHint(document); cleanup(); }, 250);
      muts.forEach(function (m) {
        if (m.type === 'attributes') { if (isPdf(m.target)) mount(m.target); return; }
        m.addedNodes.forEach(function (n) { if (n.nodeType === 1) scan(n); });
      });
    }).observe(document.documentElement, { childList: true, subtree: true, attributes: true, attributeFilter: ['src', 'data', 'type'] });
  }
  if (document.documentElement) start();
  else document.addEventListener('DOMContentLoaded', start);
})();
"""
}
