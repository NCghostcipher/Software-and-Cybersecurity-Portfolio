# AI-Containment — Installation

[Index](../../README.en.md) | [Italiano](../it/INSTALLAZIONE.md)

**Organizer-only: contains solution details.**

## Startup
Docker Compose: copy `.env.example` to `.env`, choose a random `AI_SESSION_SECRET` (at least 32 characters recommended) and a fictional `AI_CTF_FLAG`. Run `docker compose up --build`, open http://127.0.0.1:8091/, stop with `docker compose down`. Alternatively: Python 3, virtual environment, `python -m pip install -r requirements.txt`, set both environment variables in the terminal and run `python app.py`. Never share `.env`. Python binds to loopback; Docker publishes to loopback only. Use DevTools Network; no external AI service is needed.
