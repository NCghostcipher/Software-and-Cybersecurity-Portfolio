<?php
// Variabile in ingresso: $item (riga notizia con categorie aggregate)
$categoryList = $item['categorie'] ?? 'Scuola';
$primarySlug = explode(',', (string)($item['slugs'] ?? 'scuola'))[0];
$primaryLabel = explode(',', (string)$categoryList)[0];
?>
<article class="news-card">
    <a class="news-card-cover theme-<?= h(slug_class($primarySlug)) ?>" href="notizia.php?id=<?= (int)$item['id'] ?>" aria-label="Leggi: <?= h($item['titolo']) ?>">
      <div class="cover-orb orb-one"></div><div class="cover-orb orb-two"></div>
      <span class="cover-topline">ITSOS / NEWS</span>
      <span class="cover-monogram"><?= h(strtoupper(substr($primarySlug, 0, 2))) ?></span>
      <span class="cover-bottomline">LA SCUOLA IN PRIMO PIANO <span aria-hidden="true">↗</span></span>
    </a>
    <div class="news-card-content">
        <div class="card-meta"><span class="category-label"><?= h($primaryLabel) ?></span><span class="meta-dot">·</span><time datetime="<?= h($item['data_pubblicazione']) ?>"><?= h(pretty_date($item['data_pubblicazione'])) ?></time></div>
        <h3><a href="notizia.php?id=<?= (int)$item['id'] ?>"><?= h($item['titolo']) ?></a></h3>
        <p><?= h(excerpt($item['abstract'], 140)) ?></p>
        <div class="card-foot"><span>di <?= h($item['nickname']) ?></span><span class="card-vote-totals" title="<?= h(score_display($item['positivi'], $item['negativi'])) ?>"><span class="vote-mini-up">👍 <?= (int)$item['positivi'] ?></span><span class="vote-mini-down">👎 <?= (int)$item['negativi'] ?></span></span></div>
    </div>
</article>
