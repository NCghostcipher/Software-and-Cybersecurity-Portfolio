<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_post(); require_editor(); verify_csrf();
$id = max(0, (int)($_POST['commento_id'] ?? 0));
$comment = query_one('SELECT notizia_id FROM commenti WHERE id=?', 'i', [$id]);
if (!$comment) { http_response_code(404); exit('Commento non trovato.'); }
query_run('DELETE FROM commenti WHERE id=?', 'i', [$id]);
flash('success', 'Commento eliminato dalla redazione.');
redirect('notizia.php?id=' . (int)$comment['notizia_id'] . '#commenti');
