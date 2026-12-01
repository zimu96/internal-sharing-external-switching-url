# Internal Sharing External Switching URL

App Android che apre un servizio self-hosted (FileBrowser,ecc.) con l'indirizzo giusto:
- sulla rete di casa (Wi-Fi scelta o cavo Ethernet/USB) usa l'indirizzo **interno**;
- altrove usa l'indirizzo **esterno**;
- se l'indirizzo interno risponde comunque (VPN, Tailscale), usa quello interno.

**L'app non crea condivisioni verso l'esterno.** Serve solo a scegliere l'indirizzo giusto per un servizio che è già raggiungibile con altri metodi, come Cloudflare Tunnel o Tailscale.

## Navigazione
- In alto a sinistra: **menu laterale** con l'elenco degli indirizzi (per passare da uno all'altro), il pulsante **Aggiungi indirizzo** e in fondo **Impostazioni** (icona ingranaggio). Con il menu aperto, il tasto indietro di Android chiude il menu.
- In alto a destra: pulsante **+** per aggiungere un indirizzo.
- Ogni indirizzo mostra l'icona del sito (il file `/favicon.ico`). Se il sito non la fornisce, compare la prima lettera del nome.
- Toccando un indirizzo si apre il browser integrato (Chromium tramite Android System WebView) con l'URL scelto automaticamente.

## Browser integrato
- La barra in alto si nasconde scorrendo la pagina verso il basso e torna scorrendo verso l'alto.
- Pulsante **Ricarica**; nel menu ⋮: **Avanti**, **Ricontrolla la rete**, **Usa l'indirizzo interno/esterno**, **Apri nel browser**.
- Tasto indietro di Android: pagina precedente; dalla prima pagina torna all'elenco.
- Se una pagina non si apre compare il motivo con i pulsanti Riprova, usa l'altro indirizzo, apri nel browser (mai pagina bianca).
- Server di casa con certificato HTTPS fatto in proprio: l'app chiede se fidarsi. Pagine con utente e password del browser: l'app li chiede.
- Download, caricamento file, video a schermo intero, link a mail/telefono/app.

## Aggiungere un indirizzo
1. Nome del servizio.
2. URL o IP interno.
3. URL esterno.
4. Rete di casa: "Usa la Wi-Fi a cui sei collegato adesso" legge la rete attuale (chiede il permesso di posizione e vuole la Posizione accesa: è una regola di Android). Oppure scegli una rete già salvata, oppure scrivi il nome di una nuova Wi-Fi. Puoi anche scegliere "Ethernet / cavo USB".

Ogni indirizzo ha la sua rete di casa.

## Impostazioni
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
