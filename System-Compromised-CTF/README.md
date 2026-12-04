# System Compromised — Word CTF

Italiano | [English](README.en.md)

## Panoramica
Laboratorio di analisi documentale: il documento di audit fittizio contiene indizi e il sorgente VBA separato descrive una simulazione con finestre dimostrative.

## Requisiti e utilizzo
Microsoft Word desktop in una VM di laboratorio autorizzata; editor di testo per leggere il sorgente VBA. Estrarre lo ZIP, leggere `TRACCIA_STUDENTI.txt` e aprire `Registro_verifica_archivi.docx` con le normali protezioni di Word attive. Il documento distribuito non contiene macro. Il file `Challenge.bas` può essere esaminato come testo; la funzione dimostrativa `AvviaSimulazione` è predisposta per avvio manuale nel laboratorio dell'organizzatore. Non occorre attivare macro globalmente, disabilitare protezioni o eseguire comandi di sistema per analizzare i materiali.

## Struttura e limiti
DOCX, sorgente VBA e traccia sono separati. I token sono fittizi. Word non è stato disponibile per la verifica runtime; la simulazione non è una compromissione reale né un documento da inviare a terzi per indurli ad abilitare macro.

Guida precedente (riferimento storico, in caso di differenze seguire questa guida): [README.original.md](README.original.md).

## Documentazione tecnica (organizzatore)

Le guide contengono spoiler. Non distribuire questa repository durante una gara attiva; usare solo i materiali partecipanti. Le vulnerabilità sono didattiche. Le motivazioni di design sono ricostruite dal sorgente.

- [Installazione](docs/it/INSTALLAZIONE.md)
- [Architettura](docs/it/ARCHITETTURA.md)
- [Vulnerabilita](docs/it/VULNERABILITA.md)
- [Progettazione](docs/it/PROGETTAZIONE.md)
- [Soluzione](docs/it/SOLUZIONE.md)
- [Mitigazioni](docs/it/MITIGAZIONI.md)
- [Test](docs/it/TEST.md)
