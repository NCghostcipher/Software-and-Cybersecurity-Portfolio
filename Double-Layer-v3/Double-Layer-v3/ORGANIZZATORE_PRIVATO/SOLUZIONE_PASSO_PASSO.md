# DOUBLE LAYER V3 EASY - SOLUZIONE RISERVATA

La CTF si risolve senza analisi statistiche e senza brute force: **la traccia contiene indizi decifrabili da un principiante**.

## 1. Cosa vede un giocatore

Apre `TRACCIA.txt` e trova il riferimento esplicito alla *tabella di Vigenere* e a *quattro colonne*. La frase "corpo celeste che illumina le notti" suggerisce **LUNA**; la sequenza di numeri romani **III - I - IV - II** si traduce in **3 - 1 - 4 - 2**.

La traccia dice anche che le lettere sono cambiate **prima** di riordinare le colonne. Quindi il giocatore deve prima annullare la trasposizione e poi decifrare Vigenere.

## 2. Recupero dei quattro blocchi

Il file `ciphertext.txt` contiene 124 caratteri (escluso il ritorno a capo finale): sono divisibili per quattro, quindi ogni colonna contiene 31 simboli.

Il testo cifrato e la concatenazione delle colonne lette nell'ordine 3, 1, 4, 2. Per ricostruire la griglia, si dividono i caratteri in quattro blocchi uguali e si assegnano cosi:

- blocco 1 -> colonna 3;
- blocco 2 -> colonna 1;
- blocco 3 -> colonna 4;
- blocco 4 -> colonna 2.

Poi si legge la tabella **da sinistra a destra, riga dopo riga**, eliminando eventuali `~` usati per completare l'ultima riga. Si ottiene il testo che era stato cifrato soltanto con Vigenere.

## 3. Annullamento di Vigenere

La parola chiave e LUNA. Si sottrae lo spostamento alfabetico della lettera corrispondente della chiave, in ciclo, considerando soltanto A-Z. Spazi, punteggiatura, parentesi graffe, underscore e numeri **restano invariati e non fanno avanzare l'indice della chiave**.

Esempio: la prima lettera del messaggio originale e `R`, cifrata con `L` diventa `C` perche (17+11) modulo 26 = 2. In decifratura si fa (2-11) modulo 26 = 17 -> `R`.

## 4. Messaggio finale

```
RAPPORTO RISERVATO. HAI APERTO IL MESSAGGIO USANDO DUE CIFRATURE. LA FLAG E FLAG{LUNA_COLONNE_FACILE}. MISSIONE COMPLETATA.
```

**Flag:** `FLAG{LUNA_COLONNE_FACILE}`

## 5. Come verificare rapidamente

Aprire PowerShell dentro `ORGANIZZATORE_PRIVATO`:

```powershell
py solve.py
py test.py
```

**Non distribuire** questo documento o gli script all'interno dello ZIP pubblico.
