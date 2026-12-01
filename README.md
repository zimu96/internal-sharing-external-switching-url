# Internal Sharing External Switching URL

App Android che apre un servizio self-hosted (FileBrowser,ecc.) con l'indirizzo giusto:
- sulla rete di casa (Wi-Fi scelta o cavo Ethernet/USB) usa l'indirizzo **interno**;
- altrove usa l'indirizzo **esterno**;
- se l'indirizzo interno risponde comunque (VPN, Tailscale), usa quello interno.

**L'app non crea condivisioni verso l'esterno.** Serve solo a scegliere l'indirizzo giusto per un servizio che è già raggiungibile con altri metodi, come Cloudflare Tunnel o Tailscale.

## Navigazione
- In alto a sinistra: **menu laterale** con **Elenco indirizzi** (torna all'elenco), gli indirizzi (per passare da uno all'altro), il pulsante **Aggiungi indirizzo** e in fondo **Impostazioni** (icona ingranaggio). Con il menu aperto, il tasto indietro di Android chiude il menu.
- Ogni indirizzo (nel menu laterale e nell'elenco) ha il suo menu ⋮: **Modifica**, **Apri all'avvio dell'app**, **Elimina** (chiede conferma).
- **Indirizzo predefinito**: quello con la stellina si apre subito quando avvii l'app. Si sceglie dal menu ⋮, dalle Impostazioni o con la casella nella schermata di modifica.
- In alto a destra: pulsante **+** per aggiungere un indirizzo.
- Ogni indirizzo mostra l'icona del sito (il file `/favicon.ico`). Se il sito non la fornisce, compare la prima lettera del nome.
- Toccando un indirizzo si apre il browser integrato (Chromium tramite Android System WebView) con l'URL scelto automaticamente.

## Browser integrato
- Scorrendo la pagina verso il basso si nasconde la barra dell'app in alto (la barra di Android con orologio e batteria resta); scorrendo verso l'alto torna. Le barre di Android spariscono solo con un video a schermo intero.
- Pulsante **Ricarica**; nel menu ⋮: **Torna all'elenco**, **Avanti**, **Ricontrolla la rete**, **Usa l'indirizzo interno/esterno**, **Apri nel browser**.
- **Cambio di rete automatico**: se esci di casa (o rientri) con la pagina aperta, l'app passa da sola all'altro indirizzo restando sulla stessa pagina, senza riavviare l'app. Se una pagina non si apre, prima di mostrare l'errore ricontrolla la rete e riprova una volta da sola.
- **Notifiche**: se un sito aperto nell'app manda una notifica, arriva come notifica di Android (con l'app aperta o in sottofondo).
- Tasto indietro di Android: pagina precedente; dalla prima pagina torna all'elenco.
- Se una pagina non si apre compare il motivo con i pulsanti Riprova, usa l'altro indirizzo, apri nel browser (mai pagina bianca).
- Server di casa con certificato HTTPS fatto in proprio: l'app chiede se fidarsi. Pagine con utente e password del browser: l'app li chiede.
- **Caricare file**: il tasto di caricamento della pagina apre la scelta file di Android (telefono, scheda SD, Drive, altre app), anche più file insieme. Se la pagina chiede una cartella intera (es. "Carica cartella" di FileBrowser), si sceglie la cartella e vengono caricati tutti i file con le sottocartelle, mantenendo la struttura. Le cartelle consentite restano in un elenco: la volta dopo la ritocchi senza il «Consenti» di Android. Con **Accesso a tutti i file** (Impostazioni → Autorizzazioni, facoltativo) la cartella si sceglie da un elenco dell'app (memoria e scheda SD) e Android non chiede mai niente; le pagine ricevono solo i file della cartella scelta.
- **Scaricare file**: come le app Android, scegli dove salvare (Impostazioni → File scaricati): chiedi ogni volta ("Salva come"), sempre in Download, oppure sempre in una cartella scelta da te. Il download continua in sottofondo anche con l'app chiusa, con notifica di avanzamento e tasto Annulla; toccando la notifica finale si apre il file. Funziona con l'indirizzo interno ed esterno (usa il login della pagina) e anche con i file creati dalla pagina (blob).
- Video a schermo intero, link a mail/telefono/app.
- **Scorciatoie**: menu ⋮ di un indirizzo → **Aggiungi alla schermata Home**: sulla Home del telefono compare l'icona del servizio, un tocco apre l'app direttamente lì. Tenendo premuta l'icona dell'app compaiono i primi indirizzi.
- **Icone**: ogni indirizzo ha sempre la stessa icona (la più grande che il sito offre, presa una volta e salvata), uguale nell'app e nelle scorciatoie. Si aggiorna solo se cambi gli indirizzi.

## Aggiungere un indirizzo
1. Nome del servizio.
2. URL o IP interno.
3. URL esterno.
4. Rete di casa: "Usa la Wi-Fi a cui sei collegato adesso" legge la rete attuale (chiede il permesso di posizione e vuole la Posizione accesa: è una regola di Android). Oppure scegli una rete già salvata, oppure scrivi il nome di una nuova Wi-Fi. Puoi anche scegliere "Ethernet / cavo USB".

Ogni indirizzo ha la sua rete di casa.

## Impostazioni
- All'avvio apri: l'elenco oppure un indirizzo.
- File scaricati: dove salvare i download (chiedi ogni volta / cartella Download / cartella scelta).
- Autorizzazioni: posizione precisa (solo per leggere il nome della Wi-Fi), Posizione del telefono accesa, notifiche, accesso a tutti i file (facoltativo, per caricare cartelle senza «Consenti»). Ognuna mostra se è concessa e ha il tasto per chiederla (compare la richiesta di Android). Se l'hai già rifiutata, il tasto apre le impostazioni di Android dell'app.
- Lingua: come il sistema (predefinito), italiano o inglese.
- Tema: come il sistema (predefinito), bianco (chiaro) o nero (scuro).
- Crediti: versione e librerie usate.

## Note
- Android legge il nome della Wi-Fi solo con il permesso di posizione attivo. Senza permesso l'app usa comunque il controllo di raggiungibilità.
- Ogni indirizzo ha la sua sessione di login: passando da interno a esterno potresti dover accedere di nuovo.
- Richiede Android 10 o superiore.

## Build
Il progetto si compila con GitHub Actions (`.github/workflows/build.yml`) a ogni modifica caricata, oppure a mano da **Actions → Build APK → Run workflow**.
- L'APK si scarica dalla sezione **Artifacts** della compilazione: `internal-sharing-external-switching-url.apk`.
- Dopo ogni compilazione riuscita gli APK e le compilazioni vecchie vengono cancellati: resta solo l'ultimo.
- L'APK è firmato sempre con la stessa chiave (secret `ISESU_KEYSTORE_B64` e `ISESU_KEYSTORE_PASSWORD`), quindi ogni versione nuova si installa sopra la vecchia senza perdere le impostazioni. Il numero di versione cresce da solo.
