<?php
$page_title = $page_title ?? APP_NAME;
$nav_categories = query_all('SELECT id, nome, slug FROM categorie ORDER BY ordine, nome');
$flash_message = consume_flash();
?>
<!doctype html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="description" content="ITSOS News: il giornale digitale della comunità scolastica Marie Curie di Cernusco sul Naviglio.">
    <meta name="theme-color" content="#07528e">
    <title><?= h($page_title) ?> | ITSOS News</title>
    <link rel="icon" type="image/png" href="assets/images/logo-istituto.png?v=2">
    <link rel="stylesheet" href="assets/css/style.css?v=3">
    <script src="assets/js/main.js" defer></script>
</head>
<body>
<a class="skip-link" href="#contenuto">Vai al contenuto</a>
<div class="top-strip"><div class="container top-strip-inner"><span><span class="live-dot"></span> La voce della nostra scuola</span><span>ITSOS Marie Curie · Cernusco sul Naviglio</span></div></div>
<header class="site-header">
    <div class="container header-main">
        <a href="index.php" class="brand" aria-label="ITSOS News, torna alla home">
            <img class="brand-mark brand-school-logo" src="assets/images/logo-istituto.png" width="56" height="78" alt="Logo dell’istituto ITSOS Marie Curie">
            <span class="brand-type"><strong>ITSOS <span>News</span></strong><small>Il giornale online dell'ITSOS Marie Curie</small></span>
        </a>
        <div class="header-actions">
            <?php if (logged_in()): ?>
                <a class="user-pill" href="dashboard.php"><span class="avatar-mini">✦</span> <?= h(current_editor_name()) ?></a>
                <a class="btn btn-primary btn-sm" href="nuova_notizia.php">+ Scrivi notizia</a>
                <form action="logout.php" method="post" class="inline-form"><?php csrf_field(); ?><button class="btn btn-ghost btn-sm" type="submit">Esci</button></form>
            <?php else: ?>
                <span class="reader-status">Giornale scolastico</span>
                <a class="btn btn-editor btn-sm" href="login.php">♙ &nbsp; Login redattori <span aria-hidden="true">↗</span></a>
            <?php endif; ?>
        </div>
        <button class="nav-toggle" aria-expanded="false" aria-controls="nav-menu" aria-label="Apri menu"><span></span><span></span><span></span></button>
    </div>
    <nav class="main-nav" id="nav-menu" aria-label="Menu principale">
        <div class="container nav-inner">
            <a href="index.php" class="nav-all">⌂ &nbsp; Home</a><a href="index.php#ultime">Notizie</a>
            <?php foreach ($nav_categories as $navCat): ?>
                <a href="index.php?categoria=<?= (int)$navCat['id'] ?>#ultime"><?= h($navCat['nome']) ?></a>
            <?php endforeach; ?>
        </div>
    </nav>
</header>
<?php if ($flash_message): ?>
<div class="container"><div class="alert alert-<?= h($flash_message['type']) ?>" role="status"><?= h($flash_message['message']) ?><button class="alert-close" aria-label="Chiudi messaggio" type="button">×</button></div></div>
<?php endif; ?>
<main id="contenuto">
