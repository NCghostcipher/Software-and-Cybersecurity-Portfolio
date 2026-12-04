import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
import worker from './src/worker.js';
const db=new DatabaseSync(':memory:');
db.exec(readFileSync(new URL('./schema.sql',import.meta.url),'utf8'));
let operations=0;
const DB={prepare(sql){operations++;let params=[];return {
  bind(...a){params=a;return this;},
  async first(){return db.prepare(sql).get(...params)??null;},
  async all(){return {results:db.prepare(sql).all(...params)};},
  async run(){return {meta:{changes:db.prepare(sql).run(...params).changes}};}
}}};
const allow={limit:async()=>({success:true})};
const deny={limit:async()=>({success:false})};
const env={DB,START_LIMIT:allow,API_LIMIT:allow,GLOBAL_LIMIT:allow,ASSETS:{fetch:async()=>new Response('static')}};
const url='https://overclock.example';
const request=(path,body,headers={},method='POST')=>new Request(url+path,{method,headers:{'Content-Type':'application/json',...headers},...(method==='GET'?{}:{body})});
const post=(path,obj,headers={},override={})=>worker.fetch(request(path,JSON.stringify(obj),headers),{...env,...override});
let count=0;
async function check(name,fn){await fn();count++;console.log('PASS '+name);}
await check('per-client start rate limit before database',async()=>{
  const before=operations;
  const r=await post('/api/start',{nickname:'Tester'},{},{START_LIMIT:deny});
  assert.equal(r.status,429);assert.equal(r.headers.get('Retry-After'),'60');assert.equal(operations,before);
});
await check('global rate limit before database',async()=>{
  const before=operations;assert.equal((await post('/api/start',{nickname:'Tester'},{},{GLOBAL_LIMIT:deny})).status,429);assert.equal(operations,before);
});
await check('read rate limit before database',async()=>{
  const before=operations;
  assert.equal((await worker.fetch(request('/api/leaderboard',null,{},'GET'),{...env,API_LIMIT:deny})).status,429);assert.equal(operations,before);
});
await check('missing limiter fails closed',async()=>{
  const before=operations;assert.equal((await post('/api/start',{nickname:'Tester'},{},{START_LIMIT:null})).status,503);assert.equal(operations,before);
});
await check('Cloudflare client IP used instead of X-Forwarded-For',async()=>{
  let key;const recorder={limit:async arg=>{key=arg.key;return {success:false}}};
  await post('/api/start',{nickname:'Tester'},{'CF-Connecting-IP':'192.0.2.1','X-Forwarded-For':'198.51.100.1'},{START_LIMIT:recorder});
  assert.equal(key,'192.0.2.1');
});
await check('cross-origin POST rejected before database',async()=>{
  const before=operations;assert.equal((await post('/api/start',{nickname:'Tester'},{Origin:'https://other.example'})).status,403);assert.equal(operations,before);
});
await check('cross-site browser POST rejected',async()=>assert.equal((await post('/api/start',{nickname:'Tester'},{'Sec-Fetch-Site':'cross-site'})).status,403));
await check('wrong content type rejected',async()=>assert.equal((await post('/api/start',{nickname:'Tester'},{'Content-Type':'text/plain'})).status,415));
await check('declared oversize rejected',async()=>assert.equal((await post('/api/start',{nickname:'Tester'},{'Content-Length':'2501'})).status,413));
await check('actual oversize UTF-8 bytes rejected',async()=>assert.equal((await post('/api/start',{nickname:'Tester',extra:'é'.repeat(1300)})).status,413));
await check('oversize stream without length rejected',async()=>{
  const body=new ReadableStream({start(c){c.enqueue(new Uint8Array(1500));c.enqueue(new Uint8Array(1100));c.close();}});
  const r=await worker.fetch(new Request(url+'/api/start',{method:'POST',headers:{'Content-Type':'application/json'},body,duplex:'half'}),env);
  assert.equal(r.status,413);
});
await check('invalid UTF-8 rejected',async()=>assert.equal((await worker.fetch(request('/api/start',new Uint8Array([0xff])),env)).status,400));
await check('malformed JSON rejected',async()=>assert.equal((await worker.fetch(request('/api/start','{'),env)).status,400));
await check('array JSON rejected',async()=>assert.equal((await post('/api/start',[])).status,400));
await check('unknown API and wrong method',async()=>{
  assert.equal((await post('/api/unknown',{})).status,404);assert.equal((await post('/api/health',{})).status,405);
});
await check('async database rejection becomes generic 503',async()=>{
  const broken={prepare(){return {async first(){throw Error('private-test-marker')},async all(){throw Error('private-test-marker')}}}};
  const r=await worker.fetch(request('/api/leaderboard',null,{},'GET'),{...env,DB:broken});assert.equal(r.status,503);assert.ok(!(await r.text()).includes('private-test-marker'));
});
const started=await post('/api/start',{nickname:'Tester'},{Origin:url});
assert.equal(started.status,200);const {run_id}=await started.json();
const now=Math.floor(Date.now()/1000);
db.prepare('UPDATE runs SET started_at=? WHERE id=?').run(now-300,run_id);
const stats={run_id,kills:10,rooms:5,items:3,coins:5,damage_taken:2,duration:300,victory:true};
await check('invalid session token rejected',async()=>assert.equal((await post('/api/finish',{...stats,run_id:'not-a-token'})).status,400));
for(const [name,patch] of [['room count',{rooms:10}],['enemy count',{kills:58}],['coins exceed plausible count',{coins:50}],['items exceed plausible count',{items:30}],['victory without kills',{kills:0}],['zero rooms',{rooms:0}]]){
  await check(name+' rejected',async()=>assert.equal((await post('/api/finish',{...stats,...patch})).status,400));
}
await check('plausible finish accepted, duplicate rejected',async()=>{
  assert.equal((await post('/api/finish',stats)).status,200);assert.equal((await post('/api/finish',stats)).status,409);
});
await check('expired run cannot finish',async()=>{
  const r=await post('/api/start',{nickname:'Expired'});const x=await r.json();db.prepare('UPDATE runs SET started_at=? WHERE id=?').run(now-1801,x.run_id);
  assert.equal((await post('/api/finish',{...stats,run_id:x.run_id})).status,400);
});
await check('cleanup bounded to 500; preserves completed and live runs',async()=>{
  const insert=db.prepare('INSERT INTO runs(id,nickname,started_at,finished_at,score) VALUES (?,?,?,?,?)');
  for(let i=0;i<510;i++)insert.run('old-'+i,'Expired',now-2000,null,null);
  insert.run('live','Live',now-100,null,null);insert.run('ranked','Ranked',now-2000,now-1900,1000);
  const old=()=>db.prepare('SELECT COUNT(*) AS n FROM runs WHERE finished_at IS NULL AND started_at<?').get(now-1800).n;
  const before=old();await worker.scheduled({},env,{});assert.equal(old(),before-500);
  await worker.scheduled({},env,{});assert.equal(old(),0);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM runs WHERE id IN (?,?,?)').get('live','ranked',run_id).n,3);
});
await check('static content unaffected',async()=>assert.equal(await (await worker.fetch(request('/',null,{},'GET'),env)).text(),'static'));
console.log(`SECURITY TEST PASS: ${count} checks; mock rate limiter, real in-memory SQLite, no remote calls`);
