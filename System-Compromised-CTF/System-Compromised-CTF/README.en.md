# System Compromised — Word CTF

[Italiano](README.md) | English

## Overview
Document-analysis lab: a fictional audit document contains clues, and separate VBA source describes a simulation with illustrative dialog boxes.

## Requirements and use
Microsoft Word desktop in an authorized lab VM; a text editor for inspecting VBA source. Extract the ZIP, read `TRACCIA_STUDENTI.txt` and open `Registro_verifica_archivi.docx` with normal Word protections enabled. The distributed document contains no macros. `Challenge.bas` can be inspected as text; the demonstration function `AvviaSimulazione` is designed for manual execution in the organizer's lab. There is no need to enable macros globally, disable protections or execute system commands to analyze the materials.

## Structure and limitations
DOCX, VBA source and brief are separate. Tokens are fictional. Word was not available for runtime verification; this is neither a real compromise nor a document intended to trick third parties into enabling macros.

Previous guide (historical reference; follow this guide if instructions differ): [README.original.md](README.original.md).

## Technical documentation (organizer)

These guides contain spoilers. Do not distribute this repository during an active competition; use player materials only. Vulnerabilities are educational. Design rationale is reconstructed from source.

- [Installation](docs/en/INSTALLATION.md)
- [Architecture](docs/en/ARCHITECTURE.md)
- [Vulnerabilities](docs/en/VULNERABILITIES.md)
- [Design](docs/en/DESIGN.md)
- [Walkthrough](docs/en/WALKTHROUGH.md)
- [Mitigations](docs/en/MITIGATIONS.md)
- [Testing](docs/en/TESTING.md)
