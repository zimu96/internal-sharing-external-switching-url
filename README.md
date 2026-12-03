# ISESURL

**ISESURL** = **I**nternal **S**haring **E**xternal **S**witching **URL**.
È la sigla del nome completo: così sta intero sotto l'icona e nei menu di Android.

App Android che apre i tuoi servizi self-hosted (FileBrowser, n8n, ...) con l'indirizzo giusto:
- sulla rete di casa (Wi-Fi scelta o cavo Ethernet/USB) usa l'indirizzo **interno**;
- altrove usa l'indirizzo **esterno**;
- se l'indirizzo interno risponde comunque (VPN, Tailscale), usa quello interno.

**L'app non crea condivisioni verso l'esterno.** Serve solo a scegliere l'indirizzo giusto per un servizio che è già raggiungibile con altri metodi, come Cloudflare Tunnel o Tailscale.

## Scaricare
Ultima versione: **[Releases](https://github.com/zimu96/internal-sharing-external-switching-url/releases/latest)** → file `ISESURL-x.y.z.apk`.
Aprilo sul telefono (Android 10 o superiore; la prima volta Android chiede di permettere l'installazione da quella app).
Le versioni nuove si installano sopra la vecchia senza perdere indirizzi e impostazioni.

## Navigazione
- In alto a sinistra: **menu laterale** con **Elenco indirizzi** (torna all'elenco), gli indirizzi (per passare da uno all'altro), il pulsante **Aggiungi indirizzo** e in fondo **Impostazioni** (icona ingranaggio). Con il menu aperto, il tasto indietro di Android chiude il menu.
- Ogni indirizzo (nel menu laterale e nell'elenco) ha il suo menu ⋮: **Modifica**, **Apri all'avvio dell'app**, **Elimina** (chiede conferma).
- **Indirizzo predefinito**: quello con la stellina si apre subito quando avvii l'app. Si sceglie dal menu ⋮, dalle Impostazioni o con la casella nella schermata di modifica.
- In alto a destra: pulsante **+** per aggiungere un indirizzo.
- Ogni indirizzo mostra l'icona del sito. Se il sito non la fornisce, compare la prima lettera del nome.
- Toccando un indirizzo si apre il browser integrato (Chromium tramite Android System WebView) con l'URL scelto automaticamente.

## Browser integrato
- Scorrendo la pagina verso il basso si nasconde la barra dell'app in alto (la barra di Android con orologio e batteria resta); scorrendo verso l'alto torna. Le barre di Android spariscono solo con un video a schermo intero.
- **Anteprima dei PDF**: il browser di Android non mostra i PDF, quindi l'app ne ha uno suo ([PDF.js](https://mozilla.github.io/pdf.js/) di Mozilla, Apache 2.0, dentro l'app): i PDF aperti da un servizio (es. l'anteprima di FileBrowser) compaiono a pagine, con i pulsanti − e + per lo zoom. Funziona con qualunque sito che incorpora un PDF, non solo con FileBrowser.
- **Cosa si può vedere in anteprima**: PDF (visualizzatore dell'app), immagini, video e audio (browser integrato, con i formati che Android sa riprodurre), testo e altri formati che il servizio sa già mostrare. **Documenti Word, Excel, PowerPoint, LibreOffice/OpenOffice NON hanno un'anteprima nell'app**: l'anteprima c'è solo se il servizio la prepara sul server (es. FileBrowser Quantum con OnlyOffice, oppure Collabora); altrimenti si scarica il file e si apre con un'altra app. Installare un servizio del genere è una scelta di chi gestisce il server, e l'app non lo richiede.
- Pulsante **Ricarica**; nel menu ⋮: **Torna all'elenco**, **Avanti**, **Ricontrolla la rete**, **Usa l'indirizzo interno/esterno**, **Apri nel browser**.
- **Cambio di rete**: se esci di casa (o rientri) con la pagina aperta, l'app passa all'altro indirizzo restando sulla stessa pagina. Nelle Impostazioni: **automatico** oppure **avvisami** (compare un avviso in alto, «Sei a casa · Passa all'interno», e passi tu con un tocco). Mentre la pagina carica file o l'app scarica, l'indirizzo non cambia mai da solo: compare solo l'avviso. Se una pagina non si apre, prima di mostrare l'errore ricontrolla la rete e riprova una volta da sola.
- **Notifiche**: se un sito aperto nell'app manda una notifica, arriva come notifica di Android (con l'app aperta o in sottofondo), con il nome e l'icona del servizio; toccandola si apre quel servizio.
- Tasto indietro di Android: pagina precedente; dalla prima pagina torna all'elenco.
- Se una pagina non si apre compare il motivo con i pulsanti Riprova, usa l'altro indirizzo, apri nel browser (mai pagina bianca).
- Server di casa con certificato HTTPS fatto in proprio: l'app chiede se fidarsi. Pagine con utente e password del browser: l'app li chiede.
- **Caricare file**: il tasto di caricamento della pagina apre la scelta file di Android (telefono, scheda SD, Drive, altre app), anche più file insieme. Se la pagina chiede una cartella intera (es. "Carica cartella" di FileBrowser), si sceglie la cartella e vengono caricati tutti i file con le sottocartelle, mantenendo la struttura. Impostazioni → Caricare cartelle: **Tutta la memoria** (serve «Accesso a tutti i file»: la cartella si sceglie da un elenco dell'app, memoria e scheda SD, e Android non chiede mai niente) oppure **Solo le cartelle che consenti** (scelta di Android; le cartelle consentite restano in un elenco e la volta dopo le ritocchi senza «Consenti»). Le pagine ricevono solo i file della cartella scelta.
- **Scaricare file**: come le app Android, scegli dove salvare (Impostazioni → File scaricati): chiedi ogni volta ("Salva come"), sempre in Download, oppure sempre in una cartella scelta da te. Il download continua in sottofondo anche con l'app chiusa, con notifica di avanzamento (con l'icona del servizio) e tasto Annulla. Se la rete cambia a metà (es. esci di casa) il download riprende dall'altro indirizzo dal punto in cui era arrivato (se il server lo permette, altrimenti ricomincia). Toccando la notifica finale si apre il file: la prima volta scegli l'app, con **Sempre** quel tipo di file (zip, png, pdf...) si apre sempre con lei; le scelte si cambiano in Impostazioni → App per aprire i file. Funziona con l'indirizzo interno ed esterno (usa il login della pagina) e anche con i file creati dalla pagina (blob).
- Video a schermo intero, link a mail/telefono/app.
- **Sotto-app**: menu ⋮ di un indirizzo → **Aggiungi alla schermata Home**: sulla Home compare l'icona del servizio. Un tocco lo apre **come un'app a sé**: solo la pagina (restano orologio, batteria e rete, con il colore del sito), senza la barra dell'app, e con la sua scheda nelle app recenti (nome e icona del servizio). Indietro dalla prima pagina la manda in sottofondo. Aperto da dentro l'app, invece, c'è la barra con il menu. Tenendo premuta l'icona dell'app compaiono i primi indirizzi.
- **Condividi**: da qualsiasi app (galleria, file, ...) premi Condividi su uno o più file: compaiono i servizi (es. FileBrowser Quantum) con la loro icona, oppure la voce **Invia a un servizio** che chiede a quale mandarli. Si apre la sotto-app con la striscia «1 file pronto da caricare»: entra nella cartella che vuoi, tieni premuto sulla cartella (o su uno spazio vuoto dentro) e scegli Carica: il file è già scelto.
  - **Collegamenti e testo**: se l'altra app non manda un file vero ma un **collegamento** a un file su internet, il file non è sul telefono e il servizio non può prenderlo da solo. L'app chiede «Scaricare e caricare?», scarica il file sul telefono (cache dell'app) e poi lo passa alla sotto-app come un file normale. Se condividi del **testo**, diventa un file `.txt` da caricare. Se non arriva niente di utilizzabile, il messaggio dice cosa è stato ricevuto (azione e tipo). Il file scaricato sta solo nella cache dell'app: appena la pagina ha finito di caricarlo viene **cancellato dal telefono**; se per qualche motivo resta (app chiusa a metà), viene cancellato comunque dopo un giorno.
- **Ordine dei servizi**: dal menu ⋮ di un indirizzo (elenco o menu laterale) **Sposta su** / **Sposta giù**. Quello che si apre all'avvio sta sempre primo. Lo stesso ordine vale nel menu laterale, tenendo premuta l'icona dell'app, nella scelta «Invia a un servizio» e per le sotto-app nel menu Condividi (la posizione rispetto alle altre app la decide Android).
- Si sposta anche **tenendo premuto un indirizzo e trascinandolo** (menu laterale ed elenco).
- **Menu dell'icona dell'app** (Impostazioni): il launcher mette il primo indirizzo vicino all'icona, quindi con l'icona in basso il menu si legge al contrario. Con «Il primo in alto» l'ordine si inverte e si legge come nell'app.
- **Menu Condividi di Android**: ogni servizio ha la casella «Mostra nel menu Condividi di Android» nella schermata di modifica, oppure la voce «Togli dal menu Condividi» / «Mostra nel menu Condividi» nel menu ⋮. Va tolta per i servizi che non ricevono file dal telefono (es. n8n): restano nell'app e sulla Home, ma non compaiono più tra le destinazioni di Condividi.
- **Icone**: ogni indirizzo ha sempre la stessa icona (la più grande che il sito offre, presa una volta e salvata), uguale nell'app e nelle scorciatoie. Si aggiorna solo se cambi gli indirizzi.

## Aggiungere un indirizzo
1. Nome del servizio.
2. URL o IP interno.
3. URL esterno.
4. Rete di casa: "Usa la Wi-Fi a cui sei collegato adesso" legge la rete attuale (chiede il permesso di posizione e vuole la Posizione accesa: è una regola di Android). Oppure scegli una rete già salvata, oppure scrivi il nome di una nuova Wi-Fi. Puoi anche scegliere "Ethernet / cavo USB".

Ogni indirizzo ha la sua rete di casa. Un indirizzo già aggiunto si modifica dal suo menu ⋮ (elenco e menu laterale) → **Modifica**: è la stessa schermata, con tutte le opzioni.

### Opzioni avanzate: Cloudflare Access (facoltativo)
Nella schermata dell'indirizzo c'è il menu nascosto **Opzioni avanzate**, da aprire a mano (parte sempre chiuso).

> **Funziona SOLO con Cloudflare.** È pensata per chi rende raggiungibile il servizio da fuori casa con **Cloudflare (Tunnel)** e lo protegge con **Cloudflare Access** (il login con il codice via email): in quel caso i caricamenti di file grossi dall'app possono fallire con «Network error», e il token di servizio lo risolve. L'app è nata con Cloudflare perché è quello che usa chi l'ha fatta. Con altri sistemi per l'accesso da fuori (Tailscale, VPN, altri servizi) l'opzione non serve e non è detto che funzioni.
- Si attiva con la casella «Usa Cloudflare Access (token di servizio)» e si inseriscono **Client ID** e **Client Secret** del token. Dentro c'è il link alla pagina di Cloudflare che spiega come crearlo.
- In Cloudflare Zero Trust: crea il token in *Access → Service Auth*, poi nell'applicazione aggiungi una regola **Service Auth** che accetta quel token.
- L'app manda i due valori a Cloudflare **solo all'indirizzo esterno** di quel servizio (mai all'interno né ad altri siti). Cloudflare risponde con il cookie di accesso e da lì in poi pagine, caricamenti e download passano senza chiedere l'email. Il browser normale continua a usare l'email.
- Il Client Secret resta sul telefono **cifrato** (chiave nel Keystore di Android), non finisce mai nel codice né su GitHub.

## Impostazioni
- All'avvio apri: l'elenco oppure un indirizzo.
- File scaricati: dove salvare i download (chiedi ogni volta / cartella Download / cartella scelta).
- Autorizzazioni: posizione precisa (solo per leggere il nome della Wi-Fi), Posizione del telefono accesa, notifiche, accesso a tutti i file (facoltativo, per caricare cartelle senza «Consenti»). Ognuna mostra se è concessa e ha il tasto per chiederla: esce il popup di Android; solo se Android lo blocca (rifiutata troppe volte) il tasto apre le impostazioni dell'app. «Posizione accesa» e «Accesso a tutti i file» sono interruttori speciali di Android: non hanno popup e si accendono nelle impostazioni. Anche una sotto-app con una Wi-Fi di casa chiede una volta la posizione precisa, con il popup di Android. Il caricamento di file singoli non richiede nessuna autorizzazione sulla memoria (usa il selettore file di Android).
  - **Togliere un'autorizzazione**: quando è concessa, la riga ha il tasto **Togli**. Posizione e notifiche le toglie l'app stessa (da Android 13, vale alla chiusura dell'app; prima apre le impostazioni dell'app); «Accesso a tutti i file» (lettura e scrittura di tutta la memoria) apre la pagina speciale di Android dove si spegne l'interruttore, perché Android non la mostra in «Autorizzazioni app».
  - Wi-Fi, rete, Internet e download in sottofondo sono autorizzazioni **normali** di Android: si concedono all'installazione, non si possono togliere e Android non le elenca. Il nome della Wi-Fi si legge solo con la Posizione precisa: se la togli, l'app non lo legge più.
- Lingua: come il sistema (predefinito), italiano o inglese.
- Tema: come il sistema (predefinito), bianco (chiaro) o nero (scuro). Lo seguono anche le finestre «Invia a…» e «Apri con» e le pagine dei siti che seguono il tema del telefono (i siti con un tema scelto nelle loro impostazioni, come FileBrowser, tengono il loro).
- **Aggiornamento dell'app**: «Controlla se c'è una versione nuova» cerca nelle [Releases](https://github.com/zimu96/internal-sharing-external-switching-url/releases/latest) (l'indirizzo è fisso e non si cambia). Se c'è, «Scarica e installa» scarica l'APK e lo passa all'installazione di Android, che chiede conferma. La prima volta Android chiede di permettere a ISESURL di installare app («Consenti da questa fonte»). La nuova versione si installa sopra la vecchia, senza perdere indirizzi e impostazioni; l'APK è firmato con la stessa chiave, quindi un file di altri non si installa. **Avviso all'apertura**: quando apri l'app principale o una sotto-app e su GitHub c'è una versione più nuova, compare «Aggiornamento disponibile» con il tasto «Scarica e installa» (la sotto-app è la stessa app, si aggiorna insieme). L'APK scaricato sta nella cache privata dell'app (non compare in Download) e viene cancellato a ogni avvio.
- Crediti: versione, licenza, codice sorgente e librerie usate.

## Note
- Android legge il nome della Wi-Fi solo con il permesso di posizione attivo. Senza permesso l'app usa comunque il controllo di raggiungibilità.
- Ogni indirizzo ha la sua sessione di login: passando da interno a esterno potresti dover accedere di nuovo.
- Richiede Android 10 o superiore.

## Compilare
Il progetto si compila con GitHub Actions (`.github/workflows/build.yml`) a ogni modifica caricata, oppure a mano da **Actions → Build APK → Run workflow**.
- Ogni compilazione lascia l'APK di prova nella sezione **Artifacts** (resta solo l'ultimo: quelli vecchi vengono cancellati).
- Con **Run workflow** e la casella **Pubblica** l'APK va anche nelle **Releases** come versione nuova (`ISESURL-1.0.N.apk`).
- L'APK è firmato sempre con la stessa chiave (secret `ISESU_KEYSTORE_B64` e `ISESU_KEYSTORE_PASSWORD`, mai nel codice), quindi ogni versione nuova si installa sopra la vecchia. Il numero di versione cresce da solo.
- Chi fa un fork deve usare una sua chiave (stessi nomi dei secret): il suo APK sarà un'app separata dalla mia per Android.

## Licenza
**GNU GPL v3** (file [LICENSE](LICENSE)), versione 3 o successive.
Puoi usare, studiare, modificare e ridistribuire l'app, anche facendone un fork. In cambio:
- le versioni modificate devono restare **aperte**, con il codice sorgente e la **stessa licenza** (quindi anche i fork dei fork);
- va mantenuto il **riconoscimento dell'autore originale** (zimu96) e la nota di copyright.

Copyright © 2026 zimu96.

## Autori
- **[zimu96](https://github.com/zimu96)**: idea, progetto, prove sul telefono.
- **[Claude Code](https://claude.com/claude-code)** (Anthropic): scrittura del codice insieme a zimu96. Compare tra i contributori del progetto come **claude**.

Elenco anche nel file [AUTHORS](AUTHORS).

## Crediti
Usa Jetpack Compose, Material 3, AndroidX WebKit e Material Icons (Apache 2.0, compatibili con la GPL) e Android System WebView (Chromium).
