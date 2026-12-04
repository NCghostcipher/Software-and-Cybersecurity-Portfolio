<?php
require_once __DIR__ . '/includes/bootstrap.php';
$page_title = 'Le notizie della scuola';

$search = trim((string)($_GET['q'] ?? ''));
$search = substr($search, 0, 120);
$category = int_param('categoria');
$sort = (string)($_GET['ordine'] ?? 'recenti');
if (!in_array($sort, ['recenti', 'votate', 'vecchie'], true)) $sort = 'recenti';
$page = max(1, int_param('pagina', 1));
$perPage = 9;
$categories = query_all('SELECT id, nome, slug FROM categorie ORDER BY ordine, nome');

$where = ' WHERE n.data_pubblicazione <= NOW() ';
$types = '';
$params = [];
if ($search !== '') {
    $where .= ' AND (n.titolo LIKE ? OR n.abstract LIKE ? OR n.descrizione_lunga LIKE ?) ';
    $like = '%' . $search . '%';
    $types .= 'sss'; $params[] = $like; $params[] = $like; $params[] = $like;
}
if ($category > 0) {
    $where .= ' AND EXISTS (SELECT 1 FROM notizie_categorie ncx WHERE ncx.notizia_id=n.id AND ncx.categoria_id=?) ';
    $types .= 'i'; $params[] = $category;
}

$countRow = query_one('SELECT COUNT(*) AS totale FROM notizie n' . $where, $types, $params);
$total = (int)$countRow['totale'];
$totalPages = max(1, (int)ceil($total / $perPage));
$page = min($page, $totalPages);
$offset = ($page - 1) * $perPage;
$ordering = [
    'recenti' => 'n.data_pubblicazione DESC, n.id DESC',
    'vecchie' => 'n.data_pubblicazione ASC, n.id ASC',
    'votate' => '(SELECT COUNT(*) FROM voti_notizie vp WHERE vp.notizia_id=n.id AND vp.voto=1) - (SELECT COUNT(*) FROM voti_notizie vn WHERE vn.notizia_id=n.id AND vn.voto=-1) DESC, n.data_pubblicazione DESC'
][$sort];
$select = 'SELECT n.id, n.titolo, n.abstract, n.data_pubblicazione, r.nickname,
  (SELECT GROUP_CONCAT(c.nome ORDER BY c.ordine SEPARATOR ",") FROM notizie_categorie nc JOIN categorie c ON c.id=nc.categoria_id WHERE nc.notizia_id=n.id) AS categorie,
  (SELECT GROUP_CONCAT(c.slug ORDER BY c.ordine SEPARATOR ",") FROM notizie_categorie nc JOIN categorie c ON c.id=nc.categoria_id WHERE nc.notizia_id=n.id) AS slugs,
  (SELECT COUNT(*) FROM voti_notizie v WHERE v.notizia_id=n.id AND v.voto=1) AS positivi,
  (SELECT COUNT(*) FROM voti_notizie v WHERE v.notizia_id=n.id AND v.voto=-1) AS negativi
FROM notizie n JOIN redattori r ON r.id=n.autore_id ';
$items = query_all($select . $where . ' ORDER BY ' . $ordering . ' LIMIT ? OFFSET ?', $types . 'ii', array_merge($params, [$perPage, $offset]));
$showFeatured = $search === '' && $category === 0 && $sort === 'recenti' && $page === 1;
$featured = $showFeatured && !empty($items) ? array_shift($items) : null;
// In prima pagina mostriamo 1 notizia grande + le altre 8, in seguito 9 per pagina.
$paramsUrl = ['q' => $search, 'categoria' => $category, 'ordine' => $sort];
function page_href($params, $page) { return 'index.php?' . http_build_query(array_merge($params, ['pagina'=>$page])) . '#ultime'; }
include __DIR__ . '/includes/header.php';
?>
<section class="hero" aria-label="Presentazione del giornale"><div class="container hero-layout">
  <div class="hero-copy">
    <div class="eyebrow"><span class="eyebrow-line"></span> IL GIORNALE DELLA NOSTRA SCUOLA</div>
    <h1>ITSOS <em>News</em></h1>
    <p class="hero-subheading">Notizie, progetti ed eventi dall'ITSOS Marie Curie</p>
    <p>Scopri le ultime novità, le attività, i progetti e le esperienze della comunità scolastica. Una voce per gli studenti e per i redattori.</p>
    <a class="hero-link" href="#ultime">Scopri le notizie <span aria-hidden="true">↗</span></a>
  </div>
  <div class="hero-art">
    <div class="hero-art-grid" aria-hidden="true"></div>
    <div class="hero-identity">
      <div class="hero-logo-frame"><img src="assets/images/logo-istituto.png" width="112" height="157" alt="Logo ITSOS Marie Curie"></div>
      <div class="hero-identity-type"><small>LA VOCE DELL'ISTITUTO</small><strong>ITSOS<br><span>NEWS.</span></strong><span class="hero-identity-rule"></span><p>Cernusco sul Naviglio</p></div>
    </div>
    <div class="hero-art-bottom"><span>SCUOLA · TECNOLOGIA · CULTURA</span><span><?= date('Y') ?></span></div>
  </div>
</div></section>

<?php if ($featured): ?>
<section class="container featured-area" aria-label="Notizia in primo piano">
  <div class="section-heading"><div><span class="section-kicker">DA NON PERDERE</span><h2>In primo piano<span class="heading-point">.</span></h2></div><span class="section-aside">La notizia del momento — <strong>01</strong></span></div>
  <article class="featured-news">
    <a href="notizia.php?id=<?= (int)$featured['id'] ?>" class="featured-visual theme-<?= h(slug_class(explode(',', (string)$featured['slugs'])[0])) ?>" aria-label="Leggi: <?= h($featured['titolo']) ?>"><div class="feature-pattern"></div><span class="featured-label">ITSOS NEWS / IN EVIDENZA</span><span class="featured-big-type">N<span>.</span></span><span class="featured-bottom">STORIE CHE FANNO NOTIZIA <span>↗</span></span></a>
    <div class="featured-content"><span class="label-feature">★ STORIA IN EVIDENZA</span><div class="card-meta"><span class="category-label"><?= h(explode(',', (string)$featured['categorie'])[0]) ?></span><span class="meta-dot">·</span><time datetime="<?= h($featured['data_pubblicazione']) ?>"><?= h(pretty_date($featured['data_pubblicazione'])) ?></time></div><h3><a href="notizia.php?id=<?= (int)$featured['id'] ?>"><?= h($featured['titolo']) ?></a></h3><p><?= h($featured['abstract']) ?></p><div class="featured-votes" aria-label="Valutazioni della notizia"><span class="vote-mini-up">👍 <?= (int)$featured['positivi'] ?></span><span class="vote-mini-down">👎 <?= (int)$featured['negativi'] ?></span><span class="featured-vote-label"><?= h(score_display($featured['positivi'], $featured['negativi'])) ?></span></div><div class="featured-author"><div class="author-circle"><?= h(strtoupper(substr($featured['nickname'], 0, 1))) ?></div><span><small>ARTICOLO DI</small><strong><?= h($featured['nickname']) ?></strong></span><a href="notizia.php?id=<?= (int)$featured['id'] ?>" class="round-arrow" aria-label="Leggi l'articolo">↗</a></div></div>
  </article>
</section>
<?php endif; ?>

<section class="container listing-area" id="ultime">
  <div class="section-heading"><div><span class="section-kicker">TUTTI GLI AGGIORNAMENTI</span><h2><?= $search !== '' ? 'Risultati di ricerca' : 'Ultime notizie' ?><span class="heading-point">.</span></h2></div><span class="section-aside"><?= $total ?> <?= $total === 1 ? 'articolo' : 'articoli' ?> disponibili</span></div>
  <form class="filter-bar" method="get" action="index.php#ultime" role="search">
    <label class="search-field"><span class="sr-only">Cerca notizie</span><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7"></circle><path d="m16 16 5 5"></path></svg><input name="q" type="search" placeholder="Cerca tra le notizie, i progetti, le persone..." value="<?= h($search) ?>"></label>
    <label class="select-field"><span class="sr-only">Categoria</span><select name="categoria"><option value="0">Tutte le categorie</option><?php foreach ($categories as $cat): ?><option value="<?= (int)$cat['id'] ?>" <?= $category === (int)$cat['id'] ? 'selected' : '' ?>><?= h($cat['nome']) ?></option><?php endforeach; ?></select></label>
    <label class="select-field sort-field"><span class="sr-only">Ordina</span><select name="ordine"><option value="recenti" <?= $sort === 'recenti' ? 'selected' : '' ?>>Più recenti</option><option value="votate" <?= $sort === 'votate' ? 'selected' : '' ?>>Più votate</option><option value="vecchie" <?= $sort === 'vecchie' ? 'selected' : '' ?>>Meno recenti</option></select></label>
    <button type="submit" class="btn btn-primary">Cerca <span aria-hidden="true">→</span></button>
    <?php if ($search !== '' || $category > 0 || $sort !== 'recenti'): ?><a href="index.php#ultime" class="clear-filters">Azzera</a><?php endif; ?>
  </form>
  <?php if (!$items && !$featured): ?>
    <div class="empty-state"><span class="empty-emoji">⌕</span><h3>Nessuna notizia trovata</h3><p>Prova un termine diverso o cambia la categoria.</p><a class="btn btn-outline" href="index.php#ultime">Mostra tutte le notizie</a></div>
  <?php else: ?>
    <div class="news-grid"><?php foreach ($items as $item) include __DIR__ . '/includes/news_card.php'; ?></div>
    <?php if ($totalPages > 1): ?><nav class="pagination" aria-label="Pagine delle notizie">
       <?php if ($page > 1): ?><a href="<?= h(page_href($paramsUrl, $page-1)) ?>">← Precedente</a><?php endif; ?>
       <span>Pagina <?= $page ?> di <?= $totalPages ?></span>
       <?php if ($page < $totalPages): ?><a href="<?= h(page_href($paramsUrl, $page+1)) ?>">Successiva →</a><?php endif; ?>
    </nav><?php endif; ?>
  <?php endif; ?>
</section>
<section class="container bottom-cta"><div><span class="section-kicker">HAI UNA NOTIZIA DA RACCONTARE?</span><h2>Ogni storia conta.</h2><p>Il giornale scolastico è fatto di voci e punti di vista. Scopri le novità e partecipa alla conversazione.</p></div><a href="index.php#ultime" class="btn btn-white">Leggi il giornale <span aria-hidden="true">↗</span></a></section>
<?php include __DIR__ . '/includes/footer.php'; ?>
