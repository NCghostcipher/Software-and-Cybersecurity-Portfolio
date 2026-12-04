# Overclock — The Lost System 2.1.0

[Italiano](README.md) | English

A web roguelike with combat, random rooms, alternating bosses, items, minimap, music, pause menu and shared leaderboard. The browser runs the game; Cloudflare Workers serves the APIs and D1 stores results.

## Local setup (Windows)
Node.js 22.13+ with npm and internet access to install Wrangler. Use `npm.cmd` if PowerShell blocks npm.ps1.

```powershell
npm.cmd install
npm.cmd audit
npm.cmd test
npm.cmd run db:local
npm.cmd run dev
```
Open the local address printed by Wrangler. Local development and tests do not require the production database. Do not use the production configuration for `dev`.

## Security Update 2.1
- Cloudflare rate-limit bindings for game creation, other API calls and aggregate traffic before D1 queries; fail closed if bindings are missing.
- Streaming byte limit on JSON bodies, MIME and UTF-8 validation, and rejection of cross-site browser POSTs.
- Double-UUID game tokens, timing and gameplay plausibility checks, atomic single submission.
- Scheduled bounded cleanup of expired unfinished games; completed scores are preserved.
- Async error handling with generic responses and no logging of request bodies or game tokens.
- Separate production configuration excluded from Git.

**Limitations:** the browser remains responsible for game simulation. The leaderboard is for demonstration, not certified tournament results; plausibility checks cannot prove authentic gameplay. Rate limits are approximate per Cloudflare location, and users behind shared NAT share an IP allowance. They do not prevent all abuse or quota consumption. See [SECURITY.md](SECURITY.md).

## Structure
`public/` — game, interface, audio and map; `src/worker.js` — APIs; `schema.sql` — existing D1 schema; `wrangler.jsonc` — public/local configuration with placeholder ID; `test-*.mjs` — tests.

## Existing deployment
Follow [PUBBLICAZIONE_ONLINE.md](PUBBLICAZIONE_ONLINE.md). Reuse the existing Worker and D1 database to preserve the website and scores. No migration from 2.0.3 is required; do not run `db:remote` for this update. Keep a private backup before deployment.

## Verification
See [TEST_E_CONTROLLI.md](TEST_E_CONTROLLI.md). SQLite and mocked Cloudflare bindings were tested; real deployment, full browser gameplay and resolved dependency auditing were not performed.
