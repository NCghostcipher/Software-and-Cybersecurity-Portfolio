# System-Compromised-CTF — Installazione

[Indice](../../README.md) | [English](../en/INSTALLATION.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Avvio e perimetro
Apri `TRACCIA_STUDENTI.txt` e `Registro_verifica_archivi.docx` in Word desktop, preferibilmente in VM. Mantieni le protezioni attive. Il DOCX non contiene macro: l'analisi statica è sufficiente per recuperare i due token. Il modulo `Challenge.bas` è separato e riservato all'organizzatore; la funzione `AvviaSimulazione` è una demo manuale in DOCM predisposto dall'organizzatore. Non eseguire macro di documenti sconosciuti. Non è necessario creare o distribuire un documento macro-enabled per analizzare la challenge. In alternativa usa Python standard per leggere il DOCX come ZIP.
