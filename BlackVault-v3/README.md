# BlackVault V3

Italiano | [English](README.en.md)

## Panoramica
CTF web didattica con sequenza di controlli e indizi, progettata per un laboratorio isolato.

## Requisiti e avvio locale
Docker con Compose; l’immagine include PHP 8.3 e Apache.
1. Estrarre lo ZIP ed entrare nella cartella `BlackVault-v3`.
2. Copiare `.env.example` in `.env` (con un editor o il file manager). Inserire i propri valori di laboratorio: `CTF_SECRET` (almeno 32 caratteri casuali), `ENTRY_CODE` (almeno 16) e `CTF_FLAG` (almeno 14, solo di esercitazione). Non condividere il file `.env`.
3. Eseguire `docker compose up --build` e aprire `http://127.0.0.1:8094/`. La porta è associata soltanto a loopback.
4. Leggere la traccia, provare l’interfaccia e, al termine, eseguire `docker compose down`.

## Struttura
`public/` contiene l’interfaccia; `private/engine.php` gestisce la logica della sfida; `TRACCIA_GIOCATORI.txt` contiene la traccia.

## Verifica e limiti
Sintassi PHP verificata; container non collaudato. La traccia e il codice contengono elementi didattici della sfida; non distribuire il sorgente durante una gara attiva.
Solo in ambiente autorizzato e isolato; non esporre pubblicamente il laboratorio o collegarlo a dati reali. I valori necessari sono scelti localmente e non sono inclusi nella repository.

Guida precedente (riferimento storico, in caso di differenze seguire questa guida): [README.original.md](README.original.md).

## Documentazione tecnica (organizzatore)

Le guide contengono spoiler. Non distribuire questa repository durante una gara attiva; usare solo i materiali partecipanti. Le vulnerabilità sono didattiche. Le motivazioni di design sono ricostruite dal sorgente.

- [Installazione](docs/it/INSTALLAZIONE.md)
- [Architettura](docs/it/ARCHITETTURA.md)
- [Vulnerabilita](docs/it/VULNERABILITA.md)
- [Progettazione](docs/it/PROGETTAZIONE.md)
- [Soluzione](docs/it/SOLUZIONE.md)
- [Mitigazioni](docs/it/MITIGAZIONI.md)
- [Test](docs/it/TEST.md)
