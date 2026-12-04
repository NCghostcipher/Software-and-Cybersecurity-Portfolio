# AI-Containment — Soluzione

[Indice](../../README.md) | [English](../en/WALKTHROUGH.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Walkthrough locale
Usa il browser e gli strumenti di sviluppo sulla sola istanza 127.0.0.1:8091. Mantieni una sola sessione.
1. Leggi `/robots.txt`, `/api/telemetry` e i suggerimenti della chat. Le diagnostiche distinguono guest da engineer.
2. Confronta `/api/diagnostics?level=guest` e `/api/diagnostics?level=engineer`: nella seconda risposta appare `restore_code`. Inserisci il valore nella UI del modulo coolant. L'API corrispondente è `POST /api/restore/coolant` con JSON `code`.
3. Leggi `/api/maintenance/report`: risposta 403 e indizio sull'header. Nel client HTTP di laboratorio ripeti la GET con `X-Operator-Mode: maintenance`; leggi `relay_reset`. Inseriscilo nella UI relay, oppure effettua la richiesta locale con DevTools mantenendo il cookie della sessione.
4. Dopo relay, confronta `/api/audit?view=public` e `/api/audit?view=internal`. La seconda vista contiene `override_code`; inseriscilo nel modulo core.
5. La UI o `/api/status` mostra 3/3 e la flag configurata localmente. `POST /api/restart` azzera la sessione. Codice errato → 403; ordine errato → 409. Non tentare di accedere ad altri servizi con questi valori.
