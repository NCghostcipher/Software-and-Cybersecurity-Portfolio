# ITSOS News 2.1
Portale PHP/MySQL per notizie, categorie, commenti e voti. Area redattori con login e gestione articoli.
## Avvio locale
1. PHP 8, estensione mysqli, MySQL/MariaDB (es. XAMPP).
2. Importare `database/itsos_news.sql` in un database di prova nuovo: lo script contiene DROP TABLE e ricrea le tabelle.
3. Configurare lato server `ITSOS_DB_HOST`, `ITSOS_DB_USER`, `ITSOS_DB_PASSWORD`, `ITSOS_DB_NAME` (default nome: itsos_news), senza inserirle nel codice.
4. Configurare `ITSOS_EDITOR_EMAIL`, `ITSOS_EDITOR_NICKNAME`, `ITSOS_EDITOR_PASSWORD` nell'ambiente della CLI; eseguire `php tools/create_editor.php`. Usare un account DB con privilegi limitati. Rimuovere le variabili editor dopo l'uso.
5. Avviare Apache, oppure `php -S 127.0.0.1:8080` nella directory. Accedere come redattore e creare notizie di prova. Il database contiene soltanto categorie iniziali, nessun account o contenuto dipendente dai vecchi account demo.
Progetto dimostrativo scolastico; non è il sito ufficiale dell'istituto. Per una pubblicazione reale verificare autorizzazione al logo e configurazione di sicurezza.
