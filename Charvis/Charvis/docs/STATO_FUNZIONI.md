> **Documento storico (precedente alla revisione del 19 novembre 2026).** La versione attuale non crea profili demo. Per la guida attuale vedere [`README.md`](../README.md) e [`REVISIONE_2026-11-19.md`](REVISIONE_2026-11-19.md).

# Copertura del progetto desktop di partenza

Questo inventario documenta la base desktop precedente all’estensione Charvis. Per lo stato corrente di selezione multipla, inoltri, social, accessibilità, smartphone, chiamate e test fa riferimento al [collaudo Charvis](VERIFICA_CHARVIS.md).

# Copertura della specifica

**Stato della consegna: Development Edition, 13 novembre 2026.** La presenza del codice di una funzione non equivale a una certificazione o al completamento dell'intera specifica. Le prove eseguite sono descritte nel verbale. Non sono inclusi pulsanti per chiamate simulate o risposte automatiche spacciate per altri utenti: gli account demo usano il server reale.

| Area / pagine della specifica | Implementazione presente | Limiti o lavoro rimanente |
| --- | --- | --- |
| Identità e sistema visivo · 3–5 | Swing a pannelli, palette, vettori, logo SVG/PNG/ICO, layout adattivo, icone e tooltip | NetBeans GUI e schermi HiDPI Windows non collaudati; verifica marchi non effettuata |
| Colori e bolle · 6 | Inviate/ricevute e testi separati; gradiente inviato; raggio, spazi, padding, larghezza; anteprima reale | Bordo, coda, ombra, opacità, direzione sfumatura e colori metadati individuali non esposti |
| Font e sfondi · 7 | Font installati/importati, dimensioni 10–30, grassetto, pattern e immagine locale | Font UI separato, blur, interlinea, tutti i modi immagine, effetti e anteprime multiple non completati |
| Salvataggio temi · 8 | JSON validato, import/export, annulla/applica, eccezioni per proprietà, reset chat, vault cifrato | Sincronizzazione account e risoluzione conflitti delle preferenze non collegate; duplicazione/rinomina preset non implementate |
| Account · 9 | Registrazione, password Argon2id, login TLS, TOTP manuale, codice recupero, profilo nome/bio/colore e foto sincronizzata | Ritaglio manuale, cambio username, UI cambio password, QR TOTP, codici 2FA dedicati, token ricordami ed eliminazione account mancanti |
| Dispositivi · 9,19 | Due dispositivi, approvazione esplicita dal client esistente, revoca e chiusura sessione | Collegamento QR/challenge e trasferimento autorizzato della vecchia cronologia non implementati |
| Contatti · 10 | Ricerca username, richieste, accetta/rimuovi/blocca/sblocca | Scelta sulla reperibilità, nomi locali, preferiti, note, QR, import/export rubrica mancanti |
| Elenco chat · 10 | Ricerca, filtro non lette/gruppi/archivio, fissa, archivia, silenzia, bozze, personali, export | Cartelle, segna da leggere, filtri avanzati e paginazione storica non completati; istantanea limitata a 200 eventi/chat |
| Composizione · 11 | Multilinea, Unicode, emoji, copia, formattazione limitata con escaping | Sticker pack, GIF picker, selezione multipla, autocompletamento menzioni e correttore non inclusi |
| Azioni messaggi · 11–12 | Rispondi/anteprima, inoltra, salva, reazioni, fissa, modifica, elimina, nascondi, ricevute | Salto alla citazione, link interno, selezione multipla e barra dei fissati non completati; fissaggio presente come evento ma non come riepilogo visuale |
| Offline e integrità · 12 | Coda cifrata, ACK dopo salvataggio, deduplica ID, ordine per chat, recupero dopo riconnessione, ricevute per account | Backoff automatico, cursori per dispositivo, conflitti di modifica e cronologia virtualizzata completa non implementati |
| Gruppi · 13 | Creazione, ruoli, promuovi/declassa/rimuovi, trasferisci proprietà, lascia; controlli server | Inviti token/QR e consenso specifico all'ingresso iniziale non completati; l'aggiunta successiva richiede contatto accettato |
| Community e canali · 13 | Tipi di conversazione distinti; canali con pubblicazione riservata ai ruoli | Community non collega gruppi figli; privacy elenco iscritti, pubblici/riservati e liste broadcast non completati |
| Allegati · 14 | File 50 MiB, conferma, upload TLS separato, AES-GCM client, hash, progresso, download autenticato | Ripresa a offset, annullamento in corso, quota complessiva, anteprima video e ritaglio manuale e pulizia cache non implementati |
| Vocali · 14 | Registrazione Java Sound, pausa/riprendi, stop, riascolto, invio e ascolto WAV dalla bolla | Collaudo con microfono reale non effettuato; player messaggi con seek/velocità e ricevute ascolto non inclusi |
| Altri contenuti · 14,16 | Documenti, file foto/video/audio tramite allegato | Vista unica, sticker/GIF integrati, schede contatto, mappe e posizione live mancanti |
| Chiamate · 15 | Codice nativo WebRTC: consenso, segnali, audio/video, mute/camera, griglia, schermo e mesh; preflight isolato | Funzionamento media bidirezionale e limiti di gruppo non verificati; registro locale cifrato disponibile; selezione completa periferiche, adattamento qualità/timeout e registrazione non completati |
| Aggiornamenti · 16 | Stati testuali e fotografici con tre colori, 24 ore e visibilità ai contatti accettati | Stati video, editor avanzato, visualizzazioni, reazioni e pubblico selettivo non completati |
| Sondaggi ed eventi · 16 | Sondaggio a voto singolo visibile, cambio voto senza doppio conteggio; evento con data/ora/fuso e RSVP | Voto multiplo/anonimo, chiusura, scadenze, modifica/annullamento evento, promemoria e chiamata collegata non completati |
| Impostazioni · 17 | Suono, notifiche SystemTray, DND manuale, ricevute, typing, invio, backup, dispositivi e scorciatoie base | DND a orari, privacy granulare, lingue ResourceBundle, suoni scelti, rete/dati, cache e rimappatura scorciatoie non completati |
| Sicurezza · 18 | TLS hostname verificato, Argon2id, Signal JNI, envelope per dispositivo, vault e backup AEAD; rate limit login | Integrazione non auditata; verifica contatto/QR, lifecycle pre-key/rotazioni, binding completo membership-identità e garanzie anti-server malevolo non attestati |
| Dati e backup · 19,23 | Schema JDBC, SQLite demo, driver/percorso PostgreSQL, cache SQLite cifrata, backup passphrase, restore non distruttivo delle voci mancanti | PostgreSQL non provato; restore identità su macchina nuova, allegati nel backup, snapshot servizio, migrazioni versionate e retention mancanti |
| Architettura · 20–24 | Common/Server/Client, Ant, metadati NetBeans, root .form, servizi separati, reader/writer/coda, executor e scheduler | GUI costruita prevalentemente in codice; non tutti i form sono nel GUI Builder; pool JDBC e parallelismo transazionale più ampio da sviluppare |
| Errori e amministrazione · 25 | Errori riprovabili, coda rifiutati recuperabile, controllo TLS, limiti, metriche account/sessioni/eventi/spazio | Pannello moderazione, ban, audit completo, controllo risorse e tutte le casistiche del documento non completati |
| Consegna e dettagli · 26–29 | Progetto unico NetBeans, JAR, dipendenze, demo, guida, checksum, prove | Installer/runtime inclusi, Windows pulito, screen reader, memoria finestre/periferiche, assistenza avanzata e accettazione integrale non verificati |

Le aree incomplete non devono essere dichiarate come finite nella consegna scolastica o pubblica. La base implementata è estendibile: i limiti sono esplicitati per permettere una valutazione concreta e un successivo sviluppo, senza equiparare il documento di specifica al software già esistente.
