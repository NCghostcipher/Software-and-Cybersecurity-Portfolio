# BlackVault-v3 — Architecture

[Index](../../README.en.md) | [Italiano](../it/ARCHITETTURA.md)

**Organizer-only: contains solution details.**

## Components and flow
```mermaid
flowchart TD
  B[Browser] --> J[public/assets/app.js]
  J --> P[public/index.php]
  P --> E[private/engine.php]
  E --> S[AES-256-GCM cookie]
  E --> F[Flag from environment]
```
`public/router.php` forwards requests to the front controller in local PHP mode. `handle_special()` handles APIs and clues; `handle_document()` handles fictional records. `transition()` checks the current state; `encode_state()` encrypts and authenticates JSON with a 12-byte nonce and tag; `decode_state()` checks format, expiry and state range. TTL is 12 hours. There is no SQL database. The UI sends JSON and `X-BV-Action: 1` for POST actions. States 0–6 live in a cookie, not a user table.
