# BlackVault-v3 — Installazione

[Indice](../../README.md) | [English](../en/INSTALLATION.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Avvio locale
Richiede Docker e Compose (PHP 8.3/Apache nell'immagine). Dalla radice del progetto copia `.env.example` in `.env`, imposta `CTF_SECRET` (almeno 32 caratteri casuali), `ENTRY_CODE` (almeno 16) e `CTF_FLAG` (almeno 14, formato FLAG{...}). Valori inventati esclusivamente per il laboratorio; non usare password reali. Esegui:
```sh
docker compose up --build
```
Apri http://127.0.0.1:8094/. L'organizzatore comunica solo il codice di invito. Usa una sessione browser nuova e DevTools (Network, Headers). Ferma con `docker compose down`. Non rendere pubblica la porta, né caricare `.env`.
Alternativa PHP locale: esporta le stesse variabili nell'ambiente del terminale, poi `php -S 127.0.0.1:8094 -t public public/router.php`. Il server integrato è solo per sviluppo. Una risposta 503 indica configurazione assente o troppo corta.
