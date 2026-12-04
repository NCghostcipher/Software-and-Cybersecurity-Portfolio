# AI-Containment — Test

[Indice](../../README.md) | [English](../en/TESTING.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Verifica
Sintassi di `app.py` e `tests/test_game.py` verificata con AST Python. Flask non disponibile nell'ambiente di verifica: test runtime non eseguiti. Per riprodurli in un ambiente virtuale: `python -m pip install -r requirements.txt pytest`, poi dalla radice `python -m pytest -q`. I test generano valori temporanei e controllano avvio, percorso, accesso al report, ordine, codice errato e reset. Nota: il test completo usa le costanti di gioco direttamente per i restore, quindi non sostituisce un walkthrough manuale. Test aggiuntivo suggerito: accertare che una sessione nuova non erediti i progressi.
