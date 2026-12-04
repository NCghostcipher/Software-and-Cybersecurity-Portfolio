# BlackVault-v3 — Progettazione

[Indice](../../README.md) | [English](../en/DESIGN.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Intento didattico ricostruito dal codice
Scenario: archivio documentale con migrazione legacy. L'invito definisce il perimetro; ogni indizio insegna un concetto HTTP diverso. Difficoltà proposta: intermedia per un principiante con basi HTTP. La sequenza obbligatoria riduce il guessing: robots → autenticazione → audit → ricerca → fascicolo → sigillo → export. L'errore sintetico permette di insegnare il comportamento di un parser senza introdurre un DB realmente vulnerabile. Il documento 341 contiene il riferimento successivo, 352 è un diversivo. I controlli di stato impediscono di saltare direttamente alla fine. L'obiettivo è imparare a formulare ipotesi e verificare le risposte, non enumerare server reali.
