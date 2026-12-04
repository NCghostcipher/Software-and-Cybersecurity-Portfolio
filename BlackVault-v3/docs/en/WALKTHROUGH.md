# BlackVault-v3 — Walkthrough

[Index](../../README.en.md) | [Italiano](../it/SOLUZIONE.md)

**Organizer-only: contains solution details.**

## Walkthrough — authorized local instance only
1. Enter the organizer's chosen invitation code. Keep the same browser: state lives in its cookie.
2. Open `/robots.txt`; it reveals `/staff/auth-bridge`. Visit that page after robots: state moves from 0 to 1.
3. In the authentication form, use a fictional username and try a single quote in the password field: the simulated parser returns SQLSTATE. The teaching pattern recognized by `sql_like()` is `' OR 1=1 --`. Enter it in the form; state 2 opens `/office`. This is not actual SQL injection.
4. Open the audit log, click refresh and inspect `/api/audit/events` under Network → Headers: `X-Vault-Trace`. Copy its value into the reconciliation field. The server also requires the log to have been read; state 3.
5. In archive search, repeat the simulated parser analysis and enter the teaching pattern from step 3. Records 341 and 352 appear; state 4.
6. Read 341: it contains reference 864 and a note about missing ownership checks. In the same session visit `/office/document?id=864`. The restricted record displays a seal; state 5. This record cannot be opened before 341.
7. Copy the displayed seal into digital retention. After validation (state 6), export displays the organizer-configured flag. It is not stored in this guide. Logout resets state.
For 403/404 check sequence and session; 401 indicates simulated authentication failure. Do not apply this procedure outside the lab.
