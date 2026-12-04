# Double-Layer-v3 — Vulnerabilita

[Indice](../../README.md) | [English](../en/VULNERABILITIES.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Debolezze crittografiche
Cifrario di Vigenère: sostituzione polialfabetica con chiave ripetuta; non offre sicurezza moderna. La trasposizione cambia posizione, non valore dei simboli e conserva le frequenze. La traccia rende determinabili entrambe le chiavi: non c'è segreto robusto. Non serve attacco statistico né brute force per questa edizione. Il padding `rstrip('~')` è ambiguo se il testo originale termina con `~`; qui il messaggio previsto non termina così. Nessuna autenticazione del ciphertext.
