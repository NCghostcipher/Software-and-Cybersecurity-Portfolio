# Overclock — The Lost System 2.1.0

Italiano | [English](README.en.md)

Roguelike web con combattimento, stanze casuali, due boss a rotazione, oggetti, minimappa, musica, pausa e classifica condivisa. Il browser esegue il gioco; Cloudflare Workers gestisce le API e D1 conserva i risultati.

## Avvio locale (Windows)
Node.js 22.13+ con npm e accesso alla rete per Wrangler. Usare `npm.cmd` se PowerShell blocca npm.ps1.

```powershell
npm.cmd install
npm.cmd audit
npm.cmd test
npm.cmd run db:local
npm.cmd run dev
```
Aprire l'indirizzo locale stampato da Wrangler. I test e lo sviluppo locale non richiedono il database operativo. Non usare il file di configurazione di produzione per `dev`.

## Security Update 2.1
- Limitatori Cloudflare per creazione partita, altre API e traffico complessivo, prima delle query D1; senza binding il servizio rifiuta le richieste.
- Corpo JSON limitato in byte durante la lettura, tipo MIME e UTF-8 controllati; rifiuto delle richieste POST cross-site del browser.
- Token di partita con formato UUID doppio, controlli di durata e di plausibilità coerenti con il gioco, invio atomico e non duplicabile.
- Pulizia programmata di sole partite aperte scadute, in piccoli lotti; punteggi conclusi conservati.
- Errori asincroni gestiti e risposte generiche, senza registrare token o corpi delle richieste.
- Configurazione di produzione separata e ignorata da Git.

**Limiti:** il client rimane responsabile della simulazione. La classifica è dimostrativa, non certificata per tornei; i controlli di plausibilità non provano che una partita sia avvenuta davvero. I limitatori sono approssimativi, per località Cloudflare, e gli utenti dietro NAT condividono il limite per IP. Non impediscono tutti gli abusi o i consumi di quota. Vedere [SECURITY.md](SECURITY.md).

## Struttura
`public/` — interfaccia, gioco, audio e mappa; `src/worker.js` — API; `schema.sql` — schema D1 esistente; `wrangler.jsonc` — configurazione locale/pubblica con ID segnaposto; `test-*.mjs` — test.

## Aggiornamento del sito esistente
Seguire [PUBBLICAZIONE_ONLINE.md](PUBBLICAZIONE_ONLINE.md). Non creare un nuovo Worker o database se si vuole mantenere lo stesso sito. Il database non richiede una migrazione da 2.0.3; non usare `db:remote` per questo aggiornamento. Prima del deploy salvare un backup privato.

## Verifiche
Vedere [TEST_E_CONTROLLI.md](TEST_E_CONTROLLI.md). Test SQLite e mock dei binding Cloudflare eseguiti; non è stato eseguito un deploy reale, un test browser completo o un audit delle dipendenze risolte.
