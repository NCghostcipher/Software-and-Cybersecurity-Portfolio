# Double-Layer-v3 — Mitigations

[Index](../../README.en.md) | [Italiano](../it/MITIGAZIONI.md)

**Organizer-only: contains solution details.**

## Mitigations
Do not use classical ciphers or homemade combinations for real data. Use modern authenticated encryption, e.g. AES-GCM via a trusted library, random keys, unique nonces per key, secret management and rotation. Do not expose keys in source. Verify authenticity before accepting plaintext. Combining two weak ciphers does not establish security.
