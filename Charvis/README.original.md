# CHARVIS · Chat locale con server, account personali e giochi

**Versione:** 19 novembre 2026 · Java 21 · Apache NetBeans / Ant · Windows o Linux x86-64.

Il progetto è una normale applicazione Java Swing con un server TLS integrato, client socket, messaggi, social, chiamate, lavagna e giochi. Lo smartphone usa il gateway locale descritto in `docs/SMARTPHONE.md`.

## COME AVVIARLO (PRIMA INSTALLAZIONE)

1. Installa **JDK 21 a 64 bit**. Estrai **l'intero ZIP** in una cartella scrivibile, senza avviare il programma da dentro l'archivio.
2. Apri la cartella `Charvis` con **NetBeans → File → Open Project** e premi **F6**, oppure, dopo `ant clean jar`, fai doppio clic su `AVVIA_CHARVIS.bat`. Puoi anche eseguire `java -jar dist/Charvis.jar` dalla cartella `Charvis`.
3. La prima schermata propone **Avvia il server** e **Connettiti**. Sul PC che ospita la stanza, scegli una porta (esempio **7443**) e premi **Avvia server**. La porta successiva, nell'esempio **7444**, viene usata per i trasferimenti. Aspetta che compaia **Server in funzione**: vedrai l'indirizzo **localhost:porta**, l'**IP LAN**, il **PIN** e l'invito completo `charvis://`.
4. Sul computer host premi **Accedi su questo PC**. Si apre **Accedi / Registrati**. La prima volta scegli **Non hai un account? Registrati** e crea username, nome e password. Non esistono account demo o utenti già configurati. Conserva il codice di recupero mostrato al termine.

**Collegare un altro PC:** avvia lo stesso programma sul secondo computer, scegli **Connettiti** e inserisci l'IP LAN del computer host e la porta, oppure incolla l'intero invito `charvis://...`. Se usi l'IP, verifica l'impronta TLS mostrata anche sull'host. Sul secondo computer registra un account **diverso**, oppure accedi con il tuo se hai le autorizzazioni necessarie per il secondo dispositivo.

**Nota firewall:** sul computer che ospita il server consenti Java nel firewall di Windows per la *rete privata* e verifica che le porte TLS scelte siano raggiungibili. Il pannello host deve rimanere aperto mentre gli altri utenti si connettono. Senza un server avviato, non puoi registrarti né inviare messaggi.

## FUNZIONI CORRETTE IN QUESTA REVISIONE

- **Server sotto controllo:** scegli la porta e premi esplicitamente **Avvia server**. IP, porta e invito completo sono visibili e copiabili. Non viene più avviato automaticamente un server quando digiti `localhost`.
- **Accesso iniziale corretto:** nessun profilo demo. A ogni apertura compare una vera schermata di **login / registrazione** dopo la scelta di connessione. Campi visibili e modificabili, messaggi di errore e navigazione con Tab.
- **Sta scrivendo…:** quando il client A digita in una chat, il client B vede l'indicatore sotto il nome della conversazione. Si spegne quando A smette o esce dalla chat. Per testarlo, crea due account, aggiungili come amici, accetta la richiesta e apri la chat privata su entrambi.
- **Blackjack:** area **Sala +18 → Blackjack**. Tavoli in solitaria o con un contatto già accettato. Puoi chiedere **Carta** o **Stai**, con un banco comune fino a 17. Le carte nascoste sono custodite sul server; punteggio e saldo sono calcolati sul server.
- **Roulette europea:** area **Sala +18 → Roulette**. Scelta tra rosso/nero, pari/dispari, 1–18, 19–36 e zero. L'host gira la ruota; anche l'ospite può puntare separatamente dopo aver accettato un invito.
- **Testa o croce:** resta disponibile dalla sala monete con un pulsante dedicato.

## MONETE VIRTUALI: COME FUNZIONANO

Ogni nuovo account riceve **100 monete virtuali** alla prima apertura della sala. Una puntata va da **1 a 25 monete**. Non ci sono pagamenti, acquisti, conversioni in euro, trasferimenti di denaro o premi reali. Il saldo è salvato nel database del server.

Blackjack: vincita normale **2×** la puntata; pareggio **1×**, blackjack naturale **2,5×** arrotondato per difetto. Non sono implementate *split*, *insurance* e *double down*. Roulette europea: le puntate di colore/parità/metà tavolo pagano **2×**; lo zero paga **36×**. Tutti i giochi prevedono una sola manche per tavolo: crea una nuova partita per rigiocare.

## AGGIORNARE SENZA PERDERE I DATI

La nuova installazione parte senza alcun utente predefinito. Se usi una nuova cartella vuota, gli account sono zero finché qualcuno non si registra.

**Se usavi Charvis prima**, chiudi server e client e copia `config` e `data` dalla vecchia installazione nella nuova cartella per conservare i tuoi account, chiavi e chat; la migrazione SQLite aggiunge i tavoli del casinò senza cancellare i dati. **Gli utenti creati in precedenza rimangono** nel vecchio database: non vengono eliminati automaticamente.

**Se vuoi ripartire davvero da zero**, senza recuperare i vecchi utenti, crea una nuova cartella pulita. Non copiare `data` né `config` dalla versione precedente. Puoi conservare la vecchia installazione come backup. Eliminare il database esistente cancella account e messaggi in modo irreversibile.

## STRUTTURA E TEST

- `src/cyberchat/launcher/StartupWindow.java`: controllo esplicito della porta e del server.
- `src/cyberchat/client/ui/LoginPanel.java`: accesso e registrazione.
- `src/cyberchat/client/ui/MainView.java`: chat e presenza di digitazione.
- `src/cyberchat/client/ui/CasinoPage.java`: interfaccia blackjack, roulette e tavoli con amici.
- `src/cyberchat/server/Casino.java` e `sql/casino-v3.sql`: regole server e database dei giochi.
- `src/cyberchat/client/ui/CoinPage.java`: testa o croce (già esistente).
- `docs/SMARTPHONE.md`: telefono e gateway locale.

Per compilare: `ant clean jar`. Per i controlli automatici: `ant test ui-test`. Esiste anche `tests/cyberchat/tests/CasinoTest.java`, che prova due utenti reali via TLS su un database temporaneo. Genera il JAR con `ant clean jar`. Conserva `lib`, `assets`, `web`, `config` e tutto il progetto nella stessa cartella.

## REVISIONE 19 NOVEMBRE 2026 — UTENTI DEMO E GIOCHI GIOCABILI

**Account di prova:** NON vengono creati automaticamente. Per aggiungerli, avvia il server sul PC host, accedi creando il tuo account personale, quindi torna al pannello «Avvia il server» e premi **Crea utenti di prova**. La creazione richiede conferma esplicita e può essere ripetuta senza duplicare i profili.

| Username | Password di prova | Profilo |
| --- | --- | --- |
| `prova_alice` | `password generata a ogni avvio del processo host` | Alice (demo) |
| `prova_bruno` | `password generata a ogni avvio del processo host` | Bruno (demo) |
| `prova_clara` | `password generata a ogni avvio del processo host` | Clara (demo) |

Questi account sono già amici *fra loro* e hanno una breve biografia di esempio. Sono utenti NON amministratori; funzionano realmente con il login sul server locale. **Attenzione:** la password demo viene generata per il processo host; usa gli account esclusivamente in LAN privata e non vanno mai usate su un server esposto a Internet o reti non fidate. I profili demo sono pensati esclusivamente per collaudi nella LAN privata. La creazione richiede la presenza di un account personale, per non attribuire privilegi di amministratore al primo utente demo.

**Due client sullo stesso PC:** dal pannello host premi più volte **Accedi su questo PC** (senza chiudere il server) e accedi con `prova_alice` e `prova_bruno`. Puoi quindi sfidarli in giochi tradizionali o della sala monete. Per sfidarli dall'account personale, aggiungili prima dai contatti e accetta la richiesta dall'account demo.

**Giochi normali:** apri **Giochi**. Troverai tre pulsanti dedicati: **Scacchi vs PC**, **Scopa vs PC**, **Briscola vs PC**. Sono vere partite locali a turni, giocabili immediatamente senza amici o server aggiuntivi (l'accesso a Charvis resta obbligatorio). Il computer risponde automaticamente. Per partite online con amici, usa invece **Sfida un amico** e accetta la sfida sul secondo client.

**Sala +18:** apri **Sala +18**. Scegli **Blackjack** o **Roulette** in alto; premi **Gioca subito a Blackjack** oppure **Gira subito la Roulette** per creare una partita individuale da 5 monete. Sul tavolo, il blackjack offre **Carta/Stai**; la roulette offre **Gira la roulette**. Al termine premi **Gioca ancora** per creare un'altra partita. Puoi anche scegliere puntata e avversario nel modulo personalizzato. **Testa o croce** resta accessibile dalla stessa barra. Ogni account riceve 100 monete virtuali; niente denaro reale, acquisti o riscatti.

**Verifica locale:** `ant test ui-test` compila ed esegue i test TCP/TLS, multiplayer, roulette/blackjack, account di prova, flussi UI e mosse contro PC. Il comando di compilazione produce `dist/Charvis.jar`.
