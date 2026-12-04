CREATE TABLE IF NOT EXISTS runs (
  id TEXT PRIMARY KEY,
  nickname TEXT NOT NULL COLLATE NOCASE,
  started_at INTEGER NOT NULL,
  finished_at INTEGER,
  score INTEGER,
  kills INTEGER,
  rooms INTEGER,
  items INTEGER,
  coins INTEGER,
  damage_taken INTEGER,
  victory INTEGER,
  duration INTEGER
);
CREATE INDEX IF NOT EXISTS idx_runs_leaderboard ON runs(score DESC, finished_at ASC);
CREATE INDEX IF NOT EXISTS idx_runs_player ON runs(nickname,score DESC);
-- Supporta la verifica/gestione efficiente delle sessioni non concluse.
CREATE INDEX IF NOT EXISTS idx_runs_unfinished ON runs(finished_at,started_at);

-- Contatore atomico globale: alterna Core Guardian / Null Hydra a ogni nuova partita.
CREATE TABLE IF NOT EXISTS boss_rotation (
  id INTEGER PRIMARY KEY CHECK (id=1),
  next_boss INTEGER NOT NULL DEFAULT 0 CHECK (next_boss IN (0,1))
);
INSERT OR IGNORE INTO boss_rotation (id,next_boss) VALUES (1,0);

-- OVERCLOCK 2.0.2: uscire dal menu di pausa elimina la riga incompleta tramite
-- DELETE FROM runs WHERE id = ? AND finished_at IS NULL.
-- Nessuna colonna nuova: migrazione idempotente e punteggi esistenti conservati.
