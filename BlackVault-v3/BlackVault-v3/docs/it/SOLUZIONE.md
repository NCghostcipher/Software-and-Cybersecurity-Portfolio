# BlackVault-v3 — Soluzione

[Indice](../../README.md) | [English](../en/WALKTHROUGH.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Walkthrough — solo istanza locale autorizzata
1. Inserisci il codice di invito scelto dall'organizzatore. Mantieni lo stesso browser: lo stato vive nel cookie.
2. Apri `/robots.txt`; compare `/staff/auth-bridge`. Visita la pagina dopo robots: lo stato passa da 0 a 1.
3. Nel form di autenticazione usa un nome fittizio e prova un singolo apostrofo nel campo password: il parser simulato restituisce SQLSTATE. Il pattern didattico riconosciuto da `sql_like()` è `' OR 1=1 --`. Inseriscilo nel form; il passaggio a stato 2 apre `/office`. Non è una SQL injection effettiva.
4. Apri Registro audit, clicca Aggiorna registro e osserva la risposta di `/api/audit/events` in Network → Headers: `X-Vault-Trace`. Copia il valore nel campo di riconciliazione. Il server esige anche che il registro sia stato letto; stato 3.
5. In Ricerca archivio ripeti l'analisi del parser simulato e inserisci il pattern didattico del punto 3. Appaiono i record 341 e 352; stato 4.
6. Leggi 341: contiene il riferimento 864 e la nota sul controllo proprietario mancante. Nella stessa sessione visita `/office/document?id=864`. Il documento riservato mostra il sigillo; stato 5. Il record non è accessibile prima di 341.
7. Copia il sigillo visualizzato in Conservazione digitale. Dopo la convalida (stato 6), l'export mostra la flag configurata dall'organizzatore. Non è salvata in questa guida. Logout azzera lo stato.
Se un'API restituisce 403/404 controlla l'ordine dei passaggi e la sessione; 401 indica autenticazione simulata fallita. Non applicare il procedimento fuori da questo laboratorio.
