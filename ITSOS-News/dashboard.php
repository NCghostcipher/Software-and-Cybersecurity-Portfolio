<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_editor();
$id = (int)$_SESSION['editor_id'];
$stats = query_one('SELECT (SELECT COUNT(*) FROM notizie WHERE autore_id=?) AS mie_notizie, (SELECT COUNT(*) FROM commenti c JOIN notizie n ON n.id=c.notizia_id WHERE n.autore_id=?) AS commenti_ricevuti, (SELECT COUNT(*) FROM notizie) AS tot_notizie', 'ii', [$id, $id]);
$myArticles = query_all('SELECT n.id, n.titolo, n.data_pubblicazione, n.abstract,
 (SELECT COUNT(*) FROM commenti WHERE notizia_id=n.id) AS num_commenti,
 (SELECT GROUP_CONCAT(c.nome ORDER BY c.ordine SEPARATOR ", ") FROM notizie_categorie nc JOIN categorie c ON c.id=nc.categoria_id WHERE nc.notizia_id=n.id) AS categorie
 FROM notizie n WHERE n.autore_id=? ORDER BY n.data_pubblicazione DESC, n.id DESC LIMIT 30', 'i', [$id]);
$page_title = 'Dashboard redattore';
include __DIR__ . '/includes/header.php';
?>
<section class="container dashboard-page">
  <div class="dashboard-welcome"><div><span class="section-kicker">AREA EDITORIALE / DASHBOARD</span><h1>Ciao, <?= h(current_editor_name()) ?> <span class="wave">✳</span></h1><p>Gestisci le tue notizie e scopri come sta andando la redazione.</p></div><a class="btn btn-primary" href="nuova_notizia.php">+ Pubblica una notizia</a></div>
  <div class="stats-grid"><div class="stat-card"><span>Articoli pubblicati da te</span><strong><?= (int)$stats['mie_notizie'] ?></strong><small>Le tue storie</small></div><div class="stat-card"><span>Commenti ai tuoi articoli</span><strong><?= (int)$stats['commenti_ricevuti'] ?></strong><small>La voce dei lettori</small></div><div class="stat-card"><span>Articoli sul giornale</span><strong><?= (int)$stats['tot_notizie'] ?></strong><small>Tutta la redazione</small></div></div>
  <div class="panel-heading"><div><span class="section-kicker">IL TUO LAVORO</span><h2>Le mie pubblicazioni<span class="heading-point">.</span></h2></div><a href="nuova_notizia.php">Nuovo articolo →</a></div>
  <?php if (!$myArticles): ?><div class="empty-state"><h3>Non hai ancora scritto articoli.</h3><p>È il momento di pubblicare la tua prima notizia!</p><a class="btn btn-primary" href="nuova_notizia.php">Scrivi un articolo</a></div>
  <?php else: ?><div class="table-scroll"><table class="articles-table"><thead><tr><th>Titolo</th><th>Categorie</th><th>Data</th><th>Commenti</th><th>Stato</th><th>Azioni</th></tr></thead><tbody>
    <?php foreach ($myArticles as $row): ?><tr><td><strong><?= h($row['titolo']) ?></strong><small><?= h(excerpt($row['abstract'], 80)) ?></small></td><td><?= h($row['categorie'] ?? '') ?></td><td><?= h(pretty_date($row['data_pubblicazione'])) ?></td><td><?= (int)$row['num_commenti'] ?></td><td><span class="status-tag <?= strtotime($row['data_pubblicazione']) <= time() ? '' : 'pending' ?>"><?= strtotime($row['data_pubblicazione']) <= time() ? 'Pubblicata' : 'Programmata' ?></span></td><td><div class="article-row-actions">
      <?php if (strtotime($row['data_pubblicazione']) <= time()): ?><a class="article-row-open" href="notizia.php?id=<?= (int)$row['id'] ?>">Apri ↗</a><?php else: ?><span class="article-row-scheduled">Programmato</span><?php endif; ?>
      <a class="article-row-delete" href="elimina_notizia.php?id=<?= (int)$row['id'] ?>" aria-label="Elimina la notizia <?= h($row['titolo']) ?>">Elimina</a>
    </div></td></tr><?php endforeach; ?>
  </tbody></table></div><?php endif; ?>
  <p class="dashboard-note">Puoi eliminare le notizie che hai scritto (anche quelle programmate), dopo una conferma. La cancellazione elimina anche i commenti e i voti collegati. Gli articoli programmati diventano visibili alla data scelta.</p>
</section>
<?php include __DIR__ . '/includes/footer.php'; ?>
