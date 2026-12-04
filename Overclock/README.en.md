# Overclock — The Lost System 2.0.3

[Italiano](README.md) | English

## Overview
Web roguelike with rooms, bosses, items, minimap, music and leaderboard. The game runs in the browser; Cloudflare Workers provides leaderboard APIs and D1 stores results.

## Requirements
Node.js with npm and internet access to install Wrangler. A real cloud database is not needed for local development.

## Local startup
From `Overclock`:
```sh
npm install
npm test
npm run db:local
npm run dev
```
Open the local URL printed by Wrangler (usually `http://localhost:8787`). Start a game, explore rooms, try the minimap and check the leaderboard. Test scores stay in the local database.

## Structure
`public/` contains the interface, game, audio and map; `src/worker.js` contains APIs; `schema.sql` initializes D1; `wrangler.jsonc` configures the Worker and binding. For deployment, create your own D1 instance and replace the placeholder ID; configure your own account and consult `PUBBLICAZIONE_ONLINE.md`. Run `npm run db:remote` and `npm run deploy` only against your authorized destination database.

## Verification and limitations
API, schema, UI, map and audio tests passed during the previous review. Real deployment and a complete multiplayer session were not verified. Do not use another account's old IDs or URLs.
