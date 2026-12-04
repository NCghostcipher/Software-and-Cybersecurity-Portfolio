# BlackVault-v3 — Mitigations

[Index](../../README.en.md) | [Italiano](../it/MITIGAZIONI.md)

**Organizer-only: contains solution details.**

## Real application
Use parameterized queries and server-verified authentication; never return SQL details to clients. Authorize every record against identity, role and ownership regardless of ID or navigation. robots.txt is not an ACL. Do not treat exposed headers/identifiers as secrets. Enforce HTTPS, session expiry and revocation, rate limiting and secret-free logging. Verify the complete origin and CSRF protection; a custom header alone is not a guarantee. These are recommendations, not applied patches. Keep the lab isolated.
