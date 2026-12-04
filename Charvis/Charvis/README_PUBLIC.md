# Charvis — sorgenti ripuliti
Java 21, Ant, NetBeans. Compila: `ant clean jar`, avvia: `java -jar dist/Charvis.jar`. Per i test: `ant test ui-test`. Gli account demo sono creati su richiesta e la password viene generata a runtime; usa un database nuovo per la demo. Non distribuire dati o configurazioni generate. Il vecchio test di migrazione richiedeva dati personali non inclusi; è stato escluso insieme a screenshot e log storici. Librerie di terze parti e relative licenze sono mantenute. Le altre funzioni sono quelle del progetto recuperato.

Usa account demo su un database temporaneo: gli account già esistenti non vengono aggiornati quando il processo host viene riavviato. Gli account normali possono essere registrati normalmente.

Per conservare la stessa password demo tra riavvii, configura `CHARVIS_DEMO_PASSWORD` prima di creare gli account e mantienila nel solo ambiente locale. Nessun valore è incluso nel repository.
