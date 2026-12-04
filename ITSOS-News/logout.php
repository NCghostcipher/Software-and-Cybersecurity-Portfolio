<?php
require_once __DIR__ . '/includes/bootstrap.php';
require_post();
verify_csrf();
// Manteniamo la sessione anonima per la protezione CSRF, rimuoviamo il login.
unset($_SESSION['editor_id'], $_SESSION['editor_nickname']);
session_regenerate_id(true);
flash('success', 'Sei uscito dall’area redattori.');
redirect('index.php');
