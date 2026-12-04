# OVERCLOCK 2.0.3 — TEST E CONTROLLI

Data: 23 novembre 2026. Risultati eseguiti sul pacchetto locale.

| Controllo | Esito |
|---|---|
| `/api/start`, boss alternati, `/api/finish`, leaderboard | Superato |
| `/api/abandon`: partite incomplete escluse dalla classifica | Superato |
| D1/SQLite: script idempotente, tabella `runs`, tabella `boss_rotation` | Superato |
| Controlli P/Pausa, Esc libero, fullscreen | Superato |
| Nebbia di guerra: solo stanze visitate + adiacenti | Superato |
| Minimap con dimensioni adattive | Superato |
| Presenza e formato dei 3 file MP3 | Superato |
| Decodifica e riproduzione effettiva dell'MP3 in Chromium dopo clic su Inizia | Superato |
| Interruttori musica dentro/fuori fullscreen, volume in pausa | Superato |
| Nessuna eccezione JS nella prova locale nel browser | Superato |

I test riproducibili da qualsiasi PC con Node.js sono avviabili con `npm.cmd test`.

Test browser: una prova di Chromium ha caricato l'HTML/CSS/JS locale con file audio MP3 incorporati come data URL per aggirare il blocco amministrativo all'accesso a localhost nell'ambiente di verifica. La riproduzione è stata verificata con la normale politica autoplay del browser (non bypassata), dopo un clic utente. L'interfaccia è stata controllata anche in fullscreen.

**Limite della verifica:** non è stato eseguito un deploy sull'account Cloudflare dell'utente. Dopo il deploy occorre controllare il comportamento con i file MP3 serviti dal Worker reale, i tre PC e il database online.

**SQL:** nessuna modifica allo schema in 2.0.3, quindi nessuna migrazione richiesta rispetto a 2.0.2. `schema.sql` rimane incluso nel pacchetto.
