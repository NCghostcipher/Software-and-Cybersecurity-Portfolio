# Charvis

Italiano | [English](README.en.md)

## Panoramica
Applicazione desktop Java Swing per comunicare in LAN. Un server TLS integrato gestisce account, contatti, chat e gruppi, allegati, stati, social, sondaggi e giochi con monete esclusivamente virtuali. Sono presenti componenti per chiamate audio/video e condivisione schermo; il gateway smartphone è documentato separatamente.

## Requisiti
- JDK 21 a 64 bit, Apache Ant oppure NetBeans; Windows/Linux x86-64.
- Archivio separato `Charvis_Librerie.zip`: estrarlo nella cartella `Charvis` affinché i JAR siano in `lib/`. Non caricare i binari pesanti nella repository; seguire le licenze delle dipendenze.

## Installazione e avvio
1. Estrarre lo ZIP e aprire `Charvis` da terminale. Ripristinare le librerie come sopra.
2. Compilare e avviare:
   ```sh
   ant clean jar
   java -jar dist/Charvis.jar
   ```
   In alternativa aprire il progetto in NetBeans e premere F6.
3. Sul PC host scegliere **Avvia il server**, selezionare una porta (es. 7443) e avviare. La porta successiva serve ai trasferimenti. Tenere il pannello host aperto.
4. Selezionare **Accedi su questo PC**, registrare un account nuovo e conservare privatamente il codice di recupero.
5. Avviare un secondo client, scegliere **Connettiti**, usare l'IP LAN/porta o l'invito mostrato dall'host; verificare l'impronta TLS. Registrare un account di test distinto. Consentire le porte soltanto sulla rete privata se necessario.
6. Aggiungere i due account come contatti, accettare la richiesta e scambiare messaggi. Gli account demo sono facoltativi, creati su richiesta; la password è generata a runtime o configurata nell'ambiente locale con `CHARVIS_DEMO_PASSWORD`. Usare un database temporaneo.

## Come funziona
`src/cyberchat/launcher/` gestisce l'avvio; `client/` interfaccia e servizi; `server/` logica lato server; `sql/` schema SQLite; `web/` gateway. Gli eventi viaggiano attraverso socket e la gestione concorrente delle connessioni. Consultare `docs/SMARTPHONE.md`, `docs/ARCHITETTURA_CHARVIS.md` e la guida originale per dettagli.

## Verifica e limiti
`ant test ui-test` avvia i test previsti. La compilazione è stata verificata nella precedente revisione; GUI, media, integrazione crittografica e funzionalità complete non sono state ricollaudate. Non esporre pubblicamente il server o i dati locali. Non includere account, chiavi o database nella repository.

Guida precedente (riferimento storico, in caso di differenze seguire questa guida): [README.original.md](README.original.md).
