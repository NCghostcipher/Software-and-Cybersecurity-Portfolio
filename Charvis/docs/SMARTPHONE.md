# Charvis sul telefono

Il telefono usa il profilo aperto sul computer. La schermata iniziale mostra il codice di collegamento. Dopo l’associazione si apre l’elenco dei messaggi. **Scrivi** apre una conversazione con un amico già accettato. Dentro una chat ci sono il testo, l’invio e i comandi **Audio** e **Video**. La freccia in alto o uno scorrimento dal margine sinistro riaprono l’elenco. **Aspetto** regola dimensioni, contrasto e movimento.

## Prima connessione sulla stessa rete

1. Collega PC e telefono allo stesso Wi-Fi. Avvia Charvis sul computer e accedi al profilo. Premi **Telefono** e annota l’indirizzo e il codice monouso mostrati.
2. Per utilizzare microfono e videocamera, il browser richiede una connessione attendibile. Con la configurazione automatica Charvis mostra sul PC il percorso del certificato pubblico **Charvis-CA.crt**. Trasferisci sul tuo dispositivo questo certificato della tua installazione. Nelle impostazioni del sistema importa la CA come attendibile. Su iOS, dopo aver installato il profilo, abilita anche la fiducia completa per quella CA. Nei dispositivi gestiti la configurazione può essere affidata all’amministratore. È supportato anche un certificato HTTPS già attendibile del gestore della rete.
3. Apri l’indirizzo esatto indicato sul PC e inserisci il codice entro tre minuti. È monouso. Se Charvis ha scelto una porta alternativa, l’indirizzo mostrato la contiene già.
4. Apri una conversazione o premi **Scrivi**. Per provare una chiamata usa due account distinti. Il telefono associato riceve le chiamate del proprio profilo mentre la sessione è attiva. **Esci** scollega quel telefono. **Telefono → Scollega tutti** sul PC invalida le associazioni del profilo.
5. In una chiamata audio puoi attivare e spegnere la videocamera. Ricevi anche lo schermo condiviso dal PC. Il pulsante di trasmissione schermo appare nei browser che espongono la relativa API. Il browser presenta la scelta della sorgente.

## Impostazioni del client

| Proprietà in `config/client.properties` | Uso |
| --- | --- |
| `companion.bind`, `companion.address` | Interfaccia di ascolto e IP mostrato al telefono. Per un PC con più schede indica l’IP LAN effettivo. |
| `companion.port` | Porta HTTPS preferita, normalmente 8443. Ogni profilo aperto mostra il proprio indirizzo. |
| `companion.events.port` | Porta WSS degli aggiornamenti. Il valore 0 ne sceglie una libera. Per un firewall gestito usa una porta autorizzata. |
| `companion.keystore`, `companion.hostname` | Certificato PKCS12 e nome del gestore. La password si legge dalla variabile `CHARVIS_WEB_TLS_PASSWORD`. |
| `media.stun`, `media.turn` | Configurazione ICE opzionale per le chiamate. Le credenziali TURN sono `media.turn.username` e `media.turn.password`. |

Il PIN di stanza nel selettore Java riguarda il collegamento tra computer. Per il telefono si usa il codice personale di associazione. Per mantenere attive le chiamate, tieni aperto il profilo sul computer e la pagina sul telefono. Il supporto alle notifiche di chiamata a browser chiuso dipende da un servizio push, che questa applicazione locale non implementa.

Se i messaggi arrivano ma audio o video non partono, controlla i permessi del sito, l’attendibilità di HTTPS e la connettività ICE tra i dispositivi. Il segnale di chiamata passa dal server. L’audio e il video usano una connessione WebRTC distinta. [Specifiche WebRTC](https://www.w3.org/TR/webrtc/) · [Screen Capture](https://www.w3.org/TR/screen-capture/)
