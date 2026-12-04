-- ITSOS NEWS | Database MySQL/MariaDB per XAMPP
-- ATTENZIONE: questo script ricrea le tabelle e cancella gli eventuali dati precedenti.
-- Importa tramite phpMyAdmin > Importa, oppure dal client mysql.
CREATE DATABASE IF NOT EXISTS itsos_news CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE itsos_news;

SET FOREIGN_KEY_CHECKS=0;
DROP TABLE IF EXISTS voti_commenti;
DROP TABLE IF EXISTS voti_notizie;
DROP TABLE IF EXISTS commenti;
DROP TABLE IF EXISTS notizie_categorie;
DROP TABLE IF EXISTS notizie;
DROP TABLE IF EXISTS categorie;
DROP TABLE IF EXISTS redattori;
SET FOREIGN_KEY_CHECKS=1;

CREATE TABLE redattori (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    email VARCHAR(190) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nickname VARCHAR(60) NOT NULL,
    creato_il TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_redattori_email (email),
    UNIQUE KEY uq_redattori_nickname (nickname)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categorie (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    nome VARCHAR(80) NOT NULL,
    slug VARCHAR(80) NOT NULL,
    ordine SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_categorie_nome (nome),
    UNIQUE KEY uq_categorie_slug (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notizie (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    titolo VARCHAR(220) NOT NULL,
    abstract VARCHAR(600) NOT NULL,
    descrizione_lunga MEDIUMTEXT NOT NULL,
    data_pubblicazione DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    autore_id INT UNSIGNED NOT NULL,
    creato_il TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notizie_data (data_pubblicazione),
    KEY idx_notizie_autore (autore_id),
    CONSTRAINT fk_notizie_autore FOREIGN KEY (autore_id) REFERENCES redattori(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Relazione molti-a-molti: una notizia può avere più categorie.
CREATE TABLE notizie_categorie (
    notizia_id INT UNSIGNED NOT NULL,
    categoria_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (notizia_id, categoria_id),
    KEY idx_nc_categoria (categoria_id),
    CONSTRAINT fk_nc_notizia FOREIGN KEY (notizia_id) REFERENCES notizie(id) ON DELETE CASCADE,
    CONSTRAINT fk_nc_categoria FOREIGN KEY (categoria_id) REFERENCES categorie(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- autore_id NULL = commento di un lettore non autenticato.
CREATE TABLE commenti (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    notizia_id INT UNSIGNED NOT NULL,
    autore_id INT UNSIGNED NULL,
    nome_ospite VARCHAR(60) NULL,
    oggetto VARCHAR(120) NOT NULL,
    descrizione TEXT NOT NULL,
    data_pubblicazione DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_commenti_notizia_data (notizia_id, data_pubblicazione),
    KEY idx_commenti_autore (autore_id),
    CONSTRAINT fk_commenti_notizia FOREIGN KEY (notizia_id) REFERENCES notizie(id) ON DELETE CASCADE,
    CONSTRAINT fk_commenti_autore FOREIGN KEY (autore_id) REFERENCES redattori(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Due tabelle distinte per garantire le foreign key dei voti.
-- Un browser = un voto per notizia/commento, modificabile. Hash del token, non IP.
CREATE TABLE voti_notizie (
    notizia_id INT UNSIGNED NOT NULL,
    votante_hash CHAR(64) NOT NULL,
    voto TINYINT NOT NULL,
    aggiornato_il TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (notizia_id, votante_hash),
    CONSTRAINT fk_vn_notizia FOREIGN KEY (notizia_id) REFERENCES notizie(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE voti_commenti (
    commento_id INT UNSIGNED NOT NULL,
    votante_hash CHAR(64) NOT NULL,
    voto TINYINT NOT NULL,
    aggiornato_il TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (commento_id, votante_hash),
    CONSTRAINT fk_vc_commento FOREIGN KEY (commento_id) REFERENCES commenti(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


INSERT INTO categorie (id, nome, slug, ordine) VALUES
(1, 'Vita scolastica', 'scuola', 1),
(2, 'Tecnologia', 'tecnologia', 2),
(3, 'Sport', 'sport', 3),
(4, 'Eventi', 'eventi', 4),
(5, 'Cultura', 'cultura', 5),
(6, 'Orientamento', 'orientamento', 6);

