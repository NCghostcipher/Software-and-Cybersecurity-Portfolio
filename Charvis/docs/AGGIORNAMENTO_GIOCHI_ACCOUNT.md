# Charvis — revisione account di prova e giochi

## Account di prova

Dal pannello **Avvia il server**, dopo avere creato un account personale, usa **Crea utenti di prova**. Appare una finestra di conferma con username e password. Account disponibili:

- `prova_alice` — `password generata a ogni avvio del processo host`
- `prova_bruno` — `password generata a ogni avvio del processo host`
- `prova_clara` — `password generata a ogni avvio del processo host`

Gli utenti non sono preinstallati: la loro creazione è facoltativa e non modifica gli account personali. I tre profili demo hanno biografia e amicizia reciproca, per poter provare chat, social, scacchi, scopa, briscola, testa o croce, blackjack e roulette con due client.

**Sicurezza:** le password di esempio sono pubbliche e soltanto per un laboratorio in rete privata. Non abilitare questi account su servizi esposti a Internet. Gli account demo non sono amministratori.

## Giocare senza un secondo computer

Dal pannello host puoi premere **Accedi su questo PC** più volte per aprire due client. Inserisci credenziali distinte, ad esempio `prova_alice` e `prova_bruno`. I due utenti demo sono già contatti accettati e possono sfidarsi.

## Giochi da tavolo

In **Giochi** sono disponibili tre modalità immediate contro computer: **Scacchi vs PC**, **Scopa vs PC**, **Briscola vs PC**. Le mosse usano le stesse regole dei giochi multigiocatore, con risposta del computer a ogni turno. Puoi ricominciare la partita. Per il multigiocatore scegli invece un amico e attendi l'accettazione.

## Sala +18: monete fittizie

**Blackjack:** premi **Gioca subito a Blackjack**, poi **Carta** o **Stai**. Al termine visualizzi carte e risultato e puoi premere **Gioca ancora**.

**Roulette:** scegli la scheda **Roulette** e premi **Gira subito la Roulette** per creare una partita da 5 monete su rosso, quindi **Gira la roulette** sul tavolo. È disponibile anche una puntata personalizzata in modalità singola o con un amico.

**Testa o croce** si raggiunge dalla barra della Sala +18. Ogni account riceve 100 monete virtuali; non sono usabili, riscattabili o acquistabili con denaro reale.

## Collaudo

`ant test ui-test` superato, incluso login demo reale via TLS, scacchi multiplayer, roulette tra demo, blackjack e roulette in modalità singola da UI, prima mossa contro il computer per tutti e tre i giochi. Il test di cattura multimediale nativa su un server privo di webcam non è incluso in questo risultato.
