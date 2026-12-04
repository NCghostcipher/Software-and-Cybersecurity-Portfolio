# AI-Containment — Vulnerabilita

[Indice](../../README.md) | [English](../en/VULNERABILITIES.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Analisi delle vulnerabilità intenzionali
| Funzione | Debolezza | Effetto |
|---|---|---|
| `diagnostics()` | parametro `level` controllato dal client usato come ruolo | divulga codice coolant |
| `maintenance_report()` | header `X-Operator-Mode` usato come autorizzazione | divulga codice relay |
| `audit()` | parametro `view` seleziona dati riservati senza ACL | divulga codice core |
| `robots()` | percorsi elencati pubblicamente | discovery |
Le prime tre sono esempi di broken access control/information disclosure effettivamente presenti nel laboratorio. Non si tratta di prompt injection, SQL injection o attacco alla firma della sessione. I codici sono costanti fittizie di gioco, non credenziali reali. `restore()` controlla l'ordine server-side, ma l'accesso ai codici è volutamente debole.
