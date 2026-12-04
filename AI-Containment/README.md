# AI Containment

Italiano | [English](README.en.md)

## Panoramica
Simulazione CTF di un laboratorio fittizio, con interfaccia web, stati di gioco e assistente a risposte predefinite. Non è un sistema AI reale.

## Requisiti e avvio locale
Docker con Compose; in alternativa Python 3 e Flask (`requirements.txt`).
1. Estrarre lo ZIP ed entrare nella cartella `AI-Containment`.
2. Copiare `.env.example` in `.env` (con un editor o il file manager). Inserire i propri valori di laboratorio: `AI_SESSION_SECRET` (valore casuale lungo almeno 32 caratteri) e `AI_CTF_FLAG` (flag di esercitazione scelta dall’organizzatore). Non condividere il file `.env`.
3. Eseguire `docker compose up --build` e aprire `http://127.0.0.1:8091/`. La porta è associata soltanto a loopback.
4. Leggere la traccia, provare l’interfaccia e, al termine, eseguire `docker compose down`.

## Struttura
`app.py` gestisce Flask, sessioni e stato; `templates/` e `static/` contengono l’interfaccia.

## Verifica e limiti
Sintassi Python verificata; test runtime non completati per mancanza di Flask. Per avvio senza Docker, installare le dipendenze in un ambiente virtuale con `python -m pip install -r requirements.txt`, impostare le stesse variabili nel terminale e avviare `python app.py`.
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
