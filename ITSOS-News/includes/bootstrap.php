<?php
require_once __DIR__ . '/../config.php';

if (session_status() !== PHP_SESSION_ACTIVE) {
    $https = !empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off';
    session_set_cookie_params([
        'lifetime' => 0, 'path' => '/', 'httponly' => true,
        'secure' => $https, 'samesite' => 'Lax'
    ]);
    session_start();
}

date_default_timezone_set('Europe/Rome');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: SAMEORIGIN');
header('Referrer-Policy: strict-origin-when-cross-origin');

// Identificatore casuale persistente del browser, NON l'IP e NON un login.
// Permette un solo voto per browser su ciascun elemento (modificabile).
if (empty($_COOKIE['itsos_vote_id']) ||
    !preg_match('/^[a-f0-9]{64}$/', $_COOKIE['itsos_vote_id'])) {
    $voteId = bin2hex(random_bytes(32));
    setcookie('itsos_vote_id', $voteId, [
        'expires' => time() + 365 * 24 * 3600,
        'path' => '/', 'httponly' => true,
        'secure' => !empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off',
        'samesite' => 'Lax'
    ]);
    $_COOKIE['itsos_vote_id'] = $voteId;
}

function db() {
    static $conn = null;
    if ($conn !== null) return $conn;
    mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
    try {
        $conn = mysqli_connect(DB_HOST, DB_USER, DB_PASSWORD, DB_NAME);
        mysqli_set_charset($conn, 'utf8mb4');
        $offset = date('P');
        mysqli_query($conn, "SET time_zone = '$offset'");
    } catch (mysqli_sql_exception $e) {
        http_response_code(503);
        error_log('ITSOS News database: ' . $e->getMessage());
        exit('<!doctype html><html lang="it"><meta charset="utf-8"><title>Database non disponibile</title><body style="font:16px Arial;padding:40px;max-width:620px;margin:auto"><h1>Database non disponibile</h1><p>Controlla che MySQL sia avviato e che <code>config.php</code> contenga i dati corretti. Importa anche <code>database/itsos_news.sql</code>.</p><a href="index.php">Riprova</a></body></html>');
    }
    return $conn;
}

function query_all($sql, $types = '', $params = []) {
    $stmt = mysqli_prepare(db(), $sql);
    if ($types !== '') mysqli_stmt_bind_param($stmt, $types, ...$params);
    mysqli_stmt_execute($stmt);
    $result = mysqli_stmt_get_result($stmt);
    $rows = $result ? mysqli_fetch_all($result, MYSQLI_ASSOC) : [];
    if ($result) mysqli_free_result($result);
    mysqli_stmt_close($stmt);
    return $rows;
}
function query_one($sql, $types = '', $params = []) {
    $rows = query_all($sql, $types, $params);
    return $rows[0] ?? null;
}
function query_run($sql, $types = '', $params = []) {
    $stmt = mysqli_prepare(db(), $sql);
    if ($types !== '') mysqli_stmt_bind_param($stmt, $types, ...$params);
    mysqli_stmt_execute($stmt);
    $id = mysqli_insert_id(db());
    mysqli_stmt_close($stmt);
    return $id;
}
function h($text) { return htmlspecialchars((string)$text, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8'); }
function int_param($key, $fallback = 0) { return max(0, filter_var($_GET[$key] ?? $fallback, FILTER_VALIDATE_INT) ?: 0); }
function redirect($url) { header('Location: ' . $url, true, 303); exit; }
function logged_in() { return isset($_SESSION['editor_id']); }
function current_editor_name() { return $_SESSION['editor_nickname'] ?? ''; }
function require_editor() {
    if (!logged_in()) { flash('warning', 'Accedi come redattore per continuare.'); redirect('login.php'); }
}
function csrf_token() {
    if (empty($_SESSION['csrf_token'])) $_SESSION['csrf_token'] = bin2hex(random_bytes(32));
    return $_SESSION['csrf_token'];
}
function csrf_field() { echo '<input type="hidden" name="csrf" value="' . h(csrf_token()) . '">'; }
function verify_csrf() {
    if (!hash_equals(csrf_token(), (string)($_POST['csrf'] ?? ''))) {
        http_response_code(419);
        exit('Richiesta non valida. Aggiorna la pagina e riprova.');
    }
}
function require_post() { if ($_SERVER['REQUEST_METHOD'] !== 'POST') { http_response_code(405); exit('Metodo non consentito.'); } }
function flash($type, $message) { $_SESSION['flash'] = ['type' => $type, 'message' => $message]; }
function consume_flash() { $f = $_SESSION['flash'] ?? null; unset($_SESSION['flash']); return $f; }
function pretty_date($timestamp, $withTime = false) {
    if (!$timestamp) return '';
    $months = [1=>'gennaio','febbraio','marzo','aprile','maggio','giugno','luglio','agosto','settembre','ottobre','novembre','dicembre'];
    $t = strtotime($timestamp);
    return date('j', $t) . ' ' . $months[(int)date('n',$t)] . ' ' . date('Y', $t) . ($withTime ? ' · ' . date('H:i', $t) : '');
}
function excerpt($text, $length = 155) {
    $text = trim(preg_replace('/\s+/u',' ', (string)$text));
    if (function_exists('mb_strlen')) {
        return mb_strlen($text) > $length ? mb_substr($text, 0, $length - 1) . '…' : $text;
    }
    return strlen($text) > $length ? substr($text, 0, $length - 3) . '...' : $text;
}
function vote_hash() { return hash('sha256', $_COOKIE['itsos_vote_id']); }
function score_display($up, $down) {
    $up = (int)$up; $down = (int)$down;
    if ($up === 0 && $down === 0) return 'Nessun voto';
    if ($up > $down) return 'Opinione positiva';
    if ($down > $up) return 'Opinione negativa';
    return 'Parità di voti';
}
function score_icon($up, $down) {
    if ($up == 0 && $down == 0) return '○';
    if ($up > $down) return '👍';
    if ($down >= $up) return '👎'; // In parità non prevalgono i voti positivi.
    return '○';
}
function news_categories($id) {
    return query_all('SELECT c.id, c.nome, c.slug FROM categorie c JOIN notizie_categorie nc ON nc.categoria_id=c.id WHERE nc.notizia_id=? ORDER BY c.nome', 'i', [$id]);
}
function slug_class($slug) {
    return preg_match('/^[a-z0-9-]+$/', (string)$slug) ? $slug : 'scuola';
}
function article_available($id) {
    return query_one('SELECT id FROM notizie WHERE id=? AND data_pubblicazione<=NOW()', 'i', [$id]);
}
