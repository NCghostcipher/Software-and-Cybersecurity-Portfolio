const MAX_JSON = 2500;
const MAX_AGE = 1800;
const RUN_ID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const API_HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
};
const json = (data, status = 200) => new Response(JSON.stringify(data), {status, headers:API_HEADERS});
const fail = (error, code = 400) => json({ok:false,error}, code);
class RequestError extends Error {
  constructor(message, status) { super(message); this.status = status; }
}
function limited() {
  return new Response(JSON.stringify({ok:false,error:'Troppe richieste: riprova tra poco'}),
    {status:429,headers:{...API_HEADERS,'Retry-After':'60'}});
}
// Cloudflare supplies CF-Connecting-IP at the edge; never trust X-Forwarded-For.
// Local development without the header uses a shared fallback bucket.
async function allowed(request, env, route) {
  const ip = request.headers.get('CF-Connecting-IP') || 'unknown';
  const binding = route === '/api/start' ? env.START_LIMIT : env.API_LIMIT;
  if (!binding || !env.GLOBAL_LIMIT) throw new Error('Rate limiter not configured');
  if (!(await binding.limit({key:ip})).success) return false;
  return (await env.GLOBAL_LIMIT.limit({key:'all-api'})).success;
}
async function cleanup(env, now = Math.floor(Date.now()/1000)) {
  // Bounded work; only expired, unfinished runs. Never delete ranked results.
  return env.DB.prepare(`DELETE FROM runs WHERE finished_at IS NULL AND id IN (
    SELECT id FROM runs WHERE finished_at IS NULL AND started_at < ?
    ORDER BY started_at LIMIT 500)`).bind(now-MAX_AGE).run();
}
function normalizedName(raw) {
  if (typeof raw !== 'string') return null;
  const n = raw.trim().replace(/\s+/g,' ');
  if (n.length < 2 || n.length > 16 || !/^[\p{L}\p{N}_ -]+$/u.test(n)) return null;
  return n;
}
function numberVal(input, min, max) {
  if (typeof input !== 'number' || !Number.isInteger(input) || input < min || input > max) return null;
  return input;
}
async function getBody(request) {
  const type = (request.headers.get('content-type') || '').split(';')[0].trim().toLowerCase();
  if (type !== 'application/json') throw new RequestError('Content-Type non valido',415);
  const len = request.headers.get('content-length');
  if (len !== null && (!/^\d+$/.test(len) || Number(len)>MAX_JSON))
    throw new RequestError('Richiesta troppo grande',413);
  if (!request.body) throw new RequestError('Dati non validi',400);
  const reader = request.body.getReader();
  const decoder = new TextDecoder('utf-8',{fatal:true});
  let raw = '', size = 0;
  try {
    while (true) {
      const {done,value} = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > MAX_JSON) {
        // Cancel without waiting on the peer; do not buffer the remaining body.
        void reader.cancel().catch(()=>{});
        throw new RequestError('Richiesta troppo grande',413);
      }
      try { raw += decoder.decode(value,{stream:true}); }
      catch { throw new RequestError('UTF-8 non valido',400); }
    }
    try { raw += decoder.decode(); }
    catch { throw new RequestError('UTF-8 non valido',400); }
  } finally { reader.releaseLock(); }
  const payload = JSON.parse(raw);
  if (!payload || typeof payload !== 'object' || Array.isArray(payload))
    throw new RequestError('Dati non validi',400);
  return payload;
}
function calculateScore(kills, rooms, items, coins, damage, victory, duration) {
  return Math.max(0, kills*120 + rooms*420 + items*180 + coins*40 - damage*35 + (victory ? 6200 + Math.max(0,360-duration)*8 : 0));
}
async function leaderboard(env) {
  const [rows,total] = await Promise.all([
    env.DB.prepare(`SELECT nickname, MAX(score) AS score FROM runs
      WHERE finished_at IS NOT NULL AND score IS NOT NULL
      GROUP BY nickname ORDER BY score DESC, nickname ASC LIMIT 10`).all(),
    env.DB.prepare('SELECT COUNT(*) AS n FROM runs WHERE finished_at IS NOT NULL').first(),
  ]);
  return json({ok:true, items: rows.results || [], total:Number(total?.n || 0)});
}
async function start(env, data) {
  const nickname = normalizedName(data.nickname);
  if (!nickname) return fail('Nickname: 2–16 caratteri (lettere, numeri, spazi, _ o -).');
  const id = crypto.randomUUID() + '-' + crypto.randomUUID();
  const now = Math.floor(Date.now()/1000);
  // Atomic turn-taking in D1: consecutive online games alternate bosses across ALL computers.
  // The rotation table is created by re-running schema.sql before deploying this version.
  const bossTurn = await env.DB.prepare('UPDATE boss_rotation SET next_boss=1-next_boss WHERE id=1 RETURNING next_boss').first();
  if (!bossTurn) return fail('Servizio temporaneamente non disponibile',503);
  await env.DB.prepare('INSERT INTO runs (id,nickname,started_at) VALUES (?,?,?)')
    .bind(id,nickname,now).run();
  return json({ok:true,run_id:id,nickname,boss_variant:Number(bossTurn.next_boss)===1?'guardian':'hydra'});
}
// Abbandono esplicito: la run viene cancellata solo se ancora aperta.
// Nessun punteggio e nessun incremento della classifica.
async function abandon(env, data) {
  if (typeof data.run_id !== 'string' || !RUN_ID.test(data.run_id))
    return fail('Sessione di gioco non valida');
  const result = await env.DB.prepare('DELETE FROM runs WHERE id=? AND finished_at IS NULL')
    .bind(data.run_id).run();
  return json({ok:true,abandoned:(result.meta?.changes??0)===1});
}
async function finish(env, data) {
  if (typeof data.run_id !== 'string' || !RUN_ID.test(data.run_id)) return fail('Sessione di gioco non valida');
  const kills=numberVal(data.kills,0,200),rooms=numberVal(data.rooms,0,12),
    items=numberVal(data.items,0,30),coins=numberVal(data.coins,0,150),
    damage=numberVal(data.damage_taken,0,200),duration=numberVal(data.duration,0,1800);
  const victory=data.victory;
  if ([kills,rooms,items,coins,damage,duration].some(x=>x===null) || typeof victory !== 'boolean')
    return fail('Statistiche della partita non valide');
  const run = await env.DB.prepare('SELECT nickname,started_at,finished_at FROM runs WHERE id=?').bind(data.run_id).first();
  if (!run) return fail('Partita non trovata',404);
  if (run.finished_at !== null) return fail('Partita già conclusa',409);
  const now = Math.floor(Date.now()/1000);
  const age = now - run.started_at;
  if (age < 8 || age > MAX_AGE || duration > age+8 || duration+35 < age ||
      kills > Math.ceil(age*2.2)+5 || rooms>Math.ceil(age/9)+2 || (victory && rooms<3))
    return fail('Statistiche non coerenti con la durata della partita');
  // Conservative bounds derived from the nine-room map, max enemies per room,
  // and at most one credit drop per enemy/cleared combat room. Not proof of play.
  if (rooms < 1 || rooms > 9 || kills > 57 || coins > kills + rooms ||
      items > kills + rooms + 1 || (victory && kills < 1))
    return fail('Statistiche non coerenti con le regole del gioco');
  const score = calculateScore(kills,rooms,items,coins,damage,victory,duration);
  const result = await env.DB.prepare(`UPDATE runs SET finished_at=?,score=?,kills=?,rooms=?,items=?,coins=?,damage_taken=?,victory=?,duration=?
    WHERE id=? AND finished_at IS NULL`).bind(now,score,kills,rooms,items,coins,damage,victory?1:0,duration,data.run_id).run();
  if ((result.meta?.changes ?? 0) !== 1) return fail('Partita già inviata',409);
  const rank = await env.DB.prepare(`SELECT COUNT(DISTINCT nickname)+1 AS pos FROM runs
     WHERE finished_at IS NOT NULL AND score>?`).bind(score).first();
  return json({ok:true,score,rank:Number(rank?.pos||1)});
}
const ROUTES = new Map([
  ['/api/health','GET'], ['/api/leaderboard','GET'],
  ['/api/start','POST'], ['/api/finish','POST'], ['/api/abandon','POST']
]);
export default {
  async fetch(request,env) {
    const url = new URL(request.url);
    if (!url.pathname.startsWith('/api/')) return env.ASSETS.fetch(request);
    try {
      const method = ROUTES.get(url.pathname);
      if (!method) return fail('Endpoint inesistente',404);
      if (request.method !== method) return fail('Metodo non consentito',405);
      if (method === 'POST') {
        const origin = request.headers.get('Origin');
        if ((origin !== null && origin !== url.origin) ||
            request.headers.get('Sec-Fetch-Site') === 'cross-site')
          return fail('Origine non consentita',403);
      }
      if (!env.DB) return fail('Database non configurato',503);
      if (!await allowed(request,env,url.pathname)) return limited();
      if (url.pathname==='/api/health') return json({ok:true,service:'overclock',version:'2.1.0'});
      if (url.pathname==='/api/leaderboard') return await leaderboard(env);
      const body = await getBody(request);
      if (url.pathname==='/api/start') return await start(env,body);
      if (url.pathname==='/api/finish') return await finish(env,body);
      return await abandon(env,body);
    } catch(e) {
      if (e instanceof SyntaxError) return fail('JSON non valido');
      if (e instanceof RequestError) return fail(e.message,e.status);
      // Do not log request bodies, run tokens or personal data.
      console.error('Overclock API operation failed');
      return fail('Problema temporaneo del server',503);
    }
  },
  async scheduled(_event, env, _ctx) {
    await cleanup(env);
  }
};
