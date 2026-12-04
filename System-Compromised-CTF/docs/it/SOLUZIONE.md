# System-Compromised-CTF — Soluzione

[Indice](../../README.md) | [English](../en/WALKTHROUGH.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Soluzione statica (senza macro)
1. Leggi Appendice A, controllo A-03. In Word visualizza il testo nascosto tramite le opzioni di visualizzazione; in alternativa apri il DOCX come ZIP e cerca `w:vanish` in `word/document.xml`. Il run riporta `RECOVERY CHANNEL A | TOKEN = NEON`.
2. Leggi Appendice B. Nelle proprietà avanzate, Riepilogo/Parole chiave, oppure in `docProps/core.xml`, trovi `ripristino=T1JCSVQ=`. È Base64.
3. Decodifica con Python standard:
```python
import base64
print(base64.b64decode('T1JCSVQ=').decode('ascii'))
```
Ottieni `ORBIT`.
4. L'organizzatore conferma i token NEON e ORBIT. Analizzando staticamente `Challenge.bas` trovi i due `StrComp` e il messaggio finale `FLAG{SYSTEM_COMPROMISED_WORD_AUDIT}`. Non serve eseguire il modulo. Il DOCX da solo non contiene la procedura di verifica/visualizzazione finale.
I token e la flag sono fittizi, non credenziali di servizi.
