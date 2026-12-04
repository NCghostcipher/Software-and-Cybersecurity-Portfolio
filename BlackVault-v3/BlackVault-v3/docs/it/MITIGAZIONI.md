# BlackVault-v3 — Mitigazioni

[Indice](../../README.md) | [English](../en/MITIGATIONS.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Applicazione reale
Usare query parametrizzate e autenticazione verificata server-side; non restituire dettagli SQL al client. Controllare l'autorizzazione su ogni record in base a identità, ruolo e proprietà, indipendentemente da ID e navigazione. robots.txt non è un ACL. Non usare header/identificatori esposti come segreti. Imporre HTTPS, scadenza e revoca delle sessioni, rate limiting, logging privo di segreti. Verificare origine completa e protezione CSRF; non considerare il solo header custom una garanzia. Queste sono raccomandazioni, non patch applicate. Il laboratorio deve restare isolato.
