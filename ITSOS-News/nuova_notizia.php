<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_editor();
$categories = query_all('SELECT id, nome, slug FROM categorie ORDER BY ordine, nome');
$error = '';
$data = [
    'titolo' => '', 'abstract' => '', 'descrizione_lunga' => '',
    'data_pubblicazione' => date('Y-m-d\TH:i'), 'categorie' => []
];
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $data['titolo'] = trim((string)($_POST['titolo'] ?? ''));
    $data['abstract'] = trim((string)($_POST['abstract'] ?? ''));
    $data['descrizione_lunga'] = trim((string)($_POST['descrizione_lunga'] ?? ''));
    $data['data_pubblicazione'] = trim((string)($_POST['data_pubblicazione'] ?? ''));
    $data['categorie'] = array_values(array_unique(array_filter(array_map('intval', (array)($_POST['categorie'] ?? [])), fn($n) => $n > 0)));
    $availableIds = array_map('intval', array_column($categories, 'id'));
    if (strlen($data['titolo']) < 8 || strlen($data['titolo']) > 220) $error = 'Il titolo deve contenere tra 8 e 220 caratteri.';
    elseif (strlen($data['abstract']) < 20 || strlen($data['abstract']) > 600) $error = 'L’abstract deve contenere tra 20 e 600 caratteri.';
    elseif (strlen($data['descrizione_lunga']) < 80) $error = 'La descrizione lunga deve avere almeno 80 caratteri.';
    elseif (strlen($data['descrizione_lunga']) > 50000) $error = 'La descrizione lunga è troppo estesa.';
    elseif (!$data['categorie'] || array_diff($data['categorie'], $availableIds)) $error = 'Seleziona almeno una categoria valida.';
    else {
        $dt = DateTimeImmutable::createFromFormat('!Y-m-d\TH:i', $data['data_pubblicazione']);
        if (!$dt || $dt->format('Y-m-d\TH:i') !== $data['data_pubblicazione']) $error = 'Inserisci una data e un orario validi.';
    }
    if ($error === '') {
        mysqli_begin_transaction(db());
        try {
            $newId = query_run('INSERT INTO notizie (titolo, abstract, descrizione_lunga, data_pubblicazione, autore_id) VALUES (?, ?, ?, ?, ?)', 'ssssi', [$data['titolo'], $data['abstract'], $data['descrizione_lunga'], $dt->format('Y-m-d H:i:s'), (int)$_SESSION['editor_id']]);
            foreach ($data['categorie'] as $catId) query_run('INSERT INTO notizie_categorie (notizia_id, categoria_id) VALUES (?, ?)', 'ii', [$newId, $catId]);
            mysqli_commit(db());
            flash('success', 'Notizia salvata! Sarà visibile a partire dalla data di pubblicazione scelta.');
            if ($dt->getTimestamp() <= time()) redirect('notizia.php?id=' . $newId);
            redirect('dashboard.php');
        } catch (Throwable $e) {
            mysqli_rollback(db());
            error_log('ITSOS News publishing error: ' . $e->getMessage());
            $error = 'Non è stato possibile salvare la notizia. Riprova.';
        }
    }
}
$page_title = 'Nuova notizia';
include __DIR__ . '/includes/header.php';
?>
<section class="container editor-page"><nav class="breadcrumbs"><a href="dashboard.php">Dashboard</a><span>›</span><span>Nuovo articolo</span></nav>
  <div class="editor-header"><div><span class="section-kicker">PANNELLO REDAZIONALE / NUOVA PUBBLICAZIONE</span><h1>Scrivi una nuova <em>storia.</em></h1><p>Completa tutti i campi, scegli almeno una categoria e pubblica sul giornale.</p></div><div class="editor-side-mark">N<span>.</span></div></div>
  <?php if ($error): ?><div class="alert alert-error" role="alert"><?= h($error) ?></div><?php endif; ?>
  <form method="post" action="nuova_notizia.php" class="editor-form"><?php csrf_field(); ?>
    <section class="form-section"><div class="form-section-title"><span>01</span><div><h2>La notizia</h2><p>Il titolo e il sommario che vedranno i lettori.</p></div></div><div class="form-section-body stacked-form"><label for="titolo">Titolo <span>*</span></label><input id="titolo" name="titolo" maxlength="220" minlength="8" value="<?= h($data['titolo']) ?>" required placeholder="Scrivi un titolo chiaro e interessante"><label for="abstract">Abstract / riassunto breve <span>*</span></label><textarea id="abstract" name="abstract" rows="3" maxlength="600" minlength="20" required placeholder="Un breve riassunto dell'articolo, visibile in anteprima..."><?= h($data['abstract']) ?></textarea><label for="descrizione_lunga">Descrizione lunga / articolo completo <span>*</span></label><textarea id="descrizione_lunga" name="descrizione_lunga" rows="12" minlength="80" maxlength="50000" required placeholder="Racconta la notizia nei dettagli. Lascia una riga vuota tra i paragrafi..."><?= h($data['descrizione_lunga']) ?></textarea><p class="input-help">Per dividere il testo in paragrafi, lascia una riga vuota tra uno e l'altro.</p></div></section>
    <section class="form-section"><div class="form-section-title"><span>02</span><div><h2>Pubblicazione</h2><p>Decidi quando pubblicare e dove classificare la notizia.</p></div></div><div class="form-section-body stacked-form"><label for="data_pubblicazione">Data e ora di pubblicazione <span>*</span></label><input id="data_pubblicazione" name="data_pubblicazione" type="datetime-local" required value="<?= h($data['data_pubblicazione']) ?>"><p class="input-help">Se scegli una data futura, la notizia sarà programmata e non visibile prima di quel momento.</p><label>Categorie <span>*</span> <small>(puoi sceglierne più di una)</small></label><div class="category-checks"><?php foreach ($categories as $cat): ?><label class="category-option"><input type="checkbox" name="categorie[]" value="<?= (int)$cat['id'] ?>" <?= in_array((int)$cat['id'], $data['categorie'], true) ? 'checked' : '' ?>><span><?= h($cat['nome']) ?></span></label><?php endforeach; ?></div><div class="author-note"><div class="author-circle"><?= h(strtoupper(substr(current_editor_name(), 0, 1))) ?></div><div><small>AUTORE</small><strong><?= h(current_editor_name()) ?></strong></div><span>Assegnato automaticamente</span></div></div></section>
    <div class="editor-actions"><a class="btn btn-outline" href="dashboard.php">Annulla</a><button class="btn btn-primary" type="submit">Pubblica la notizia ↗</button></div>
  </form>
</section>
<?php include __DIR__ . '/includes/footer.php'; ?>
