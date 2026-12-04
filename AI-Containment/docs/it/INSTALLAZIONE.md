# AI-Containment — Installazione

[Indice](../../README.md) | [English](../en/INSTALLATION.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Avvio
Docker Compose: copia `.env.example` in `.env`, scegli un segreto di sessione casuale `AI_SESSION_SECRET` (almeno 32 caratteri consigliati) e una `AI_CTF_FLAG` fittizia. `docker compose up --build`, apri http://127.0.0.1:8091/, termina con `docker compose down`. Alternativa: Python 3, ambiente virtuale, `python -m pip install -r requirements.txt`, imposta le due variabili nell'ambiente del terminale ed esegui `python app.py`. Non condividere `.env`. Il bind dell'avvio Python è loopback; Docker pubblica solo loopback. Usa DevTools Network, non serve un servizio AI esterno.
