# System-Compromised-CTF — Architecture

[Index](../../README.en.md) | [Italiano](../it/ARCHITETTURA.md)

**Organizer-only: contains solution details.**

## Architecture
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
DOCX is an OOXML container. `w:vanish` hides a text run; `cp:keywords` stores the second clue. `Challenge.bas` uses MsgBox, InputBox, StrComp, three-attempt loops and controlled exits. The reviewed source does not access the filesystem, launch shells or contact the network. The DOCX does not execute this module.
