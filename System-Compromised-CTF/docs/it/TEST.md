# System-Compromised-CTF — Test

[Indice](../../README.md) | [English](../en/TESTING.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Verifica
Ispezione ZIP/XML eseguita: `w:vanish` contiene NEON, proprietà keywords contiene `T1JCSVQ=`; non sono presenti parti VBA nel DOCX. `Challenge.bas` letto staticamente: due confronti e messaggio finale coerenti. Word e VBA non eseguiti. Per ripetere senza macro, apri il file come ZIP e verifica le parti XML. Per il test funzionale facoltativo dell'organizzatore in ambiente predisposto, controllare che input errati vengano respinti, annullamento termini, token corretti restituiscano il messaggio finale. Non dichiarare superato un test runtime non eseguito.
