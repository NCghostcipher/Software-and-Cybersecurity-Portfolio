# Overclock 2.1.0 — Test e controlli / Test results

## Eseguiti / Executed
`npm test` con Node v22.16.0, SQLite in memoria reale e interfaccia D1 simulata; nessun servizio remoto contattato dai test.

| Suite | Esito / Result |
|---|---|
| API (rotazione boss, classifica, punteggio, doppio invio, abbandono) | PASS |
| Schema SQL (idempotenza, conservazione punteggi) | PASS |
| Coerenza UI statica | PASS |
| Minimappa | PASS |
| Audio (file MP3 e riferimenti) | PASS |
| Security: 27 verifiche aggiuntive / additional checks | PASS |

I test di sicurezza verificano limitatori prima del DB, assenza binding, origine, tipo/limite JSON, stream, UTF-8, metodi, errori asincroni, token, plausibilità, doppio invio, scadenza, cancellazione a lotti e conservazione dei risultati.

The security tests use mocked rate limiter responses; they do not exercise actual Cloudflare edge counters. The database schema is unchanged from 2.0.3. No production data was accessed or changed.

## Non eseguiti / Not executed
- Real Wrangler/Miniflare integration and cron execution on Cloudflare.
- Live deployment or live attack simulation.
- Complete interactive browser gameplay, fullscreen or audio playback.
- Resolved dependency vulnerability audit (`npm audit`), since a verified lockfile and installed dependencies are not included. Generate it on the target machine and review before deploying.

See `test-security.mjs` for reproducible checks. Run `npm.cmd test` on Windows. The version is not a guarantee of production security.
