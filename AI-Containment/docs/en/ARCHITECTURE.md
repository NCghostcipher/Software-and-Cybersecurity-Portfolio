# AI-Containment — Architecture

[Index](../../README.en.md) | [Italiano](../it/ARCHITETTURA.md)

**Organizer-only: contains solution details.**

## Flow
```mermaid
flowchart TD
  B[Browser] --> A[Flask app.py]
  A --> T[Telemetry and clues]
  A --> C[Scripted chat]
  A --> R[Restore endpoints]
  R --> S[Signed session cookie]
  S --> F[Status and final flag]
```
`templates/index.html` and `static/` implement the UI; `app.py` handles APIs and state. `unlocked()` reads recovered modules from the signed (not encrypted) Flask session. `restore()` checks codes and prerequisites; `status()` returns the flag only after all three are completed. `chat()` uses keyword conditions and predefined responses, not an AI model. No database or external API.
