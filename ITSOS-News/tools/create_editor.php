<?php
if (PHP_SAPI !== 'cli') { http_response_code(404); exit; }
require __DIR__ . '/../config.php';
$email = getenv('ITSOS_EDITOR_EMAIL'); $nickname = getenv('ITSOS_EDITOR_NICKNAME'); $password = getenv('ITSOS_EDITOR_PASSWORD');
if (!filter_var($email, FILTER_VALIDATE_EMAIL) || !$nickname || strlen($nickname)>60 || !$password || strlen($password)<12) { fwrite(STDERR, "Imposta ITSOS_EDITOR_EMAIL, ITSOS_EDITOR_NICKNAME, ITSOS_EDITOR_PASSWORD (minimo 12 caratteri).\n"); exit(1); }
mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$db = mysqli_connect(DB_HOST, DB_USER, DB_PASSWORD, DB_NAME); mysqli_set_charset($db, 'utf8mb4');
$stmt = mysqli_prepare($db, 'INSERT INTO redattori (email,password_hash,nickname) VALUES (?,?,?)');
$hash = password_hash($password,PASSWORD_DEFAULT); mysqli_stmt_bind_param($stmt,'sss',$email,$hash,$nickname); mysqli_stmt_execute($stmt); echo "Redattore creato.\n";
