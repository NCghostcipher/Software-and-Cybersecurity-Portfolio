# Double Layer V3 — Easy

[Italiano](README.md) | English

## Overview
Educational cryptography challenge using two classical ciphers, Vigenère and columnar transposition. Narrative clues guide the reasoning; no server is needed.

## Requirements and use
Python 3 (standard library only) and a text editor. Participants read `PARTECIPANTI/TRACCIA.txt` and analyze `PARTECIPANTI/ciphertext.txt`. Organizers have generation and validation scripts in `ORGANIZZATORE_PRIVATO/` and can run `python test.py` from that folder to check data consistency. On Windows, `py` may be used instead of `python`.

## Structure and limitations
`PARTECIPANTI/` contains only player materials; `ORGANIZZATORE_PRIVATO/` contains solutions and educational parameters. Do not distribute the latter during a contest. These are not real service keys. Python syntax was checked in the previous review; these ciphers are not suitable for real-world cryptographic security.

## Technical documentation (organizer)

These guides contain spoilers. Do not distribute this repository during an active competition; use player materials only. Vulnerabilities are educational. Design rationale is reconstructed from source.

- [Installation](docs/en/INSTALLATION.md)
- [Architecture](docs/en/ARCHITECTURE.md)
- [Vulnerabilities](docs/en/VULNERABILITIES.md)
- [Design](docs/en/DESIGN.md)
- [Walkthrough](docs/en/WALKTHROUGH.md)
- [Mitigations](docs/en/MITIGATIONS.md)
- [Testing](docs/en/TESTING.md)
