# BlackVault-v3 — Test

[Indice](../../README.md) | [English](../en/TESTING.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Verifiche effettuate
PHP lint superato per `public/index.php`, `public/router.php`, `private/engine.php`. Test HTTP locale con PHP integrato: 15 asserzioni superate, inclusi accesso iniziale negato, invito, robots, login errato e corretto, header audit, riconciliazione, ricerca, documento 864 negato prima di 341, export corretto e logout. Valori di ambiente generati temporaneamente e non archiviati. Docker/Apache, browser grafico e deployment non collaudati.
## Riproduzione manuale
Segui la soluzione con una sessione nuova; verifica che export non sia raggiungibile prima del completamento. Ripeti con codice d'invito errato e prova la ricerca prima di audit. Controlla che l'export non appaia dopo logout. Non confondere questi test con un penetration test completo.
