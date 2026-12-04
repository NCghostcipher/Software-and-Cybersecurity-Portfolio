# AI-Containment — Walkthrough

[Index](../../README.en.md) | [Italiano](../it/SOLUZIONE.md)

**Organizer-only: contains solution details.**

## Local walkthrough
Use a browser and developer tools only on the 127.0.0.1:8091 instance. Keep one session.
1. Read `/robots.txt`, `/api/telemetry` and the chat hints. Diagnostics distinguish guest from engineer.
2. Compare `/api/diagnostics?level=guest` and `/api/diagnostics?level=engineer`: the latter contains `restore_code`. Enter the value into the coolant UI. The corresponding API is `POST /api/restore/coolant` with JSON `code`.
3. Read `/api/maintenance/report`: it returns 403 and an header hint. Repeat the GET in the lab HTTP client with `X-Operator-Mode: maintenance`; read `relay_reset`. Enter it in the relay UI or make the local request using DevTools while preserving the session cookie.
4. After relay, compare `/api/audit?view=public` and `/api/audit?view=internal`. The second view contains `override_code`; enter it into core.
5. The UI or `/api/status` displays 3/3 and the locally configured flag. `POST /api/restart` resets the session. Wrong code → 403; wrong order → 409. Never use these values against other services.
