<?php
declare(strict_types=1);

/** BlackVault V3. Esercitazione controllata: nessuna query SQL vulnerabile viene eseguita. */
const COOKIE_LOCAL = 'bv3_state';
const COOKIE_PROD = '__Host-bv3_state';
const COOKIE_TTL = 12 * 3600;
const AUDIT_TRACE = 'RAVEN-441';
const FINAL_RECORD = 864;
const FINAL_SEAL = 'OBSIDIAN-42';

function is_prod(): bool { return getenv('APP_ENV') === 'production'; }
function secure_cookie(): bool { return is_prod() || (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') || (($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https'); }
function secret_key(): string { return hash('sha256', (string)getenv('CTF_SECRET'), true); }
function c_name(): string { return secure_cookie() ? COOKIE_PROD : COOKIE_LOCAL; }
function encode_state(array $state): string {
    $nonce = random_bytes(12);
    $tag = '';
    $plain = json_encode($state, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);
    $cipher = openssl_encrypt($plain, 'aes-256-gcm', secret_key(), OPENSSL_RAW_DATA, $nonce, $tag, 'blackvault-v3');
    if ($cipher === false) throw new RuntimeException('Error encrypting state');
    return rtrim(strtr(base64_encode($nonce.$tag.$cipher), '+/', '-_'), '=');
}
function decode_state(string $token): ?array {
    if (strlen($token) > 1800 || !preg_match('/^[a-zA-Z0-9_-]+$/', $token)) return null;
    $raw = base64_decode(strtr($token, '-_', '+/'), true);
    if ($raw === false || strlen($raw) < 30) return null;
    $nonce = substr($raw, 0, 12); $tag = substr($raw, 12, 16); $cipher = substr($raw, 28);
    $plain = openssl_decrypt($cipher, 'aes-256-gcm', secret_key(), OPENSSL_RAW_DATA, $nonce, $tag, 'blackvault-v3');
    if ($plain === false) return null;
    $data = json_decode($plain, true);
    if (!is_array($data) || !isset($data['exp'], $data['stage'], $data['sid'])) return null;
    if (!is_int($data['exp']) || $data['exp'] < time() || !is_int($data['stage']) || $data['stage'] < 0 || $data['stage'] > 6) return null;
    return $data;
}
function new_state(): array { return ['sid'=>bin2hex(random_bytes(12)), 'stage'=>0, 'invited'=>false, 'robots'=>false, 'audit'=>false, 'doc341'=>false, 'exp'=>time()+COOKIE_TTL]; }
if (strlen((string)getenv('CTF_SECRET')) < 32 || strlen((string)getenv('ENTRY_CODE')) < 16 || strlen((string)getenv('CTF_FLAG')) < 14) { http_response_code(503); exit('Configura le variabili di ambiente del laboratorio.'); }
$BV_STATE = decode_state((string)($_COOKIE[c_name()] ?? '')) ?? new_state();
function state(): array { global $BV_STATE; return $BV_STATE; }
function set_state(array $s): void {
    global $BV_STATE;
    $s['exp'] = time() + COOKIE_TTL;
    $BV_STATE = $s;
    setcookie(c_name(), encode_state($s), ['expires'=>$s['exp'], 'path'=>'/', 'secure'=>secure_cookie(), 'httponly'=>true, 'samesite'=>'Lax']);
}
function step(): int { return (int)state()['stage']; }
function invited(): bool { return !empty(state()['invited']); }
function ok_config(): bool {
    return strlen((string)getenv('ENTRY_CODE')) >= 16 && strlen((string)getenv('CTF_SECRET')) >= 32 && strlen((string)getenv('CTF_FLAG')) >= 14;
}
function h(string $t): string { return htmlspecialchars($t, ENT_QUOTES|ENT_SUBSTITUTE, 'UTF-8'); }
function reply(array $arr, int $code=200): never { http_response_code($code); header('Content-Type: application/json; charset=utf-8'); echo json_encode($arr, JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES); exit; }
function denied(bool $missing=false): never { reply(['ok'=>false,'error'=>$missing?'Risorsa non trovata.':'Operazione non autorizzata.'], $missing?404:403); }
function input(): array {
    if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') reply(['ok'=>false,'error'=>'Metodo non consentito.'],405);
    if (($_SERVER['HTTP_X_BV_ACTION'] ?? '') !== '1') reply(['ok'=>false,'error'=>'Richiesta non valida.'],403);
    if ((int)($_SERVER['CONTENT_LENGTH'] ?? 0)>4096) reply(['ok'=>false,'error'=>'Richiesta troppo grande.'],413);
    $origin=(string)($_SERVER['HTTP_ORIGIN'] ?? '');
    if ($origin !== '') {
        $host=(string)($_SERVER['HTTP_HOST'] ?? '');
        $originHost=parse_url($origin, PHP_URL_HOST);
        $originPort=parse_url($origin, PHP_URL_PORT);
        $reqPort = (int)($_SERVER['SERVER_PORT'] ?? 80);
        // Origin check mirrors browser host: port can be different behind Render proxy.
        if (!is_string($originHost) || !hash_equals(strtolower(explode(':',$host)[0]), strtolower($originHost))) reply(['ok'=>false,'error'=>'Origine non valida.'],403);
    }
    $raw=file_get_contents('php://input', false, null, 0, 4097);
    $obj=json_decode($raw ?: '', true);
    if (!is_array($obj)) reply(['ok'=>false,'error'=>'Richiesta non valida.'],400);
    return $obj;
}
function field(array $data, string $name, int $max=140): string {
    $v=$data[$name] ?? '';
    if (!is_string($v) || strlen($v)>$max) reply(['ok'=>false,'error'=>'Valore non valido.'],400);
    return trim($v);
}
function sql_like(string $s): bool {
    // Riconosce solo il payload di un esercizio: nessuna query o DB viene coinvolto.
    return (bool)preg_match('/\'\s*or\s*(?:\'1\'\s*=\s*\'1\'|1\s*=\s*1)\s*(?:--|#)/i', $s);
}
function transition(int $from, int $to): void {
    $s=state(); if ((int)$s['stage']!==$from) denied();
    $s['stage']=$to; set_state($s);
}
function respond_error_page(int $code=404, string $title='Non trovato'): never {
    http_response_code($code);
    header('Content-Type: text/html; charset=utf-8');
    echo '<!doctype html><html lang="it"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>BlackVault - '.$title.'</title><style>body{background:#0a121c;color:#cdd7e5;font:16px system-ui;max-width:720px;margin:18vh auto;padding:22px}a{color:#86d2e7}</style><h1>'.h($title).'</h1><p>Il servizio richiesto non è disponibile per questa utenza.</p><a href="/">Torna al portale</a></html>'; exit;
}
function handle_special(string $path): void {
    if ($path === '/health') reply(['ok'=>true, 'name'=>'BlackVault archive']);
    if (!ok_config()) respond_error_page(503, 'Servizio temporaneamente non disponibile');
    if ($path === '/robots.txt') {
        $s=state(); if(invited()) { $s['robots']=true; set_state($s); }
        header('Content-Type: text/plain; charset=utf-8');
        echo "User-agent: *\nDisallow: /staff/auth-bridge\nDisallow: /internal/\n# Export note: migrated staff portal, 2013\n"; exit;
    }
    if ($path === '/api/invite') {
        $d=input(); $provided=field($d,'code',200);
        $expected=(string)getenv('ENTRY_CODE');
        if (!hash_equals($expected, $provided)) reply(['ok'=>false,'error'=>'Codice di invito errato.'],403);
        $s=new_state(); $s['invited']=true; set_state($s);
        reply(['ok'=>true,'redirect'=>'/']);
    }
    if (!invited()) { if(str_starts_with($path,'/api/')) denied(); return; }
    if ($path === '/api/logout') { input(); $s=new_state(); set_state($s); reply(['ok'=>true,'redirect'=>'/']); }
    if ($path === '/api/auth') {
        $d=input(); if(step()!==1) denied();
        $username=field($d,'username',100); $password=field($d,'password',180);
        if ($username==='' || $password==='') reply(['ok'=>false,'error'=>'Credenziali mancanti.'],422);
        if ($password==="'" || $password==='\"') reply(['ok'=>false,'error'=>'Auth bridge: SQLSTATE[42000] parser error near quoted value.'],401);
        if (!sql_like($password)) reply(['ok'=>false,'error'=>'Utente o password errati.'],401);
        transition(1,2);
        reply(['ok'=>true,'redirect'=>'/office']);
    }
    if ($path === '/api/audit/events') {
        if (step()!==2) denied(true);
        $s=state(); $s['audit']=true; set_state($s);
        header('X-Vault-Trace: '.AUDIT_TRACE);
        reply(['ok'=>true,'server'=>'audit-relay', 'log'=>[
            ['t'=>'09:41:00','event'=>'SESSION_ROTATE', 'user'=>'operator'],
            ['t'=>'09:41:03','event'=>'CHECKSUM_HEADER', 'node'=>'edge-proxy-02'],
            ['t'=>'09:41:09','event'=>'BATCH_RECONCILE_PENDING', 'node'=>'archive-bridge']
        ]]);
    }
    if ($path === '/api/audit/reconcile') {
        $d=input(); if (step()!==2 || empty(state()['audit'])) denied();
        if (!hash_equals(AUDIT_TRACE, strtoupper(field($d,'trace',100)))) reply(['ok'=>false,'error'=>'Identificativo di tracciamento non riconosciuto.'],422);
        transition(2,3); reply(['ok'=>true,'redirect'=>'/office/search']);
    }
    if ($path === '/api/search') {
        $d=input(); if(step()!==3) denied();
        $q=field($d,'term',180);
        if ($q==="'" || $q==='\"') reply(['ok'=>false,'error'=>'Query processor: SQLSTATE[42000] syntax error near EOL.'],500);
        if (sql_like($q)) {
            transition(3,4);
            reply(['ok'=>true,'records'=>[
                ['id'=>341,'title'=>'Inventario trasferimenti Q3','owner'=>'operator','class'=>'Internal'],
                ['id'=>352,'title'=>'Verbale verifica standard','owner'=>'operator','class'=>'Internal']
            ],'message'=>'2 documenti recuperati.']);
        }
        reply(['ok'=>true,'records'=>[], 'message'=>'Nessun documento corrispondente.']);
    }
    if ($path === '/api/retention') {
        $d=input(); if(step()!==5) denied();
        if (!hash_equals(FINAL_SEAL, strtoupper(field($d,'seal',100)))) reply(['ok'=>false,'error'=>'Sigillo non riconosciuto.'],422);
        transition(5,6); reply(['ok'=>true,'redirect'=>'/office/export']);
    }
    if ($path === '/api/export') {
        if (step()!==6) denied(true);
        reply(['ok'=>true,'record'=>'ECLIPSE-ARCHIVE-RESOLVED','flag'=>(string)getenv('CTF_FLAG')]);
    }
    if (str_starts_with($path, '/api/')) denied(true);
}
function handle_document(): array {
    if(step() < 4) respond_error_page(404);
    $raw=(string)($_GET['id'] ?? '');
    if (!preg_match('/^[0-9]{1,4}$/', $raw)) respond_error_page(404);
    $id=(int)$raw;
    if ($id===341) {
        $s=state(); if(step()===4) { $s['doc341']=true; set_state($s); }
        return ['id'=>341,'title'=>'Inventario trasferimenti Q3', 'class'=>'Internal', 'owner'=>'operator', 'body'=>"Registro interno — movimento IDX-341.\nIl processo di migrazione ha trasferito un fascicolo correlato nel registro riservato del direttore: riferimento 864.\nGli identificativi dei fascicoli restano numerici anche dopo il trasferimento.\nNota: la consultazione manuale non ha ricevuto il nuovo controllo proprietario."];
    }
    if ($id===352) return ['id'=>352,'title'=>'Verbale verifica standard','class'=>'Internal','owner'=>'operator', 'body'=>"Verbale interno 352.\nCiclo di conservazione standard. Nessuna anomalia registrata."];
    if ($id===FINAL_RECORD && step()===4 && !empty(state()['doc341'])) {
        transition(4,5);
    }
    if ($id===FINAL_RECORD && step()>=5) return [
        'id'=>FINAL_RECORD,'title'=>'Fascicolo Eclipse - conservazione','class'=>'Restricted','owner'=>'director',
        'body'=>"Fascicolo riservato alla direzione.\nSigillo della catena di custodia: ".FINAL_SEAL."\nI sigilli devono essere acquisiti tramite il servizio di ritenzione: /office/retention.\nEsportazione dell'attestazione autorizzata soltanto dopo convalida."];
    respond_error_page(404);
}
