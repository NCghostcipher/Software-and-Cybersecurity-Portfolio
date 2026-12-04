# System-Compromised-CTF — Architettura

[Indice](../../README.md) | [English](../en/ARCHITECTURE.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Architettura
```mermaid
flowchart TD
 D[DOCX] --> A[word/document.xml hidden text]
 D --> B[docProps/core.xml keywords]
 A --> T[Token A]
 B --> U[Base64 decode: token B]
 T --> V[VBA validation simulation]
 U --> V
 V --> F[Final message]
```
Il DOCX è un contenitore OOXML. La proprietà `w:vanish` nasconde un run di testo; `cp:keywords` conserva il secondo indizio. `Challenge.bas` usa MsgBox, InputBox, StrComp, cicli di tre tentativi e uscita controllata. Non accede al filesystem, non lancia shell e non contatta la rete secondo il sorgente esaminato. Il DOCX non esegue il modulo.
