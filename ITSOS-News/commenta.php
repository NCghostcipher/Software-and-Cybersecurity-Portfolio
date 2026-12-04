<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_post(); verify_csrf();
$id = max(0, (int)($_POST['notizia_id'] ?? 0));
if (!article_available($id)) { http_response_code(404); exit('Notizia non trovata.'); }
$oggetto = trim((string)($_POST['oggetto'] ?? ''));
$descrizione = trim((string)($_POST['descrizione'] ?? ''));
$nome = trim((string)($_POST['nome'] ?? ''));
if ($nome === '') $nome = 'Anonimo';
if (strlen($oggetto) < 3 || strlen($oggetto) > 120 || strlen($descrizione) < 5 || strlen($descrizione) > 2500 || strlen($nome) > 60) {
    flash('error', 'Il commento non è valido: controlla lunghezza di oggetto, descrizione e nickname.');
    redirect('notizia.php?id=' . $id . '#commenti');
}
// Limite semplice contro invii ripetuti dal medesimo browser.
if (time() - (int)($_SESSION['last_comment_time'] ?? 0) < 20) {
    flash('warning', 'Attendi 20 secondi prima di inviare un altro commento.');
    redirect('notizia.php?id=' . $id . '#commenti');
}
if (logged_in()) {
    query_run('INSERT INTO commenti (notizia_id, autore_id, nome_ospite, oggetto, descrizione) VALUES (?, ?, NULL, ?, ?)', 'iiss', [$id, (int)$_SESSION['editor_id'], $oggetto, $descrizione]);
} else {
    query_run('INSERT INTO commenti (notizia_id, autore_id, nome_ospite, oggetto, descrizione) VALUES (?, NULL, ?, ?, ?)', 'isss', [$id, $nome, $oggetto, $descrizione]);
}
$_SESSION['last_comment_time'] = time();
flash('success', 'Il tuo commento è stato pubblicato.');
redirect('notizia.php?id=' . $id . '#commenti');
