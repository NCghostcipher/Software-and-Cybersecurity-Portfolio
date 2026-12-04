# Overclock — The Lost System 2.0.3

Italiano | [English](README.en.md)

## Panoramica
Roguelike web con stanze, boss, oggetti, minimappa, musica e classifica. Il browser esegue il gioco; Cloudflare Workers espone le API della classifica e D1 memorizza i risultati.

## Requisiti
Node.js con npm e accesso a Internet per scaricare Wrangler. Per il solo sviluppo locale non occorre un database cloud reale.

## Avvio locale
Dalla cartella `Overclock`:
```sh
npm install
npm test
npm run db:local
npm run dev
```
Aprire l'URL locale indicato da Wrangler (normalmente `http://localhost:8787`). Avviare una partita, esplorare le stanze, provare la minimappa e verificare la classifica. I risultati di prova restano nel database locale.

## Struttura
`public/` contiene interfaccia, gioco, audio e mappa; `src/worker.js` contiene le API; `schema.sql` inizializza D1; `wrangler.jsonc` configura Worker e binding. Per pubblicare, creare una propria istanza D1 e sostituire l'ID segnaposto; configurare il proprio account e seguire `PUBBLICAZIONE_ONLINE.md`, usando i comandi `npm run db:remote` e `npm run deploy` solo sul database di destinazione autorizzato.

## Verifica e limiti
I test API, schema, UI, mappa e audio sono passati nella revisione precedente. Il deploy reale e la sessione multiplayer completa non sono stati verificati. Non usare vecchi ID o URL di account altrui.
