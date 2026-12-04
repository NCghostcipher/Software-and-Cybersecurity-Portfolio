# AI Containment

[Italiano](README.md) | English

## Overview
CTF simulation of a fictional laboratory, with a web interface, game state and a scripted assistant. It is not a real AI system.

## Requirements and local startup
Docker with Compose; alternatively Python 3 and Flask (`requirements.txt`).
1. Extract the ZIP and enter `AI-Containment`.
2. Copy `.env.example` to `.env` using an editor or file manager. Set your own lab values: `AI_SESSION_SECRET` (random value of at least 32 characters) and `AI_CTF_FLAG` (organizer-defined exercise flag). Never share the `.env` file.
3. Run `docker compose up --build` and open `http://127.0.0.1:8091/`. The port is bound to loopback only.
4. Read the brief, try the interface and run `docker compose down` when finished.

## Structure
`app.py` handles Flask, sessions and state; `templates/` and `static/` contain the interface.

## Verification and limitations
Python syntax checked; runtime tests were not completed because Flask was unavailable. Without Docker, install dependencies in a virtual environment using `python -m pip install -r requirements.txt`, set the same terminal environment variables and run `python app.py`.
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
