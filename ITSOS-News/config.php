<?php
// Impostare le variabili d'ambiente del server PHP, senza salvarle nella repository.
define('DB_HOST', getenv('ITSOS_DB_HOST') ?: 'localhost');
define('DB_USER', getenv('ITSOS_DB_USER') ?: '');
define('DB_PASSWORD', getenv('ITSOS_DB_PASSWORD') === false ? '' : getenv('ITSOS_DB_PASSWORD'));
define('DB_NAME', getenv('ITSOS_DB_NAME') ?: 'itsos_news');
define('APP_NAME', 'ITSOS News');
