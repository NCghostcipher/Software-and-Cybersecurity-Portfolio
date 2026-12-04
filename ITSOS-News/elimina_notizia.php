<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_editor();

// Anche se un redattore cambia manualmente l'ID nell'URL o nel form,
// puo' eliminare SOLO una notizia di cui e' autore.
$articleId = 0;
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $articleId = filter_var($_POST['notizia_id'] ?? null, FILTER_VALIDATE_INT);
} elseif ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $articleId = filter_var($_GET['id'] ?? null, FILTER_VALIDATE_INT);
} else {
    http_response_code(405);
    exit('Metodo non consentito.');
}
if (!$articleId || $articleId < 1) {
    http_response_code(400);
    exit('Identificativo notizia non valido.');
}

$article = query_one('SELECT id, titolo, autore_id, data_pubblicazione FROM notizie WHERE id=?', 'i', [(int)$articleId]);
if (!$article) {
    http_response_code(404);
    exit('Notizia non trovata.');
}
if ((int)$article['autore_id'] !== (int)$_SESSION['editor_id']) {
    http_response_code(403);
    exit('Non sei autorizzato a eliminare una notizia scritta da un altro redattore.');
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Condizione ribadita anche nella DELETE per limitare l'operazione al proprietario.
    query_run('DELETE FROM notizie WHERE id=? AND autore_id=?', 'ii', [(int)$articleId, (int)$_SESSION['editor_id']]);
    // Le foreign key ON DELETE CASCADE eliminano categorie associate,
    // commenti (e loro voti) e voti della notizia.
    flash('success', 'Notizia eliminata definitivamente, insieme ai relativi commenti e voti.');
    redirect('dashboard.php');
}

$page_title = 'Conferma eliminazione notizia';
include __DIR__ . '/includes/header.php';
?>
<section class="container delete-article-page">
  <nav class="breadcrumbs" aria-label="Percorso"><a href="dashboard.php">Dashboard</a><span>›</span><span>Eliminazione notizia</span></nav>
  <div class="delete-article-panel">
    <span class="section-kicker">AREA REDATTORE / CONFERMA RICHIESTA</span>
    <h1>Eliminare questa notizia?</h1>
    <p class="delete-article-title"><?= h($article['titolo']) ?></p>
    <p>L'operazione è <strong>definitiva</strong>: la notizia verrà rimossa e saranno cancellati anche i commenti, i voti e le associazioni alle categorie. Non può essere annullata.</p>
    <div class="delete-article-actions">
      <a class="btn btn-outline" href="dashboard.php">Annulla e torna alla dashboard</a>
      <form action="elimina_notizia.php" method="post">
        <?php csrf_field(); ?>
        <input type="hidden" name="notizia_id" value="<?= (int)$article['id'] ?>">
        <button class="btn btn-danger" type="submit">Sì, elimina definitivamente</button>
      </form>
    </div>
  </div>
</section>
<?php include __DIR__ . '/includes/footer.php'; ?>
