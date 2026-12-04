# Double-Layer-v3 — Architettura

[Indice](../../README.md) | [English](../en/ARCHITECTURE.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Flusso
```mermaid
flowchart LR
 P[Plaintext] --> V[Vigenere] --> T[Column transposition] --> C[Ciphertext]
 C --> U[Inverse transposition] --> W[Inverse Vigenere] --> F[Plaintext and flag]
```
`algoritmi.py` implementa `vigenere()`, `column_encrypt()`, `column_decrypt()`. Il generatore legge `plaintext_originale.txt` e scrive `PARTECIPANTI/ciphertext.txt`; il solver inverte le operazioni; `test.py` confronta input e output. Vigenère usa solo A–Z e non avanza la chiave su altri caratteri. Trasposizione: completa con `~`, legge le colonne nell'ordine a base 1 e ricostruisce per righe.
