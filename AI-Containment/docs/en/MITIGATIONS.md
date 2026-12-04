# AI-Containment — Mitigations

[Index](../../README.en.md) | [Italiano](../it/MITIGAZIONI.md)

**Organizer-only: contains solution details.**

## Mitigations
Authenticate the user and derive roles and permissions from trustworthy server-side session data. Enforce ACLs on each endpoint, deny by default; query parameters and headers are inputs, not identity. Separate public diagnostics from recovery secrets. In production: HTTPS, Secure/HttpOnly/SameSite cookies, session rotation/revocation, CSRF, rate limits and authorization tests. Cookie signing does not fix access to already-disclosed data. Never publish this vulnerable app as a real service.
