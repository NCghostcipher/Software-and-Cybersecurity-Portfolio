<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_post(); verify_csrf();
$tipo = (string)($_POST['tipo'] ?? '');
$id = max(0, (int)($_POST['elemento_id'] ?? 0));
$voto = (int)($_POST['voto'] ?? 0);
if ($id <= 0 || !in_array($voto, [1, -1], true) || !in_array($tipo, ['notizia','commento'], true)) {
    http_response_code(400); exit('Voto non valido.');
}
if ($tipo === 'notizia') {
    if (!article_available($id)) { http_response_code(404); exit('Notizia non trovata.'); }
    query_run('INSERT INTO voti_notizie (notizia_id, votante_hash, voto) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE voto=VALUES(voto)', 'isi', [$id, vote_hash(), $voto]);
    redirect('notizia.php?id=' . $id . '#voti');
}
$comment = query_one('SELECT c.notizia_id FROM commenti c JOIN notizie n ON n.id=c.notizia_id WHERE c.id=? AND n.data_pubblicazione<=NOW()', 'i', [$id]);
if (!$comment) { http_response_code(404); exit('Commento non trovato.'); }
query_run('INSERT INTO voti_commenti (commento_id, votante_hash, voto) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE voto=VALUES(voto)', 'isi', [$id, vote_hash(), $voto]);
redirect('notizia.php?id=' . (int)$comment['notizia_id'] . '#commento-' . $id);
