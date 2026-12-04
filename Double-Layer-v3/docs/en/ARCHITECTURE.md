# Double-Layer-v3 — Architecture

[Index](../../README.en.md) | [Italiano](../it/ARCHITETTURA.md)

**Organizer-only: contains solution details.**

## Flow
```mermaid
flowchart LR
 P[Plaintext] --> V[Vigenere] --> T[Column transposition] --> C[Ciphertext]
 C --> U[Inverse transposition] --> W[Inverse Vigenere] --> F[Plaintext and flag]
```
`algoritmi.py` implements `vigenere()`, `column_encrypt()`, `column_decrypt()`. The generator reads `plaintext_originale.txt` and writes `PARTECIPANTI/ciphertext.txt`; the solver reverses operations; `test.py` compares inputs and outputs. Vigenère processes only A–Z and does not advance the key on other characters. Transposition pads with `~`, reads columns in 1-based order and reconstructs by rows.
