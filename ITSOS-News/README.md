# ITSOS News 2.1

Italiano | [English](README.en.md)

## Panoramica
Portale PHP/MySQL con notizie, categorie, ricerca, commenti, voti e area redattori con login e gestione degli articoli.

## Requisiti
PHP 8 con estensione `mysqli`, MySQL/MariaDB, browser. XAMPP è un'opzione per il database e Apache.

## Installazione e avvio
1. Avviare MySQL/MariaDB. Importare `database/itsos_news.sql` tramite phpMyAdmin o client MySQL **soltanto in un database di prova nuovo**: lo script crea/usa `itsos_news` e contiene `DROP TABLE`.
2. Nel terminale configurare le variabili d'ambiente `ITSOS_DB_HOST`, `ITSOS_DB_USER`, `ITSOS_DB_PASSWORD`, `ITSOS_DB_NAME` (nome predefinito `itsos_news`). Utilizzare un utente DB dedicato con privilegi limitati. Non salvare i valori nel codice.
3. Impostare `ITSOS_EDITOR_EMAIL`, `ITSOS_EDITOR_NICKNAME`, `ITSOS_EDITOR_PASSWORD` per un redattore di prova (password di almeno 12 caratteri). Nella radice del progetto eseguire:
   ```sh
   php tools/create_editor.php
   ```
   Rimuovere le tre variabili editor dopo la creazione, mantenendo quelle DB nel terminale del server.
4. Avviare `php -S 127.0.0.1:8080` dalla radice e aprire `http://127.0.0.1:8080/`. Se si usa Apache, impostare le variabili DB nell'ambiente del processo Apache.
5. Accedere come redattore, pubblicare una notizia di prova, verificare commenti, filtri, voti ed eliminazione.

## Struttura
`config.php` legge la configurazione; `database/itsos_news.sql` definisce le tabelle; `includes/` contiene componenti condivisi; `index.php`, `notizia.php`, `dashboard.php` e le pagine di azione gestiscono la navigazione e le operazioni.

## Verifica e limiti
Sintassi PHP verificata nella revisione precedente; flussi HTTP e database non collaudati. Nessun account preinstallato. Sito dimostrativo non ufficiale; verificare l'autorizzazione all'uso di nome e logo dell'istituto prima di pubblicare.

Guida precedente (riferimento storico, in caso di differenze seguire questa guida): [README.original.md](README.original.md).
