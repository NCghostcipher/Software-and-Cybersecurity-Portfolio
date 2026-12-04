<?php
require_once __DIR__ . '/includes/bootstrap.php';
$id = int_param('id');
$article = query_one('SELECT n.*, r.nickname, r.id AS redattore_id,
 (SELECT COUNT(*) FROM voti_notizie WHERE notizia_id=n.id AND voto=1) AS positivi,
 (SELECT COUNT(*) FROM voti_notizie WHERE notizia_id=n.id AND voto=-1) AS negativi
 FROM notizie n JOIN redattori r ON r.id=n.autore_id WHERE n.id=? AND n.data_pubblicazione<=NOW()', 'i', [$id]);
if (!$article) { http_response_code(404); $page_title='Notizia non trovata'; include __DIR__ . '/includes/header.php'; echo '<div class="container error-page"><h1>Notizia non trovata</h1><p>Non è stata pubblicata o non esiste.</p><a class="btn btn-primary" href="index.php">Torna alle notizie</a></div>'; include __DIR__ . '/includes/footer.php'; exit; }
$cats = news_categories($id);
$comments = query_all('SELECT c.*, r.nickname,
 (SELECT COUNT(*) FROM voti_commenti WHERE commento_id=c.id AND voto=1) AS positivi,
 (SELECT COUNT(*) FROM voti_commenti WHERE commento_id=c.id AND voto=-1) AS negativi
 FROM commenti c LEFT JOIN redattori r ON r.id=c.autore_id WHERE c.notizia_id=? ORDER BY c.data_pubblicazione DESC, c.id DESC', 'i', [$id]);
$myVote = query_one('SELECT voto FROM voti_notizie WHERE notizia_id=? AND votante_hash=?', 'is', [$id, vote_hash()]);
$page_title = $article['titolo'];
$primarySlug = $cats ? $cats[0]['slug'] : 'scuola';
include __DIR__ . '/includes/header.php';
?>
<div class="article-page container">
 <nav class="breadcrumbs" aria-label="Percorso"><a href="index.php">Home</a><span>›</span><a href="index.php#ultime">Notizie</a><span>›</span><span>Articolo</span></nav>
 <div class="article-layout">
  <article class="article-main">
    <div class="article-intro">
      <div class="article-tags"><?php foreach ($cats as $cat): ?><a class="tag" href="index.php?categoria=<?= (int)$cat['id'] ?>#ultime"><?= h($cat['nome']) ?></a><?php endforeach; ?></div>
      <h1><?= h($article['titolo']) ?></h1>
      <p class="article-lead"><?= h($article['abstract']) ?></p>
      <?php if (logged_in() && (int)$_SESSION['editor_id'] === (int)$article['autore_id']): ?>
      <div class="article-owner-actions"><a class="article-row-delete" href="elimina_notizia.php?id=<?= (int)$article['id'] ?>">Elimina questa notizia</a></div>
      <?php endif; ?>
      <div class="article-byline"><div class="author-circle"><?= h(strtoupper(substr($article['nickname'],0,1))) ?></div><div><strong><?= h($article['nickname']) ?></strong><span>Redattore ITSOS News</span></div><span class="byline-divider"></span><time datetime="<?= h($article['data_pubblicazione']) ?>"><?= h(pretty_date($article['data_pubblicazione'], true)) ?></time></div>
    </div>
    <div class="article-cover theme-<?= h(slug_class($primarySlug)) ?>"><div class="feature-pattern"></div><span class="article-cover-brand">ITSOS NEWS · MARIE CURIE</span><span class="article-cover-initial">N<span>.</span></span><span class="article-cover-foot">LA VOCE DELLA SCUOLA</span></div>
    <div class="article-body"><?php foreach (preg_split('/\R{2,}/u', trim($article['descrizione_lunga'])) as $paragraph): ?><p><?= nl2br(h(trim($paragraph))) ?></p><?php endforeach; ?></div>
    <section class="vote-panel" id="voti" aria-label="Votazione notizia">
      <div class="vote-panel-copy"><span class="section-kicker">LA TUA OPINIONE</span><h2>Che ne pensi di questa notizia?</h2><p>Il tuo voto è anonimo e puoi cambiarlo in qualsiasi momento.</p></div>
      <div class="vote-actions"><div class="vote-numbers"><strong><?= h(score_icon($article['positivi'], $article['negativi'])) ?> <?= h(score_display($article['positivi'], $article['negativi'])) ?></strong><span><?= (int)$article['positivi'] ?> positivi · <?= (int)$article['negativi'] ?> negativi</span></div><div class="vote-buttons">
        <form action="vota.php" method="post"><?php csrf_field(); ?><input type="hidden" name="tipo" value="notizia"><input type="hidden" name="elemento_id" value="<?= $id ?>"><input type="hidden" name="voto" value="1"><button class="vote-button <?= (int)($myVote['voto'] ?? 0) === 1 ? 'is-active' : '' ?>" type="submit" aria-label="Vota positivo" aria-pressed="<?= (int)($myVote['voto'] ?? 0) === 1 ? 'true':'false' ?>">👍 <span><?= (int)$article['positivi'] ?></span></button></form>
        <form action="vota.php" method="post"><?php csrf_field(); ?><input type="hidden" name="tipo" value="notizia"><input type="hidden" name="elemento_id" value="<?= $id ?>"><input type="hidden" name="voto" value="-1"><button class="vote-button <?= (int)($myVote['voto'] ?? 0) === -1 ? 'is-active' : '' ?>" type="submit" aria-label="Vota negativo" aria-pressed="<?= (int)($myVote['voto'] ?? 0) === -1 ? 'true':'false' ?>">👎 <span><?= (int)$article['negativi'] ?></span></button></form>
      </div></div>
    </section>
    <section class="comments-section" id="commenti">
      <div class="comments-heading"><div><span class="section-kicker">PARLIAMONE</span><h2>La conversazione<span class="heading-point">.</span></h2></div><span class="comment-count"><?= count($comments) ?> <?= count($comments)===1 ? 'commento':'commenti' ?></span></div>
      <div class="comment-form-card"><h3>Lascia un commento</h3><p>Non serve registrarsi. Condividi la tua opinione in modo rispettoso.</p>
        <form method="post" action="commenta.php" class="stacked-form"><?php csrf_field(); ?><input type="hidden" name="notizia_id" value="<?= $id ?>">
          <?php if (!logged_in()): ?><label for="nome">Nome o nickname <small>(facoltativo, puoi restare anonimo)</small></label><input id="nome" name="nome" type="text" maxlength="60" placeholder="Anonimo" autocomplete="nickname"><?php else: ?><div class="logged-comment">Commenterai come <strong><?= h(current_editor_name()) ?></strong> (redattore)</div><?php endif; ?>
          <label for="oggetto">Oggetto <span aria-hidden="true">*</span></label><input id="oggetto" name="oggetto" type="text" minlength="3" maxlength="120" required placeholder="Di cosa vuoi parlare?">
          <label for="descrizione">Il tuo commento <span aria-hidden="true">*</span></label><textarea id="descrizione" name="descrizione" rows="5" minlength="5" maxlength="2500" required placeholder="Scrivi qui il tuo messaggio..."></textarea>
          <div class="form-foot"><span>* Campi obbligatori</span><button class="btn btn-primary" type="submit">Pubblica commento ↗</button></div>
        </form>
      </div>
      <div class="comments-list">
        <?php if (!$comments): ?><div class="empty-comments">Ancora nessun commento. Inizia tu la conversazione!</div><?php endif; ?>
        <?php foreach ($comments as $comment): ?>
        <article class="comment" id="commento-<?= (int)$comment['id'] ?>">
          <div class="comment-avatar"><?= h(strtoupper(substr($comment['nickname'] ?? $comment['nome_ospite'] ?? 'Anonimo',0,1))) ?></div>
          <div class="comment-inner">
            <div class="comment-top"><div><strong><?= h($comment['nickname'] ?? $comment['nome_ospite'] ?? 'Anonimo') ?></strong><?php if ($comment['nickname'] !== null): ?> <span class="editor-badge">REDATTORE</span><?php endif; ?><small><?= h(pretty_date($comment['data_pubblicazione'], true)) ?></small></div>
              <?php if (logged_in()): ?><form method="post" action="elimina_commento.php" class="delete-comment-form"><?php csrf_field(); ?><input type="hidden" name="commento_id" value="<?= (int)$comment['id'] ?>"><button type="submit" class="delete-comment">Elimina</button></form><?php endif; ?>
            </div>
            <h3><?= h($comment['oggetto']) ?></h3><p><?= nl2br(h($comment['descrizione'])) ?></p>
            <div class="comment-votes"><span class="comment-score"><?= h(score_icon($comment['positivi'], $comment['negativi'])) ?> <?= h(score_display($comment['positivi'], $comment['negativi'])) ?></span>
              <form method="post" action="vota.php"><?php csrf_field(); ?><input type="hidden" name="tipo" value="commento"><input type="hidden" name="elemento_id" value="<?= (int)$comment['id'] ?>"><input type="hidden" name="voto" value="1"><button type="submit" aria-label="Vota commento positivo">👍 <?= (int)$comment['positivi'] ?></button></form>
              <form method="post" action="vota.php"><?php csrf_field(); ?><input type="hidden" name="tipo" value="commento"><input type="hidden" name="elemento_id" value="<?= (int)$comment['id'] ?>"><input type="hidden" name="voto" value="-1"><button type="submit" aria-label="Vota commento negativo">👎 <?= (int)$comment['negativi'] ?></button></form>
            </div>
          </div>
        </article>
        <?php endforeach; ?>
      </div>
    </section>
  </article>
  <aside class="article-sidebar"><div class="sidebar-sticky"><div class="sidebar-box"><span class="section-kicker">SULLA NOTIZIA</span><h3>In breve</h3><p><?= h($article['abstract']) ?></p><div class="sidebar-meta"><span>Pubblicata il</span><strong><?= h(pretty_date($article['data_pubblicazione'])) ?></strong></div><div class="sidebar-meta"><span>Scritta da</span><strong><?= h($article['nickname']) ?></strong></div><div class="sidebar-meta"><span>Discussione</span><strong><?= count($comments) ?> commenti</strong></div><a href="#commenti" class="btn btn-outline btn-full">Vai ai commenti ↓</a></div><a class="back-news" href="index.php#ultime">← Torna a tutte le notizie</a></div></aside>
 </div>
</div>
<?php include __DIR__ . '/includes/footer.php'; ?>
