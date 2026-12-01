# Internal Sharing External Switching URL

App Android che apre un servizio self-hosted (FileBrowser, Immich, ecc.) con l'indirizzo giusto:
- sulla rete di casa (Wi-Fi scelta o cavo Ethernet/USB) usa l'indirizzo **interno**;
- altrove usa l'indirizzo **esterno**;
- se l'indirizzo interno risponde comunque (VPN, Tailscale), usa quello interno.

**L'app non crea condivisioni verso l'esterno.** Serve solo a scegliere l'indirizzo giusto per un servizio che è già raggiungibile con altri metodi, come Cloudflare Tunnel o Tailscale.

## Navigazione
- In alto a sinistra: **menu laterale** con l'elenco degli indirizzi (per passare da uno all'altro), il pulsante **Aggiungi indirizzo** e in fondo **Impostazioni**.
- In alto a destra: pulsante **+** per aggiungere un indirizzo.
- Ogni indirizzo mostra l'icona del sito (il file `/favicon.ico`). Se il sito non la fornisce, compare la prima lettera del nome.
- Toccando un indirizzo si apre il browser integrato (basato su Chromium tramite Android System WebView) con l'URL scelto automaticamente.

## Aggiungere un indirizzo
1. Nome del servizio.
2. URL o IP interno.
3. URL esterno.
4. Rete di casa: "Prendi la rete attuale" usa la rete a cui sei collegato. Oppure scegli una rete già salvata, oppure scrivi il nome di una nuova Wi-Fi. Puoi anche scegliere "Ethernet / cavo USB".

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
Il progetto si compila con GitHub Actions (workflow in `.github/workflows/build.yml`). L'APK di debug si scarica dalla sezione Artifacts della run.
