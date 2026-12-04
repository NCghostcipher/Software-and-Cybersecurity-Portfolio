# BlackVault-v3 — Vulnerabilita

[Indice](../../README.md) | [English](../en/VULNERABILITIES.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Debolezze rappresentate
| Concetto | Evidenza nel sorgente | Natura |
|---|---|---|
| Enumerazione | `handle_special`, robots.txt | Indizio pubblico, non controllo accessi |
| SQL injection / bypass | `sql_like`, `/api/auth`, `/api/search` | Simulazione: regex, nessuna query SQL |
| Divulgazione | `/api/audit/events` | Identificatore di riconciliazione in header |
| IDOR/BOLA | `handle_document` | Simulazione di accesso per ID numerico senza controllo proprietario, vincolata allo stato |
| Workflow trust | `/api/retention` | Sigillo fittizio come prova di avanzamento |
Il messaggio SQLSTATE è costruito dal programma. Non si può concludere che esistano tabelle o un DB estraibile. Il cookie autenticato non è il bersaglio previsto. Un eventuale problema reale di replay del cookie o assenza di rate limit va distinto dal percorso di gioco.
