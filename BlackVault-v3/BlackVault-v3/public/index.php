<?php
declare(strict_types=1);
require dirname(__DIR__).'/private/engine.php';
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header('Referrer-Policy: no-referrer');
header('Cache-Control: no-store, max-age=0');
header('Content-Security-Policy: default-src \'self\'; script-src \'self\'; style-src \'self\'; img-src \'self\' data:; connect-src \'self\'; object-src \'none\'; base-uri \'none\'; form-action \'self\'; frame-ancestors \'none\'');
$path=parse_url((string)($_SERVER['REQUEST_URI'] ?? '/'), PHP_URL_PATH) ?: '/';
if (!is_string($path)) $path='/';
handle_special($path);
if (!ok_config()) respond_error_page(503, 'Servizio in manutenzione');
if (!invited() && $path!=='/') respond_error_page(404);
if ($path==='/staff/auth-bridge') {
    if (step()===0 && !empty(state()['robots'])) transition(0,1);
    if(step()<1) respond_error_page(404);
    if(step()>=2) { header('Location: /office', true, 302); exit; }
}
if(str_starts_with($path, '/office') && step()<2) respond_error_page(404);
if ($path==='/office/search' && step()<3) respond_error_page(404);
if ($path==='/office/document' && step()<4) respond_error_page(404);
if ($path==='/office/retention' && step()<5) respond_error_page(404);
if ($path==='/office/export' && step()<6) respond_error_page(404);
$valid=['/','/staff/auth-bridge','/office','/office/audit','/office/search','/office/document','/office/retention','/office/export'];
if (!in_array($path,$valid,true)) respond_error_page(404);
$doc = $path==='/office/document' ? handle_document() : null;
$office = str_starts_with($path,'/office');
function active(string $route, string $path): string { return $route===$path?'active':''; }
?><!doctype html>
<html lang="it"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#080f1b"><title>BlackVault | Document Intelligence</title><link rel="stylesheet" href="/assets/site.css"><script defer src="/assets/app.js"></script></head>
<body>
<div class="ambient" aria-hidden="true"></div>
<header class="header"><a href="<?= $office?'/office':'/' ?>" class="brand"><span class="glyph">◈</span><span>BLACK<span>VAULT</span><small>DOCUMENT INTELLIGENCE</small></span></a><div class="head-right"><span class="live"><i></i> NETWORK OPERATIONAL</span><?php if($office): ?><button type="button" class="linkish" id="logout">Disconnetti</button><?php endif; ?></div></header>
<?php if($office): ?>
<div class="app-shell"><aside class="app-nav"><div class="nav-eyebrow">INTERNAL NETWORK</div><div class="account"><div class="avatar">OP</div><div><strong>operator</strong><small>Analyst / division 08</small></div></div>
<nav><a class="<?= active('/office',$path) ?>" href="/office">▦ <span>Panoramica</span></a><a class="<?= active('/office/audit',$path) ?>" href="/office/audit">≡ <span>Registro audit</span></a><a class="<?= active('/office/search',$path) ?>" href="/office/search">⌕ <span>Ricerca archivio</span></a><a class="<?= active('/office/document',$path) ?>" href="/office/document?id=341">▤ <span>Fascicoli</span></a><a class="<?= active('/office/retention',$path) ?>" href="/office/retention">⬡ <span>Conservazione</span></a></nav>
<div class="nav-foot">ARCHIVE v4.8.2<br>Division 08 / EU-NORTH</div></aside>
<main class="app-main">
<?php if ($path==='/office'): ?>
<div class="page-eyebrow">BLACKVAULT / OPERATIONS</div><h1>Panoramica archivio</h1><p class="lead">Stato dei servizi documentali e attività recenti dell'utenza operativa.</p>
<div class="stats"><div class="stat"><small>ARCHIVE NODE</small><b>EU-08</b><span class="subtle">Replica disponibile</span></div><div class="stat"><small>DOCUMENT SERVICE</small><b>ONLINE</b><span class="subtle">Indice disponibile</span></div><div class="stat"><small>AUDIT RELAY</small><b class="amber"><?= step()===2?'OUT OF SYNC':'ACTIVE' ?></b><span class="subtle">Registro eventi</span></div></div>
<div class="split"><section class="panel"><div class="panel-head"><h2>Attività operative</h2><span class="micro">UTC +01</span></div><div class="activity"><div><time>09:41</time><span>Rotazione sessione operatore</span><em>INFO</em></div><div><time>09:39</time><span>Verifica integrità archivio</span><em>SUCCESS</em></div><div><time>08:52</time><span>Trasferimento repository Q3</span><em>FILE</em></div></div></section><section class="panel"><div class="panel-head"><h2>Notifiche del sistema</h2></div><?php if(step()===2):?><div class="notice warning"><strong>Audit proxy — riconciliazione in sospeso</strong><p>La copia di registro è disponibile. Il controllo di corrispondenza tra richiesta e risposta non è completato.</p><a class="textlink" href="/office/audit">Registro audit</a></div><?php else: ?><div class="notice"><strong>Servizi di indicizzazione disponibili</strong><p>Le attività documentali sono registrate nei sistemi di archiviazione interni.</p></div><?php endif;?></section></div>
<?php elseif($path==='/office/audit'): ?>
<div class="page-eyebrow">OPERATIONS / EVENT LOG</div><h1>Registro audit</h1><p class="lead">Eventi dell'edge proxy e verifica dei riferimenti di trasmissione.</p><section class="panel reading"><div class="panel-head"><h2>Relay log — edge-proxy-02</h2><span class="status"><i></i> SESSION LOG</span></div><p class="subtle">Il registro viene recuperato tramite il servizio interno di telemetria.</p><button class="btn" id="audit-fetch">Aggiorna registro</button><pre id="audit-log" class="log">Nessun evento caricato.</pre><form id="audit-form"><label for="trace">ID di riconciliazione</label><div class="inline-form"><input id="trace" name="trace" type="text" placeholder="ID rilevato" autocomplete="off" maxlength="100" required><button class="btn" type="submit">Sincronizza</button></div><div class="feedback" aria-live="polite"></div></form></section>
<?php elseif($path==='/office/search'): ?>
<div class="page-eyebrow">ARCHIVE / QUERY</div><h1>Ricerca documentale</h1><p class="lead">Interroga l'indice legacy dei fascicoli amministrativi.</p><section class="panel reading"><div class="panel-head"><h2>Archivio storico</h2><span class="micro">QUERY ENGINE 1.3 / LEGACY</span></div><form id="search-form"><label for="term">Termine di ricerca</label><div class="inline-form"><input id="term" name="term" placeholder="Titolo, riferimento, proprietario..." autocomplete="off" maxlength="180" required><button class="btn" type="submit">Ricerca</button></div><div class="feedback" aria-live="polite"></div></form><div class="result-list" id="search-results"><?php if(step()>=4): ?><a href="/office/document?id=341" class="record"><span>341</span><b>Inventario trasferimenti Q3</b><small>Internal</small></a><a href="/office/document?id=352" class="record"><span>352</span><b>Verbale verifica standard</b><small>Internal</small></a><?php else: ?><div class="empty">L'indice non è stato ancora interrogato.</div><?php endif; ?></div></section>
<?php elseif($path==='/office/document' && $doc!==null): ?>
<div class="page-eyebrow">ARCHIVE / FILE <?= (int)$doc['id'] ?></div><h1><?= h($doc['title']) ?></h1><p class="lead">Informazioni originali estratte dal sistema documentale.</p><section class="panel document"><div class="doc-top"><span class="file-icon">▤</span><div><strong>REFERENCE: <?= (int)$doc['id'] ?></strong><small>Classificazione <?= h($doc['class']) ?></small></div><span class="pill"><?= h($doc['class']) ?></span></div><div class="doc-meta"><span>PROPRIETARIO<b><?= h($doc['owner']) ?></b></span><span>STATO<b>Archiviato</b></span><span>SISTEMA<b>Archive 4.8</b></span></div><pre class="document-body"><?= h($doc['body']) ?></pre></section>
<?php elseif($path==='/office/retention'): ?>
<div class="page-eyebrow">ARCHIVE / RETENTION</div><h1>Conservazione digitale</h1><p class="lead">Acquisizione del sigillo di custodia relativo ai fascicoli trasferiti.</p><section class="panel reading"><div class="panel-head"><h2>Verifica sigillo</h2><span class="micro">DOCUMENT VALIDATION</span></div><form id="retention-form"><label for="seal">Sigillo di custodia</label><div class="inline-form"><input id="seal" name="seal" maxlength="100" autocomplete="off" placeholder="Identificativo sigillo" required><button class="btn" type="submit">Convalida</button></div><div class="feedback" aria-live="polite"></div></form></section>
<?php elseif($path==='/office/export'): ?>
<div class="page-eyebrow">ARCHIVE / EXPORT</div><h1>Esportazione completata</h1><p class="lead">L'attestazione digitale è stata prodotta dal servizio di conservazione.</p><section class="panel reading"><div class="panel-head"><h2>Evidence receipt</h2><span class="status"><i></i> VERIFIED</span></div><div class="flag" id="export-code">Preparazione attestazione...</div><p class="subtle">Identificativo associato all'esportazione documentale.</p></section>
<?php endif; ?></main></div>
<?php elseif(!invited()): ?>
<main class="access-shell"><div class="access-copy"><div class="eyebrow">SECURE ACCESS / BLACKVAULT</div><h1>Gestione documentale.<br><em>Riservata.</em></h1><p>Un ambiente dedicato ai sistemi di intelligence documentale e al controllo dei flussi riservati.</p><div class="lines"><span>◉ Endpoint protetto</span><span>◉ Archiviazione interna</span><span>◉ Protocollo di accesso privato</span></div></div><section class="access-box"><div class="box-overline">ACCESS CONTROL</div><h2>Area riservata</h2><p>Questa istanza richiede un invito.</p><form id="invite-form"><label for="access-code">Codice di invito</label><input name="code" id="access-code" type="password" required autocomplete="off" maxlength="200" placeholder="Codice di accesso"><button class="btn" type="submit">Continua <span>→</span></button><div class="feedback" aria-live="polite"></div></form></section></main>
<?php elseif($path==='/staff/auth-bridge'): ?>
<main class="login-shell"><section class="login-intro"><div class="eyebrow">BV / INTERNAL IDENTITY</div><h1>Staff authentication</h1><p>Gateway dedicato alle utenze migrate dal portale legacy.</p><div class="muted-note">IDENTITY BRIDGE : AUTH-2013 / ACTIVE</div></section><section class="access-box"><div class="box-overline">OPERATOR PORTAL</div><h2>Accesso intranet</h2><form id="login-form"><label for="username">Utente</label><input id="username" name="username" value="operator" maxlength="100" autocomplete="off" required><label for="password">Password</label><input id="password" name="password" type="password" autocomplete="off" maxlength="180" required placeholder="Password"><button class="btn" type="submit">Accedi <span>→</span></button><div class="feedback" aria-live="polite"></div></form><p class="auth-version">AUTH ADAPTER v1.3 · LEGACY MODE</p></section></main>
<?php else: ?>
<main class="corporate"><div class="page-eyebrow">DOCUMENT INTELLIGENCE / SINCE 2013</div><h1>La conoscenza è<br><em>una responsabilità.</em></h1><p>BlackVault sviluppa tecnologie di indicizzazione, conservazione e trattamento dei documenti riservati per organizzazioni con processi documentali complessi.</p><div class="corporate-cards"><article><span>01 / INDEX</span><h2>Ricerca</h2><p>Metadati coerenti e documenti accessibili attraverso un unico modello organizzativo.</p></article><article><span>02 / ASSURANCE</span><h2>Integrità</h2><p>Controlli di audit, tracciabilità e custodia per l'intero ciclo documentale.</p></article><article><span>03 / TRANSFER</span><h2>Conservazione</h2><p>Processi di trasferimento e archiviazione nel rispetto delle politiche interne.</p></article></div><div class="corp-footer">BLACKVAULT SYSTEMS · DIVISION 08 · INTERNAL PORTAL MIGRATION / 2013</div></main>
<?php endif; ?>
<footer class="footer"><span>© BLACKVAULT SYSTEMS</span><span>ARCHIVE INTEGRITY · EUROPEAN NETWORK</span></footer>
</body></html>
