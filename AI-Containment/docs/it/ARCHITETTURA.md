# AI-Containment — Architettura

[Indice](../../README.md) | [English](../en/ARCHITECTURE.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Flusso
```mermaid
flowchart TD
  B[Browser] --> A[Flask app.py]
  A --> T[Telemetry and clues]
  A --> C[Scripted chat]
  A --> R[Restore endpoints]
  R --> S[Signed session cookie]
  S --> F[Status and final flag]
```
`templates/index.html` e `static/` realizzano la UI; `app.py` gestisce API e stato. `unlocked()` estrae i moduli recuperati dalla sessione Flask firmata (non cifrata). `restore()` verifica codice e prerequisiti; `status()` restituisce la flag solo se tutti e tre sono completati. `chat()` usa condizioni sulle parole del messaggio e risposte predefinite, non un modello AI. Nessun DB o API esterna.
