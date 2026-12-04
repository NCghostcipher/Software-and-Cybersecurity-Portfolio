const MAX_JSON = 2500;
const CORS_HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
};
const json = (data, status = 200) => new Response(JSON.stringify(data), {status, headers:CORS_HEADERS});
const fail = (error, code = 400) => json({ok:false,error}, code);
const clamp = (n,a,b) => Math.max(a,Math.min(b,n));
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
  const len = Number(request.headers.get('content-length') || 0);
  if (len > MAX_JSON) throw new Error('Richiesta troppo grande');
  const raw = await request.text();
  if (raw.length > MAX_JSON) throw new Error('Richiesta troppo grande');
  const payload = JSON.parse(raw);
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) throw new Error('Dati non validi');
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
  if (!bossTurn) return fail('Aggiorna prima il database con npm.cmd run db:remote',503);
  await env.DB.prepare('INSERT INTO runs (id,nickname,started_at) VALUES (?,?,?)')
    .bind(id,nickname,now).run();
  return json({ok:true,run_id:id,nickname,boss_variant:Number(bossTurn.next_boss)===1?'guardian':'hydra'});
}
// Abbandono esplicito: la run viene cancellata solo se ancora aperta.
// Nessun punteggio e nessun incremento della classifica.
async function abandon(env, data) {
  if (typeof data.run_id !== 'string' || data.run_id.length > 100 || data.run_id.length < 20)
    return fail('Sessione di gioco non valida');
  const result = await env.DB.prepare('DELETE FROM runs WHERE id=? AND finished_at IS NULL')
    .bind(data.run_id).run();
  return json({ok:true,abandoned:(result.meta?.changes??0)===1});
}
async function finish(env, data) {
  if (typeof data.run_id !== 'string' || data.run_id.length > 100) return fail('Sessione di gioco non valida');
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
  if (age < 8 || age > 1800 || duration > age+8 || duration+35 < age ||
      kills > Math.ceil(age*2.2)+5 || rooms>Math.ceil(age/9)+2 || (victory && rooms<3))
    return fail('Statistiche non coerenti con la durata della partita');
  const score = calculateScore(kills,rooms,items,coins,damage,victory,duration);
  const result = await env.DB.prepare(`UPDATE runs SET finished_at=?,score=?,kills=?,rooms=?,items=?,coins=?,damage_taken=?,victory=?,duration=?
    WHERE id=? AND finished_at IS NULL`).bind(now,score,kills,rooms,items,coins,damage,victory?1:0,duration,data.run_id).run();
  if ((result.meta?.changes ?? 0) !== 1) return fail('Partita già inviata',409);
  const rank = await env.DB.prepare(`SELECT COUNT(DISTINCT nickname)+1 AS pos FROM runs
     WHERE finished_at IS NOT NULL AND score>?`).bind(score).first();
  return json({ok:true,score,rank:Number(rank?.pos||1)});
}
export default {
  async fetch(request,env) {
    const url = new URL(request.url);
    if (!url.pathname.startsWith('/api/')) return env.ASSETS.fetch(request);
    if (!env.DB) return fail('Database non configurato',503);
    try {
      if (request.method === 'GET' && url.pathname==='/api/health') return json({ok:true,service:'overclock',version:'2.0.3'});
      if (request.method === 'GET' && url.pathname==='/api/leaderboard') return leaderboard(env);
      if (request.method === 'POST' && url.pathname==='/api/start') return start(env,await getBody(request));
      if (request.method === 'POST' && url.pathname==='/api/finish') return finish(env,await getBody(request));
      if (request.method === 'POST' && url.pathname==='/api/abandon') return abandon(env,await getBody(request));
      return fail('Endpoint inesistente',404);
    } catch(e) {
      if (e instanceof SyntaxError) return fail('JSON non valido');
      if (e?.message==='Richiesta troppo grande'||e?.message==='Dati non validi') return fail(e.message);
      console.error('API error',e);
      return fail('Problema temporaneo del server',503);
    }
  }
};
