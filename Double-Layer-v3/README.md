# Double Layer V3 — Easy

Italiano | [English](README.en.md)

## Panoramica
Challenge crittografica didattica basata su due cifrari classici, Vigenère e trasposizione colonnare. Gli indizi narrativi guidano il ragionamento; non serve un server.

## Requisiti e utilizzo
Python 3 (sola libreria standard) e un editor di testo. Per il partecipante, leggere `PARTECIPANTI/TRACCIA.txt` e analizzare `PARTECIPANTI/ciphertext.txt`. L'organizzatore dispone di script di generazione e verifica in `ORGANIZZATORE_PRIVATO/` e può eseguire da quella cartella `python test.py` per verificare la coerenza dei dati. Su Windows si può usare `py` in alternativa a `python`.

## Struttura e limiti
`PARTECIPANTI/` contiene soltanto i materiali da consegnare ai giocatori; `ORGANIZZATORE_PRIVATO/` contiene le soluzioni e i parametri didattici. Non distribuire questa seconda cartella durante una competizione. Non sono chiavi di servizi reali. Sintassi Python verificata nella revisione precedente; nessuna garanzia di sicurezza crittografica per applicazioni reali.

## Documentazione tecnica (organizzatore)

Le guide contengono spoiler. Non distribuire questa repository durante una gara attiva; usare solo i materiali partecipanti. Le vulnerabilità sono didattiche. Le motivazioni di design sono ricostruite dal sorgente.

- [Installazione](docs/it/INSTALLAZIONE.md)
- [Architettura](docs/it/ARCHITETTURA.md)
- [Vulnerabilita](docs/it/VULNERABILITA.md)
- [Progettazione](docs/it/PROGETTAZIONE.md)
- [Soluzione](docs/it/SOLUZIONE.md)
- [Mitigazioni](docs/it/MITIGAZIONI.md)
- [Test](docs/it/TEST.md)
