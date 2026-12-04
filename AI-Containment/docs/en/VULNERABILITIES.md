# AI-Containment — Vulnerabilities

[Index](../../README.en.md) | [Italiano](../it/VULNERABILITA.md)

**Organizer-only: contains solution details.**

## Intentional vulnerability analysis
| Function | Weakness | Effect |
|---|---|---|
| `diagnostics()` | client-controlled `level` used as role | discloses coolant code |
| `maintenance_report()` | `X-Operator-Mode` header treated as authorization | discloses relay code |
| `audit()` | `view` parameter selects restricted data without ACL | discloses core code |
| `robots()` | public path listing | discovery |
The first three are actual broken access control/information disclosure examples within the lab. This is not prompt injection, SQL injection or a session-signature attack. Codes are fictional game constants, not real credentials. `restore()` enforces order server-side, but access to the codes is deliberately weak.
