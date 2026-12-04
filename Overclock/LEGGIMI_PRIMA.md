# OVERCLOCK — THE LOST SYSTEM 2.0.3

Versione originale del roguelite per Open Day, compatibile con Cloudflare Workers + D1 e con più giocatori su computer diversi (partite indipendenti, classifica condivisa).

## Novità 2.0.3

- **Tre brani musicali originali realmente inclusi** in `public/audio/`: `menu.mp3`, `explore.mp3`, `boss.mp3`. Il gioco cambia tema tra menu, stanze comuni e stanze boss, con dissolvenza.
- La musica viene avviata quando premi **INIZIA LA PARTITA**, rispettando il blocco automatico dell'autoplay nei browser. È possibile attivarla anche cliccando il pulsante audio.
- Pulsante **♫ ON/OFF** nell'HUD, quindi accessibile anche in modalità schermo intero, e volume regolabile nel menu di pausa **P**. Preferenze salvate localmente nel browser.
- **Minimappa in stile roguelite/Isaac**: mostra le stanze visitate e le stanze subito adiacenti a quelle visitate. Le altre rimangono nascoste. Quando una stanza speciale è scoperta appaiono i relativi simboli.
- **Minimappa trasparente** nell'angolo in alto a destra: nessun riquadro opaco che nasconda la grafica dell'arena. Le caselle sono compatte e semitrasparenti.

## Funzioni conservate

- Combattimento con WASD e frecce/mouse, dash con Spazio.
- Stanze casuali, potenziamenti, pickup, due boss a rotazione globale online.
- Barra vita del boss nel gioco, anche in fullscreen.
- Pausa con **P** e pulsante MENU; riprendi o abbandona senza punteggio. **Esc** non apre il menu.
- Classifica online centralizzata e record persistenti su D1.

## Cartelle

- `public/index.html`, `public/style.css`, `public/game.js`: sito e gioco.
- `public/minimap.js`: calcolo delle stanze rivelate e layout adattivo.
- `public/audio/*.mp3`: musica originale pronta alla riproduzione.
- `tools/generate_music.py`: script opzionale per rigenerare la musica (richiede numpy e ffmpeg, **non serve sul PC dell'Open Day**).
- `src/worker.js`: API e accesso al database.
- `schema.sql`: schema D1 esistente, conservato senza migrazioni in 2.0.3.
- `test-*.mjs`: controlli automatici di API, database, UI, minimappa e tracce musicali.

## Aggiornamento online (stesso link)

1. Estrai lo ZIP in una cartella nuova e apri PowerShell lì, nella sottocartella `OVERCLOCK_ONLINE`.
2. Esegui `npm.cmd install`, poi `npm.cmd test`.
3. Verifica che `wrangler.jsonc` contenga il nome Worker `overclock-open-day` e il binding `DB` già presente.
4. Esegui `npx.cmd wrangler whoami` per verificare di essere nell'account Cloudflare che ospita il sito.
5. Esegui `npm.cmd run deploy`. **Non ricreare** database o Worker: in questo aggiornamento non ci sono modifiche SQL da applicare.
6. Apri `https://overclock.example.invalid/api/health` e verifica `"version":"2.0.3"`. Poi apri il sito e premi Ctrl+F5.

Le musiche funzionano tramite file MP3 standard, senza librerie musicali esterne né abbonamenti. La musica è stata composta per questo gioco e non contiene brani di terzi.
