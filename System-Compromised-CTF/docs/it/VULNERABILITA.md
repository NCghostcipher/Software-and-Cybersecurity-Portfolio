# System-Compromised-CTF — Vulnerabilita

[Indice](../../README.md) | [English](../en/VULNERABILITIES.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Debolezze rappresentate
- Testo nascosto: visibilità a schermo non equivale a rimozione dei dati. `word/document.xml` conserva il testo.
- Metadati: `docProps/core.xml` espone informazioni non visibili nel corpo del documento.
- Base64: codifica reversibile, non cifratura.
- Validazione client-side: token e flag sono leggibili nel modulo VBA; limite di tre tentativi non protegge da analisi statica.
Non è un exploit di Word, né una compromissione, persistenza o macro malware. Il titolo allarmante è parte della narrativa e viene chiarito dalla finestra di simulazione.
