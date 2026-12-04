# Overclock 2.1 — aggiornamento del Worker esistente

## Prima del deploy
1. Conservare una copia privata del vecchio progetto e della configurazione Wrangler realmente usata in produzione. Il file pubblico contiene un ID D1 segnaposto; NON distribuirlo direttamente.
2. In PowerShell, nella cartella Overclock: `npm.cmd install --ignore-scripts` solo per una prima risoluzione e audit; dopo aver esaminato le dipendenze, `npm.cmd install` per preparare Wrangler, quindi `npm.cmd audit` e `npm.cmd test`.
3. Avviare il database locale con `npm.cmd run db:local` e il gioco con `npm.cmd run dev`. Verificare una partita, abbandono, audio, fullscreen e classifica locale. Terminare con Ctrl+C. Non usare binding remoti per questa prova.
4. `npx.cmd wrangler whoami` e `npx.cmd wrangler d1 list`: verificare account e database esistente. Se necessario, `npx.cmd wrangler login`. Non incollare token o configurazioni private in chat.
5. Creare `wrangler.production.jsonc` dalla configurazione pubblica **solo se** coincide con la configurazione originale eccetto ID, binding di sicurezza e cron. Altrimenti partire dalla configurazione originale e integrare `ratelimits`, `triggers` e le eventuali modifiche necessarie, conservando route, variabili, binding e trigger esistenti. Verificare che il nome Worker sia `overclock-open-day`, il binding D1 sia `DB` e il database ID sia quello esistente, non zero. Verificare che i namespace rate-limit 21001/21002/21003 siano liberi nell'account (o assegnarne altri). Il file di produzione deve risultare ignorato da Git.
6. Esportare D1 in una cartella privata fuori dalla repository:

```powershell
$backup = Join-Path $HOME ('Overclock-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.backup.sql')
npx.cmd wrangler d1 export DB --remote --config wrangler.production.jsonc --output $backup
```

Verificare il successo e l'esistenza del backup. L'esportazione può incidere temporaneamente sulle richieste; scegliere un momento tranquillo. Conservare il dump privatamente. Non applicare `schema.sql` al database remoto per questa release: lo schema è invariato. La pulizia programmata rimuoverà solo le run aperte oltre il limite di tempo.

## Deploy (solo dopo i controlli)

```powershell
npx.cmd wrangler deploy --dry-run --config wrangler.production.jsonc --outdir "$env:TEMP\overclock-21-dry-run"
npm.cmd run deploy
```

Controllare l'output del dry run prima del secondo comando. Il deploy modifica il servizio online; non è stato eseguito durante la preparazione dello ZIP. Usare il link esistente e verificare `/api/health` (versione 2.1.0) e `/api/leaderboard` in lettura. Ricaricare il gioco con Ctrl+F5. Verificare anche la presenza del cron nel dashboard Cloudflare. Non generare traffico massivo sul sito live.

## Ripristino
Se necessario usare la versione precedente del Worker dal dashboard Cloudflare (controllare anche configurazione trigger/binding). Lo schema resta invariato; la pulizia delle run scadute non è reversibile con il solo rollback del Worker. Il backup D1 contiene la situazione precedente; ripristinarlo solo dopo aver valutato la perdita di eventuali punteggi successivi.
