# Charvis · Architettura e sorgenti

Charvis parte dal progetto Java/Ant esistente. L’host conserva i dati su disco. Sul PC Swing gestisce conversazioni, profili, scoperta, pubblicazione, inviti, partite, portafoglio e tavoli. La pagina del telefono è un client compatto associato al profilo Java. Nessun CDN, account cloud, motore AI o servizio pubblico è richiesto nella configurazione LAN.

## Componenti

| Percorso nel progetto | Responsabilità |
| --- | --- |
| `launcher/NetBeansMain`, `StartupWindow`, `ConnectionChooser` (compatibilità) | Avvio esplicito server con porta e IP visibile, oppure connessione LAN/PIN → accesso personale. I certificati sono creati e protetti da un lock; non sono creati utenti demo. |
| `common/Room`, `common/LiveWire`, `client/network/ConnectionManager` | Invito con endpoint e impronta, WebSocket RFC 6455 su TLS 1.3, richieste con ID, eventi, limiti delle code e risposte a parti. |
| `server/ServerMain`, `server/Database` | Sessioni, identità di dispositivo, autorizzazioni, instradamento, SQLite, schema e ticket di trasferimento. |
| `client/controller/ChatController`, `client/service` | Chiavi e sessioni Signal, buste per i dispositivi autorizzati, bozze, coda di invio, sincronizzazione, allegati, inoltro e notifiche. |
| `client/ui/MainView`, `SocialPage`, `GamePage`, `CoinPage`, `BoardPage` | Interfacce Swing in italiano. Aggiornamenti grafici sull’Event Dispatch Thread e operazioni di rete fuori dall’EDT. |
| `server/BoardGames`, `games/Chess`, `games/ItalianCards` | Inviti, posizioni autoritative, proiezioni per giocatore, tempo, regole e punteggi 1v1. |
| `server/SocialService`, `CoinClub`, `Streaks`, `SocialMedia` | Social locale, criteri dei suggerimenti, traguardi dell’uovo, monete e media del feed. |
| `client/media/CallManager`, `client/media/Sounds` | WebRTC nativo, media delle periferiche, schermo e soundboard. |
| `companion/MobileGateway`, `WebEvents`, `BrowserCalls`, `CompanionApi` | Associazione HTTPS del telefono, sessioni del profilo, notifiche WSS e signaling tra browser e desktop. |
| `web/phone.html`, `phone.css`, `phone.js`, `calls.js` | Telefono a una colonna, scrittura, chiamate, tracce WebRTC, permessi, touch e tastiera virtuale. |
| `companion/ReelPlayer`, `web/reels.html`, `reels.css`, `reels.js` | Lettore verticale del computer su loopback con video MP4, sottotitoli, commenti, condivisione e richieste di intervalli di byte. |

I percorsi Java sono relativi a `src/cyberchat/`. I binari inclusi per la parte nativa sono per Windows e Linux x86-64.

## Connessione Locale e PIN

Il server ascolta sulla porta configurata, normalmente TCP 7443. Lo stesso listener gestisce i due ingressi. `/local` richiede loopback oppure un indirizzo appartenente a un prefisso di rete dell’host. `/room/<pin>` richiede il PIN di otto cifre assegnato a quell’avvio. I tentativi PIN sono limitati per indirizzo. Dopo l’upgrade del trasporto si eseguono login e controlli dei dispositivi. Il protocollo binario precedente rimane accettato sulla LAN per la compatibilità dei vecchi client.

L’invito ha la forma `charvis://host:porta/PIN#impronta-SHA256`. Con l’invito completo il client verifica il certificato contro l’impronta inclusa. Con IP e PIN immessi a mano può confrontarla con quella mostrata nell’app dell’host. `ROOM_INFO` restituisce l’invito a una sessione autenticata in LAN. Il canale dei file utilizza un ticket monouso e la porta TLS 7444 predefinita.

Un PIN individua una stanza **su un host raggiungibile**. Il progetto non usa una directory pubblica che risolva i PIN tra tutte le reti. Per una rete privata instradata o una VPN configura l’indirizzo raggiungibile in `room.publicHost` ed eventualmente `room.publicPort`. Se usi i trasferimenti di file, anche la porta file deve essere raggiungibile. I profili già approvati conservano i loro identificatori durante la migrazione. Nelle configurazioni standard generate dalla versione precedente il binding di loopback viene aggiornato per la LAN. Una configurazione con `room.scope=custom` può conservare un binding scelto dal gestore.

## Digitazione e partite su WebSocket

Il compositore invia `typing_start` alla prima modifica, lo rinnova durante la scrittura e invia `typing_stop` dopo circa 1,7 secondi di inattività, all’invio, all’uscita o al cambio di chat. L’host verifica appartenenza e relazione. Ogni destinatario tiene la presenza di digitazione per dispositivo e la lascia scadere se la connessione si interrompe. Sul telefono il frame WSS arriva al gateway del profilo, che lo inoltra sul WSS centrale. Il testo della bozza resta sul dispositivo.

Esempi di messaggi sul canale Java. Le stringhe tra parentesi angolari rappresentano identificatori effettivi.

```json
{"type":"typing_start","requestId":"<richiesta>","payload":{"conversationId":"<chat>"}}
{"type":"GAME","requestId":"<richiesta>","payload":{"op":"invite","guest":"<amico>","kind":"scopa","minutes":5,"nonce":"<azione>"}}
{"type":"GAME","requestId":"<richiesta>","payload":{"op":"move","id":"<partita>","revision":1,"nonce":"<azione>","card":6,"take":[2,3]}}
{"type":"GAME","requestId":"<richiesta>","payload":{"op":"move","id":"<partita>","revision":1,"nonce":"<azione>","move":"e2e4"}}
```

La mutazione viene confermata nella transazione prima di inviare `game_updated` ai due partecipanti. Il client richiede la nuova vista con `GAME/get`. A carte riceve la propria mano, il tavolo, i punteggi e il numero di carte nascoste dell’altro giocatore. Il server non trasmette l’ordine del mazzo. La stessa coppia attore/nonce non può applicare due volte una mossa e il confronto sulla revisione evita di accettarne una superata.

```java
var invite = app.network.call("GAME", obj(
    "op", "invite", "guest", friendId, "kind", "scacchi",
    "minutes", 5, "nonce", id()));
var accepted = other.network.call("GAME", obj(
    "op", "accept", "id", s(invite, "id"),
    "revision", l(invite, "revision"), "nonce", id()));
```

Gli scacchi gestiscono mosse legali, scacco, matto, stallo, arrocco, en passant, promozione e condizioni di patta implementate nel motore. I timer da 3, 5, 10 o 15 minuti decorrono sull’host anche se un client si chiude. Scopa usa quaranta carte, dà priorità alla presa di pari valore, consente di scegliere tra combinazioni valide e conta scope, carte, denari, settebello e primiera. Si gioca a undici con spareggio. A Briscola si usa il seme di briscola, si pesca nell’ordine della presa e si distribuiscono 120 punti. [Regole scacchistiche di riferimento](https://handbook.fide.com/chapter/E012023)

## Schema dati

La creazione della base esistente si trova in `server/Database.java`. All’avvio l’host applica due migrazioni idempotenti. Sono disponibili integralmente nella cartella `sql`.

| Funzione | Tabelle e proprietà |
| --- | --- |
| Streak e sfondi | `streaks` contiene stato, mittente, ultima giornata e record. `streak_activity` deduplica utente e giornata. `streak_walls` contiene la scelta di ogni partecipante. Il giorno civile usa Europe/Rome. |
| Monete e tavoli | `age_gates` contiene le restrizioni eventualmente configurate. `coin_wallets` conserva il saldo, `coin_ledger` i movimenti. `coin_tables` registra invito, puntata, esito e vincitore. `table_chat` contiene la conversazione dedicata. Saldi e risultato del lancio vengono confermati insieme. |
| Social e Reels | `social_posts` contiene autore, didascalia, tipo, MIME, descrizione alternativa, WebVTT e pubblicazione. `social_likes`, `social_comments`, `social_follows`, `social_interests` e `portraits` completano feed e profilo. I file risiedono nel deposito locale dell’host. |
| Soundboard | `soundboard_effects` contiene il catalogo degli effetti. Entrambi i client riproducono localmente lo stesso effetto dopo il segnale della sessione attiva. |
| Scacchi, Scopa, Briscola | `board_games` conserva partecipanti, stato, posizione JSON, revisione, minuti e scadenza. `board_actions` deduplica le azioni. Gli indici servono la lista di ciascun giocatore e le scadenze pendenti. |
| Lavagna | I tipi cifrati `ink` e `ink_clear` riusano `messages`. Un indice per conversazione, tipo e sequenza serve `INK_READ`. I tratti si leggono in pagine separate dalla timeline di chat. |
| Registro migrazioni | `charvis_migrations` registra le versioni 1 e 2. |

La sala +18 locale consente il gioco con monete virtuali senza un’altra verifica dopo il normale accesso al profilo. Le restrizioni genitoriali già configurate e le eventuali dichiarazioni di minore età continuano a essere rispettate. Con `club.verifyAge=true` è disponibile anche la vecchia modalità con verifica dell’host. Nessun denaro entra o esce dall’app.

## Chiamate e schermo

Il server instrada i segnali di chiamata tra dispositivi autorizzati. Audio e video passano attraverso WebRTC. Il client negozia la possibilità di trasmettere video anche quando l’invito nasce come chiamata audio. Il pulsante videocamera apre successivamente la periferica. Nel browser, chi risponde riutilizza il transceiver video dell’offerta ricevuta. Nel client Java viene selezionata una capacità supportata dal dispositivo.

```javascript
const stream = await navigator.mediaDevices.getDisplayMedia({video:true, audio:false});
const displayTrack = stream.getVideoTracks()[0];
await sender.replaceTrack(displayTrack);
// Quando si interrompe la condivisione, cameraTrack può anche essere null.
await sender.replaceTrack(cameraTrack);
displayTrack.stop();
```

Il codice completo gestisce selezione annullata, ritorno alla webcam, fine della cattura dal browser, inviti multipli e rilascio delle tracce. L’app Java separa le tracce dai sender prima di chiudere i peer. Se il browser mobile non supporta la cattura dello schermo, resta disponibile la ricezione del video condiviso dal PC. [WebRTC](https://www.w3.org/TR/webrtc/) · [Screen Capture](https://www.w3.org/TR/screen-capture/)

## Feed, privacy e accessibilità

Il feed usa un cursore composto da data e ID, otto contenuti alla volta. Il lettore desktop si avvia su `127.0.0.1` con un percorso casuale e verifica di host e origine. Supporta scorrimento verticale, tasti precedente/successivo, riproduzione HTML5, richieste Range, like, commenti e condivisione alla chat. Si chiude con il profilo. Foto e Reel prevedono una descrizione alternativa. Un Reel con parlato richiede sottotitoli WebVTT. Le persone suggerite sono ordinate per amici e interessi in comune e rispettano i blocchi.

La chat privata, le chiamate di segnalazione cifrate e la lavagna hanno un modello di riservatezza diverso da post, profili e giochi. L’host deve poter leggere le pubblicazioni social e validare mosse e saldi. L’inoltro crea un messaggio per ciascuna destinazione autorizzata, ricifra il contenuto e trasferisce di nuovo l’allegato dove necessario.

Swing espone ruoli, etichette e descrizioni con Java Accessibility. Le pagine usano controlli semantici, nomi accessibili, regioni di stato e attributi ARIA dove appropriato. Sono presenti focus visibile, tastiera, alto contrasto, riduzione del movimento, dimensioni regolabili e sottotitoli. Nel verbale sono indicati i percorsi collaudati e i limiti della valutazione. [WCAG 2.1](https://www.w3.org/TR/WCAG21/)

## Capacità verificata

La configurazione provata usa un nodo e SQLite. Ogni sessione ha una coda di uscita limitata. Le operazioni di scrittura sono coordinate dal processo host. Gli aggiornamenti del browser hanno un cursore e un recupero periodico anche dopo una disconnessione WSS. Il carico provato è **20 account con 40 sessioni simultanee**. La disponibilità di un driver PostgreSQL non costituisce una prova di distribuzione multinodo. Per il numero di verifiche e i risultati misurati si rimanda al verbale. [Collaudo](VERIFICA_CHARVIS.md)
