import { DatabaseSync } from 'node:sqlite';
import {readFileSync} from 'node:fs';
import handler from './src/worker.js';
const db = new DatabaseSync(':memory:');
db.exec(readFileSync(new URL('./schema.sql',import.meta.url),'utf8'));
const DB={
  prepare(sql){let params=[];return {
    bind(...a){params=a;return this;},
    async first(){return db.prepare(sql).get(...params)??null;},
    async all(){return {results:db.prepare(sql).all(...params)};},
    async run(){const x=db.prepare(sql).run(...params);return {meta:{changes:x.changes}};}
  }}
};
const allow={limit:async()=>({success:true})};
const env={DB,START_LIMIT:allow,API_LIMIT:allow,GLOBAL_LIMIT:allow,ASSETS:{fetch:async ()=>new Response('static')}};
const request=(method,path,data)=>new Request('https://overclock.example'+path,{method,headers:{'content-type':'application/json'},body:data&&JSON.stringify(data)});
const fetch=async(method,path,data)=>{
 const r=await handler.fetch(request(method,path,data),env);
 return {status:r.status,data:await r.json()};
};
const first=await fetch('POST','/api/start',{nickname:'TEST_PLAYER'});
if(!first.data.run_id)throw Error('no start id');
if(first.data.boss_variant!=='guardian')throw Error('first boss must be guardian');
const next=await fetch('POST','/api/start',{nickname:'SECOND_PLAYER'});
if(next.data.boss_variant!=='hydra')throw Error('second boss must be hydra');
const third=await fetch('POST','/api/start',{nickname:'THIRD_PLAYER'});
if(third.data.boss_variant!=='guardian')throw Error('third boss must alternate back to guardian');
const board1=await fetch('GET','/api/leaderboard');
if(board1.data.items.length!==0)throw Error('board not empty');
db.prepare('UPDATE runs SET started_at=? WHERE id=?').run(Math.floor(Date.now()/1000)-75,first.data.run_id);
const stats={run_id:first.data.run_id,kills:15,rooms:7,items:3,coins:4,damage_taken:2,victory:true,duration:72};
const finished=await fetch('POST','/api/finish',stats);
if(finished.status!==200)throw Error('finish failed '+JSON.stringify(finished));
const second=await fetch('POST','/api/finish',stats);
if(second.status!==409)throw Error('double submission accepted');
const board=await fetch('GET','/api/leaderboard');
if(board.data.items.length!==1||board.data.items[0].nickname!=='TEST_PLAYER')throw Error('score missing');
const expected=15*120+7*420+3*180+4*40-2*35+6200+(360-72)*8;
if(finished.data.score!==expected)throw Error('score wrong');
const evil=await fetch('POST','/api/start',{nickname:'<script>alert(1)</script>'});
if(evil.status!==400)throw Error('bad name accepted');
console.log('API TEST PASS: global boss rotation A/B/A, start, leaderboard, finish, duplicate prevention, score, validation');
console.log('score',finished.data.score,'rank',finished.data.rank);
// Nuovo in 2.0.2: l'uscita volontaria non deve produrre alcun punteggio.
const leaving=await fetch('POST','/api/start',{nickname:'QUIT_TEST'});
if(leaving.status!==200)throw Error('cannot create quit test session');
const countBefore=db.prepare('SELECT COUNT(*) AS n FROM runs').get().n;
const abandoned=await fetch('POST','/api/abandon',{run_id:leaving.data.run_id});
if(abandoned.status!==200||abandoned.data.abandoned!==true)throw Error('abandon should delete unfinished run');
if(db.prepare('SELECT COUNT(*) AS n FROM runs').get().n!==countBefore-1)throw Error('abandoned run was not deleted');
const afterQuit=await fetch('POST','/api/finish',{...stats,run_id:leaving.data.run_id});
if(afterQuit.status!==404)throw Error('abandoned run illegally finished');
const repeatAbandon=await fetch('POST','/api/abandon',{run_id:leaving.data.run_id});
if(repeatAbandon.status!==200||repeatAbandon.data.abandoned!==false)throw Error('abandon is not idempotent');
const malformed=await fetch('POST','/api/abandon',{run_id:'a'});
if(malformed.status!==400)throw Error('invalid run ID accepted');
const finishedCannotQuit=await fetch('POST','/api/abandon',{run_id:first.data.run_id});
if(finishedCannotQuit.data.abandoned!==false)throw Error('abandon deleted a completed score');
const boardAfterQuit=await fetch('GET','/api/leaderboard');
if(boardAfterQuit.data.items.length!==1||boardAfterQuit.data.items[0].nickname!=='TEST_PLAYER')throw Error('quit polluted leaderboard');
const version=await fetch('GET','/api/health');
if(version.data.version!=='2.1.0')throw Error('health version mismatch');
console.log('API TEST PASS: abandon deletes unscored run, no late finish, idempotency, completed score safe, leaderboard unchanged');
