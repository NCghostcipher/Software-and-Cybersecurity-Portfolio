# ITSOS News 2.1

[Italiano](README.md) | English

## Overview
PHP/MySQL news portal with articles, categories, search, comments, voting and an editor area with login and article management.

## Requirements
PHP 8 with `mysqli`, MySQL/MariaDB and a browser. XAMPP is an option for the database and Apache.

## Installation and startup
1. Start MySQL/MariaDB. Import `database/itsos_news.sql` using phpMyAdmin or a MySQL client **only into a fresh test database**: the script creates/uses `itsos_news` and contains `DROP TABLE` statements.
2. Set `ITSOS_DB_HOST`, `ITSOS_DB_USER`, `ITSOS_DB_PASSWORD`, `ITSOS_DB_NAME` (default name `itsos_news`) in the terminal environment. Use a dedicated database user with restricted privileges. Never put values in source code.
3. Set `ITSOS_EDITOR_EMAIL`, `ITSOS_EDITOR_NICKNAME`, `ITSOS_EDITOR_PASSWORD` for a test editor (minimum 12-character password). From the project root run:
   ```sh
   php tools/create_editor.php
   ```
   Unset the three editor variables afterward while retaining database variables in the server terminal.
4. Run `php -S 127.0.0.1:8080` from the root and open `http://127.0.0.1:8080/`. If using Apache, set database variables in the Apache process environment.
5. Sign in as an editor, publish a test article and check comments, filters, voting and deletion.

## Structure
`config.php` reads configuration; `database/itsos_news.sql` defines tables; `includes/` contains shared components; `index.php`, `notizia.php`, `dashboard.php` and action pages handle navigation and operations.

## Verification and limitations
PHP syntax was checked in the previous review; HTTP and database flows were not tested. No preinstalled account. Unofficial demonstration site; confirm permission to use the school's name and logo before publication.

Previous guide (historical reference; follow this guide if instructions differ): [README.original.md](README.original.md).
