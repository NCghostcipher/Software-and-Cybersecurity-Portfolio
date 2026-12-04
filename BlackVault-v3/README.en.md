# BlackVault V3

[Italiano](README.md) | English

## Overview
Educational web CTF with a sequence of checks and clues, intended for an isolated lab.

## Requirements and local startup
Docker with Compose; the image includes PHP 8.3 and Apache.
1. Extract the ZIP and enter `BlackVault-v3`.
2. Copy `.env.example` to `.env` using an editor or file manager. Set your own lab values: `CTF_SECRET` (at least 32 random characters), `ENTRY_CODE` (at least 16) and `CTF_FLAG` (at least 14, exercise only). Never share the `.env` file.
3. Run `docker compose up --build` and open `http://127.0.0.1:8094/`. The port is bound to loopback only.
4. Read the brief, try the interface and run `docker compose down` when finished.

## Structure
`public/` contains the interface; `private/engine.php` implements challenge logic; `TRACCIA_GIOCATORI.txt` contains the player brief.

## Verification and limitations
PHP syntax checked; the container was not tested. The brief and source contain educational challenge elements; do not distribute source during an active contest.
Use only in an authorized, isolated environment; do not expose the lab publicly or connect it to real data. Required values are chosen locally and not included in the repository.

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
