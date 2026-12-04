# Double-Layer-v3 — Soluzione

[Indice](../../README.md) | [English](../en/WALKTHROUGH.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Risoluzione
1. Dalla traccia: corpo celeste → `LUNA`; III-I-IV-II → `(3,1,4,2)`. Cifratura Vigenère prima, trasposizione dopo: annulla nell'ordine inverso.
2. Leggi i 124 caratteri senza il ritorno a capo finale. Dividi in quattro blocchi da 31; assegna blocco 1 alla colonna 3, 2 alla 1, 3 alla 4, 4 alla 2.
3. Leggi ogni riga in ordine 1,2,3,4 e rimuovi il padding finale `~`. Ottieni il testo intermedio.
4. Sottrai ciclicamente gli spostamenti di LUNA (11,20,13,0) modulo 26 sulle sole lettere A–Z; non consumare la chiave su spazi, cifre o simboli. Esempio: C (2) meno L (11) modulo 26 = R (17).
5. Risultato: `FLAG{LUNA_COLONNE_FACILE}`. È un valore fittizio della challenge. Verifica eseguendo `python solve.py` dalla cartella organizzatore. Il documento `ORGANIZZATORE_PRIVATO/SOLUZIONE_PASSO_PASSO.md` contiene il messaggio originale completo.
La soluzione è riservata finché la gara è attiva.
