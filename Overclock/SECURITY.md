# Security / Sicurezza

## Scope
Version 2.1.0 is a defense-in-depth update for a public demonstration game. Report vulnerabilities privately to the repository owner (for example via GitHub private vulnerability reporting if enabled). Do not test against a live leaderboard without authorization.

## Trust model / Modello di fiducia
- The browser is untrusted. Server-side scoring and plausibility validation reduce obvious invalid submissions but do not establish authentic play. A competitive leaderboard requires an authoritative server-side simulation or validated deterministic input replay.
- Run IDs act as bearer capabilities; keep them out of URLs, logs and screenshots. Nicknames are not authenticated identities. No account system or personal IP persistence has been added.
- Rate-limit decisions use the Cloudflare-provided connecting IP, not a client-provided X-Forwarded-For header. The aggregate limiter is also per Cloudflare location. Counters are approximate; shared IPs can be throttled. Limits are initial tuning values, not guaranteed maximum requests or spending caps. Monitor analytics and adjust for real usage.
- Cross-site browser POST rejection is not authentication; non-browser clients may omit or forge headers. The API remains publicly reachable.
- Cleanup runs every 15 minutes, deleting at most 500 expired unfinished runs per invocation; bursts or failed cron jobs can create a backlog. Monitor scheduled events. Completed scores, including potentially inaccurate historical scores, are not altered.
- Worker limits do not eliminate request charges, distributed abuse or unbounded historical leaderboard growth. WAF/rate limiting where supported, quota alerts and database monitoring remain useful.

## Deployment hygiene / Igiene del deploy
Keep the actual deployment configuration, database backups, API tokens and account credentials private. Never publish them in the portfolio. `wrangler.production.jsonc` is ignored, but Git ignore rules do not protect files already tracked. Do not overwrite an existing production configuration without reviewing its routes, variables, bindings, account, triggers and database ID.

## Verification / Verifica
Local Node tests exercise API handling with real SQLite and mocked Cloudflare limiters; they do not prove real edge enforcement or validate the deployed version. Verify Wrangler config, npm audit, local development and a browser smoke test before deployment. Cloudflare references:
- https://developers.cloudflare.com/workers/runtime-apis/bindings/rate-limit/
- https://developers.cloudflare.com/d1/best-practices/import-export-data/
