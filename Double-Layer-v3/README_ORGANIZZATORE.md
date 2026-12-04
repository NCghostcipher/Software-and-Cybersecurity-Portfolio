# Double Layer V3 - Easy

CTF educativa: **Vigenere + Columnar Transposition**. Due algoritmi e due chiavi, con deduzione guidata da indizi narrativi (senza soluzione esplicita nei file dei giocatori).

- Difficolta: Easy, consigliata per principianti dopo una breve introduzione ai cifrari classici.
- Nessuna dipendenza esterna: Python 3 standard library.
- `PARTECIPANTI/`: unico materiale da consegnare.
- `ORGANIZZATORE_PRIVATO/`: contiene le chiavi, il plaintext, la soluzione e gli script.
- `DOCUMENTAZIONE/`: relazione Word completa.

## Avvio su Windows

Non serve avviare alcun server, ne installare Docker. Per risolvere basta un editor di testo o Python; per verificare il lavoro da organizzatore:

```powershell
cd ORGANIZZATORE_PRIVATO
py test.py
py solve.py
```

Per rigenerare il messaggio cifrato:

```powershell
py generate.py
```

La traccia ha indizi volutamente piu forti di V2: rivela la famiglia dei due cifrari e permette di ricavare le due chiavi senza tentativi massivi.

**ATTENZIONE:** mai distribuire il progetto completo ai partecipanti; consegnare soltanto `Double_Layer_V3_EASY_PARTECIPANTI.zip`.
