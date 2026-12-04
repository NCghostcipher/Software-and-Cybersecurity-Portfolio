# System-Compromised-CTF — Vulnerabilities

[Index](../../README.en.md) | [Italiano](../it/VULNERABILITA.md)

**Organizer-only: contains solution details.**

## Represented weaknesses
- Hidden text: screen visibility is not data removal. `word/document.xml` retains the text.
- Metadata: `docProps/core.xml` exposes information not visible in the document body.
- Base64: reversible encoding, not encryption.
- Client-side validation: tokens and flag are readable in VBA; a three-attempt limit does not prevent static analysis.
This is not a Word exploit, compromise, persistence or macro malware. The alarming title is narrative and the simulation dialog clarifies it.
