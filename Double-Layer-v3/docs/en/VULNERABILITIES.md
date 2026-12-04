# Double-Layer-v3 — Vulnerabilities

[Index](../../README.en.md) | [Italiano](../it/VULNERABILITA.md)

**Organizer-only: contains solution details.**

## Cryptographic weaknesses
Vigenère is a polyalphabetic substitution with a repeated key; it provides no modern security. Transposition changes positions, not symbol values, and preserves frequencies. The brief makes both keys recoverable: there is no robust secret. No statistical attack or brute force is required in this edition. Padding via `rstrip('~')` is ambiguous if original text ends in `~`; the intended message does not. No ciphertext authentication.
