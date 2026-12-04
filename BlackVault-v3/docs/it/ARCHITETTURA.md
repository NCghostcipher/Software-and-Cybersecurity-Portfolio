# BlackVault-v3 — Architettura

[Indice](../../README.md) | [English](../en/ARCHITECTURE.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Componenti e flusso
```mermaid
flowchart TD
  B[Browser] --> J[public/assets/app.js]
  J --> P[public/index.php]
  P --> E[private/engine.php]
  E --> S[Cookie AES-256-GCM]
  E --> F[Flag da ambiente]
```
`public/router.php` inoltra le richieste al front controller nell'avvio PHP locale. `handle_special()` gestisce API e indizi; `handle_document()` gestisce i fascicoli fittizi. `transition()` verifica lo stato corrente; `encode_state()` cifra e autentica JSON con nonce di 12 byte e tag, `decode_state()` verifica formato, scadenza e range dello stato. TTL 12 ore. Non esiste un database SQL. La UI carica le API con JSON e `X-BV-Action: 1` per i POST. Gli stati 0–6 sono conservati nel cookie, non in una tabella utenti.
