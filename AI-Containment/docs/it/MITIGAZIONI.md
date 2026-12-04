# AI-Containment — Mitigazioni

[Indice](../../README.md) | [English](../en/MITIGATIONS.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Mitigazioni
Autenticare l'utente e ricavare ruolo e permessi da una sessione affidabile lato server. Applicare ACL a ogni endpoint, negare per default; query e header sono input, non identità. Separare dati diagnostici pubblici da segreti di ripristino. In produzione: HTTPS, cookie Secure/HttpOnly/SameSite, rotazione e revoca sessioni, CSRF, rate limiting, test di autorizzazione. Una firma del cookie non corregge l'accesso ai dati già divulgati. Non pubblicare questa app vulnerabile come servizio reale.
