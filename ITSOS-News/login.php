<?php
require_once __DIR__ . '/includes/bootstrap.php';
if (logged_in()) redirect('dashboard.php');
$error = '';
$email = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $email = trim((string)($_POST['email'] ?? ''));
    $password = (string)($_POST['password'] ?? '');
    $attempts = (int)($_SESSION['login_attempts'] ?? 0);
    $blockedUntil = (int)($_SESSION['login_blocked_until'] ?? 0);
    if ($blockedUntil > time()) {
        $error = 'Troppi tentativi. Riprova tra qualche minuto.';
    } elseif (!filter_var($email, FILTER_VALIDATE_EMAIL) || $password === '') {
        $error = 'Inserisci email e password valide.';
    } else {
        $redattore = query_one('SELECT id, email, nickname, password_hash FROM redattori WHERE email=? LIMIT 1', 's', [$email]);
        if ($redattore && password_verify($password, $redattore['password_hash'])) {
            session_regenerate_id(true);
            $_SESSION['editor_id'] = (int)$redattore['id'];
            $_SESSION['editor_nickname'] = $redattore['nickname'];
            unset($_SESSION['login_attempts'], $_SESSION['login_blocked_until']);
            flash('success', 'Accesso effettuato. Benvenuto nella redazione!');
            redirect('dashboard.php');
        }
        $_SESSION['login_attempts'] = $attempts + 1;
        if ($_SESSION['login_attempts'] >= 5) {
            $_SESSION['login_blocked_until'] = time() + 300;
            $_SESSION['login_attempts'] = 0;
        }
        $error = 'Email o password non corretti.';
    }
}
$page_title = 'Accesso redattori';
include __DIR__ . '/includes/header.php';
?>
<section class="auth-page container">
  <div class="auth-info"><span class="section-kicker">AREA RISERVATA / REDAZIONE</span><h1>Racconta<br><em>la tua scuola.</em></h1><p>Accedi allo spazio editoriale di ITSOS News: crea articoli, scegli le categorie e partecipa al confronto con i lettori.</p><div class="auth-decoration"><div class="auth-big-n">N<span>.</span></div><span>YOUR STORIES. OUR SCHOOL.</span></div></div>
  <div class="auth-card"><div class="auth-card-head"><span class="form-step">01 / REDAZIONE</span><h2>Bentornato!</h2><p>Inserisci le tue credenziali per accedere.</p></div>
    <?php if ($error): ?><div class="alert alert-error" role="alert"><?= h($error) ?></div><?php endif; ?>
    <form method="post" action="login.php" class="stacked-form"><?php csrf_field(); ?><label for="email">Email del redattore</label><input type="email" id="email" name="email" required maxlength="190" autocomplete="username" value="<?= h($email) ?>" placeholder="nome@esempio.it"><label for="password">Password</label><div class="password-field"><input type="password" id="password" name="password" required autocomplete="current-password" placeholder="La tua password"><button class="toggle-password" type="button" aria-label="Mostra password">Mostra</button></div><button class="btn btn-primary btn-block" type="submit">Accedi alla redazione ↗</button></form>
    <div class="auth-card-foot"><span>Non sei un redattore? <a href="index.php">Leggi le notizie senza accedere.</a></span><p>Gli account vengono creati dall'amministratore, non è prevista la registrazione pubblica.</p></div>
  </div>
</section>
<?php include __DIR__ . '/includes/footer.php'; ?>
