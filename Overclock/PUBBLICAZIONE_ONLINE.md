# OVERCLOCK 2.0.3 — Pubblicazione Cloudflare Workers

Per aggiornare **il sito già esistente**:

```powershell
npm.cmd install
npm.cmd test
npx.cmd wrangler whoami
npm.cmd run deploy
```

Il link atteso resta `https://overclock.example.invalid/` e l'endpoint `/api/health` deve indicare `"version":"2.0.3"`.

**2.0.3 non introduce modifiche SQL**, dunque non eseguire una nuova creazione di D1. I punteggi precedenti si conservano. La musica è inclusa in `/public/audio/` e viene inviata insieme al sito.

Per dettagli consulta `GUIDA_AGGIORNAMENTO_STESSO_LINK.md`.
