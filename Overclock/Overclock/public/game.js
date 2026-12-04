import { revealedRoomKeys, minimapLayout, roomKey } from './minimap.js';
// OVERCLOCK: THE LOST SYSTEM — original arcade roguelite, no external runtime dependencies.
const canvas = document.querySelector('#game');
const ctx = canvas.getContext('2d', {alpha:false});
const $ = s => document.querySelector(s);
const els = {
 overlay:$('#overlay'), menu:$('#menuPanel'), board:$('#boardPanel'), items:$('#itemPanel'), end:$('#endPanel'),
 start:$('#startBtn'), retry:$('#retryBtn'), nick:$('#nickname'), error:$('#menuError'), toast:$('#toast'),
 pauseButton:$('#pauseBtn'), pausePanel:$('#pausePanel'), quitConfirmPanel:$('#quitConfirmPanel'),
 hp:$('#healthFill'), hpText:$('#healthText'), score:$('#scoreText'), time:$('#timeText'), rooms:$('#roomText'), seed:$('#seedText'),
 online:$('#onlineBadge'), pause:$('#pausePill'), save:$('#endSave')
};
const W=960,H=600, X1=62,X2=898,Y1=66,Y2=535;
const TAU=Math.PI*2;
const rand=(a,b)=>a+Math.random()*(b-a), randi=(a,b)=>Math.floor(rand(a,b+1));
const clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
const dist=(a,b)=>Math.hypot(a.x-b.x,a.y-b.y);
const angle=(a,b)=>Math.atan2(b.y-a.y,b.x-a.x);
const lerp=(a,b,t)=>a+(b-a)*t;
let audioCtx=null, audioEnabled=true, runId=null, currentPanel='menu', previousPanel='menu';
let boardTimer=null, lastFrame=performance.now(), hudClock=0, toastTimeout=null;
let pausedFrom='playing', abandoning=false;
const keys = new Set();
const pointer={x:W/2,y:H/2,down:false,inside:false};
let world=null;
let state='menu';
let game={};
const BOSS_NAMES={guardian:'CORE GUARDIAN',hydra:'NULL HYDRA'};
function offlineBoss(){try{const previous=localStorage.getItem('overclock_boss_turn');const next=previous==='guardian'?'hydra':'guardian';localStorage.setItem('overclock_boss_turn',next);return next}catch(_){return Math.random()<.5?'guardian':'hydra'}}
let decoStars=Array.from({length:75},()=>({x:rand(0,W),y:rand(0,H),r:rand(.5,1.6),s:rand(.2,1.3)}));
const itemDefs=[
 {name:'TWIN CORE',symbol:'✣',desc:'Due proiettili aggiuntivi ad ogni attacco.',give:g=>{g.multishot+=2}},
 {name:'ACCELERATOR',symbol:'ϟ',desc:'Velocità di fuoco +25%.',give:g=>{g.fireInterval*=.75}},
 {name:'HEAVY PULSE',symbol:'⬡',desc:'Danni dei proiettili +7.',give:g=>{g.damage+=7}},
 {name:'GHOST RAY',symbol:'◇',desc:'I proiettili attraversano un nemico.',give:g=>{g.pierce++}},
 {name:'NANO SHELL',symbol:'▣',desc:'Vita massima +2. Cura 2 punti.',give:g=>{g.maxHp+=2;g.hp=clamp(g.hp+2,0,g.maxHp)}},
 {name:'TOXIC CODE',symbol:'☣',desc:'25% probabilità di applicare veleno.',give:g=>{g.poisonChance+=.25}},
 {name:'TIME WARP',symbol:'⌁',desc:'Proiettili più rapidi e movimento +10%.',give:g=>{g.bulletSpeed+=110;g.speed+=18}},
 {name:'BLOOD CIRCUIT',symbol:'♥',desc:'Possibilità di recuperare vita uccidendo.',give:g=>{g.lifeSteal+=.17}},
 {name:'LUCKY PIXEL',symbol:'✦',desc:'Colpi critici più frequenti (+20%).',give:g=>{g.critChance+=.2}},
 {name:'SHOCK FIELD',symbol:'⚡',desc:'Colpi elettrici rallentano i nemici.',give:g=>{g.slowChance+=.38}},
 {name:'QUANTUM DASH',symbol:'⇢',desc:'Ricarica dello scatto -30%.',give:g=>{g.dashMax*=.7}},
 {name:'PHASE DRIVE',symbol:'➤',desc:'Velocità di movimento +22%.',give:g=>{g.speed+=40}},
 {name:'REACTOR HEART',symbol:'✚',desc:'Recupera 3 punti vita.',give:g=>{g.hp=clamp(g.hp+3,0,g.maxHp)}},
 {name:'OVERCLOCK',symbol:'◉',desc:'Danni +5. Aumenta il rischio e la potenza.',give:g=>{g.damage+=5;g.fireInterval*=.9}},
 {name:'BOUNTY HUNTER',symbol:'⬟',desc:'Più crediti dai nemici eliminati.',give:g=>{g.bounty+=.35}},
 {name:'SINGULARITY',symbol:'✺',desc:'Proiettili più grandi e incisivi.',give:g=>{g.bulletRadius+=3;g.damage+=2}}
];

function sfx(freq=440,dur=.08,type='square',vol=.035){
 if(!audioEnabled)return;
 try{audioCtx ||= new (window.AudioContext||window.webkitAudioContext)();if(audioCtx.state==='suspended')audioCtx.resume();
 const o=audioCtx.createOscillator(),g=audioCtx.createGain(),t=audioCtx.currentTime;
 o.type=type;o.frequency.setValueAtTime(freq,t);o.frequency.exponentialRampToValueAtTime(Math.max(65,freq*.56),t+dur);
 g.gain.setValueAtTime(vol,t);g.gain.exponentialRampToValueAtTime(.0001,t+dur);
 o.connect(g);g.connect(audioCtx.destination);o.start(t);o.stop(t+dur+.01);}catch(e){}
}
// Three original MP3 tracks accompany the game (menu, exploration, boss).
// Browsers require a user gesture before playback: Start/♪ unlocks music.
const MUSIC_URLS={menu:'/audio/menu.mp3',explore:'/audio/explore.mp3',boss:'/audio/boss.mp3'};
const musicPlayers=[new Audio(),new Audio()];
for(const player of musicPlayers){player.loop=true;player.preload='auto';player.playsInline=true;player.volume=0;}
let musicTrack=null,musicIndex=0,musicFade=null;
let musicVolume=.52;
try{
 audioEnabled=localStorage.getItem('overclock_audio_enabled')!=='false';
 const stored=Number(localStorage.getItem('overclock_music_volume'));
 if(Number.isFinite(stored)&&stored>=0&&stored<=1&&localStorage.getItem('overclock_music_volume')!==null)musicVolume=stored;
}catch(_){/* Preferenze non disponibili in navigazione privata */}
function musicLevel(){return (state==='paused'||state==='choose'? .62 : 1)*musicVolume*.64;}
function refreshAudioControls(){
 const on=audioEnabled,header=$('#audioBtn'),hud=$('#hudAudioBtn'),pause=$('#pauseMusicBtn');
 header.textContent=on?'♫':'♫̸';header.setAttribute('aria-pressed',String(on));
 header.title=on?'Disattiva musica e suoni':'Attiva musica e suoni';
 hud.textContent=on?'♫ ON':'♫ OFF';hud.setAttribute('aria-pressed',String(on));
 hud.title=header.title;
 pause.textContent=on?'♫ MUSICA ATTIVA':'♫ MUSICA DISATTIVATA';pause.setAttribute('aria-pressed',String(on));
 $('#musicVolume').value=String(Math.round(musicVolume*100));
 $('#musicVolumeValue').textContent=Math.round(musicVolume*100)+'%';
}
function stopMusic(){
 for(const player of musicPlayers){player.pause();player.volume=0;}
 musicTrack=null;musicFade=null;
}
function selectMusic(track){
 if(!audioEnabled)return;
 if(!MUSIC_URLS[track])return;
 if(musicTrack===track){
  const player=musicPlayers[musicIndex];
  if(player.paused)player.play().catch(()=>{});
  return;
 }
 // A second audio element allows a smooth transition without silence.
 if(musicFade){musicFade.from.pause();musicFade.from.volume=0;musicFade=null;}
 const from=musicTrack?musicPlayers[musicIndex]:null;
 const toIndex=1-musicIndex,to=musicPlayers[toIndex];
 to.pause();to.src=MUSIC_URLS[track];to.currentTime=0;to.volume=0;
 const attempt=to.play();if(attempt?.catch)attempt.catch(()=>{/* Click Start or ♪ to unlock audio. */});
 musicFade={from,to,started:performance.now(),duration:850};
 musicIndex=toIndex;musicTrack=track;
}
function activeMusicScene(){return !game.p||state==='menu'||state==='ended'?'menu':world?.room?.type==='boss'?'boss':'explore';}
function updateMusicFade(now){
 if(!audioEnabled)return;
 const target=musicLevel();
 if(musicFade){
  const fraction=clamp((now-musicFade.started)/musicFade.duration,0,1);
  musicFade.to.volume=target*fraction;
  if(musicFade.from)musicFade.from.volume=target*(1-fraction);
  if(fraction>=1){if(musicFade.from){musicFade.from.pause();musicFade.from.volume=0}musicFade=null}
 }else if(musicTrack){musicPlayers[musicIndex].volume=target}
}
function setAudioEnabled(value){
 audioEnabled=Boolean(value);
 try{localStorage.setItem('overclock_audio_enabled',String(audioEnabled))}catch(_){}
 if(audioEnabled){selectMusic(activeMusicScene());sfx(730,.09,'sine',.025)}else stopMusic();
 refreshAudioControls();
}
function toast(message){els.toast.textContent=message;els.toast.classList.remove('hidden');clearTimeout(toastTimeout);toastTimeout=setTimeout(()=>els.toast.classList.add('hidden'),2300)}
function showPanel(name){
 currentPanel=name;els.overlay.classList.remove('hidden');
 for(const [id,el] of [['menu',els.menu],['board',els.board],['items',els.items],['end',els.end],['pause',els.pausePanel],['quitConfirm',els.quitConfirmPanel]])el.classList.toggle('hidden',id!==name);
 if(name==='board')refreshBoard();
}
function hidePanel(){els.overlay.classList.add('hidden');currentPanel='';}
function setStatus(ok,label){els.online.classList.toggle('online',ok);els.online.classList.toggle('offline',!ok);els.online.lastChild.textContent=' '+label;}
async function api(path,options={}){
 const controller=new AbortController(),timeout=setTimeout(()=>controller.abort(),6500);
 try{const res=await fetch('/api/'+path,{...options,signal:controller.signal,headers:{'Content-Type':'application/json',...(options.headers||{})}});
 const obj=await res.json();if(!res.ok || !obj.ok)throw Error(obj.error||'Server non disponibile');return obj;
 }finally{clearTimeout(timeout)}
}
async function checkOnline(){try{await api('health');setStatus(true,'ONLINE');return true}catch(e){setStatus(false,'MODALITÀ LOCALE');return false}}
async function refreshBoard(){
 const root=$('#leaderboardRows');root.innerHTML='<div class="empty-rank">Connessione alla classifica...</div>';
 try{const response=await api('leaderboard');root.innerHTML='';if(!response.items.length){root.innerHTML='<div class="empty-rank">Nessun punteggio. Diventa il primo!</div>';return}
 for(let i=0;i<response.items.length;i++){
 const item=response.items[i],row=document.createElement('div');row.className='rank-row';
 const pos=document.createElement('span');pos.className='pos';pos.textContent=String(i+1).padStart(2,'0');
 const name=document.createElement('span');name.textContent=item.nickname;
 const score=document.createElement('span');score.textContent=Number(item.score).toLocaleString('it-IT');
 row.append(pos,name,score);root.append(row);
 }
 }catch(e){root.innerHTML='<div class="empty-rank">Classifica non disponibile. '+String(e.message).slice(0,95)+'</div>'}
}
function seeded(seed){let x=seed>>>0;return ()=>{x|=0;x=x+0x6D2B79F5|0;let t=Math.imul(x^x>>>15,1|x);t=t+Math.imul(t^t>>>7,61|t)^t;return ((t^t>>>14)>>>0)/4294967296;}}
function graph(){
 const seed=randi(100000,999999),rng=seeded(seed),pick=a=>a[Math.floor(rng()*a.length)];
 const map=new Map(),key=(x,y)=>x+','+y;
 const first={x:0,y:0,type:'start',visited:false,cleared:true,spawned:false,itemsReceived:false};map.set(key(0,0),first);
 const dirs=[[0,-1],[1,0],[0,1],[-1,0]];
 while(map.size<9){const nodes=[...map.values()],base=pick(nodes),opts=dirs.map(([dx,dy])=>({x:base.x+dx,y:base.y+dy})).filter(p=>Math.abs(p.x)<=3&&Math.abs(p.y)<=3&&!map.has(key(p.x,p.y)));
 if(!opts.length)continue;const n=pick(opts);map.set(key(n.x,n.y),{...n,type:'combat',visited:false,cleared:false,spawned:false,itemsReceived:false})}
 const q=[first],ds=new Map([[key(0,0),0]]);
 while(q.length){const node=q.shift(),d=ds.get(key(node.x,node.y));for(const [dx,dy]of dirs){const n=map.get(key(node.x+dx,node.y+dy));if(n&&!ds.has(key(n.x,n.y))){ds.set(key(n.x,n.y),d+1);q.push(n)}}}
 const sorted=[...map.values()].filter(r=>r!==first).sort((a,b)=>ds.get(key(b.x,b.y))-ds.get(key(a.x,a.y)));
 const boss=sorted[0];boss.type='boss';boss.variant=game.bossVariant;const treasure=sorted.find(r=>r!==boss&&ds.get(key(r.x,r.y))>=2)||sorted[1];treasure.type='treasure';
 const heal=sorted.find(r=>r!==boss&&r!==treasure&&ds.get(key(r.x,r.y))>=2);if(heal)heal.type='recovery';
 return {seed,map,room:first,rooms:map.size,dirs};
}
function makePlayer(){return {x:W/2,y:H/2,r:16,speed:190,aim:0,hp:6,maxHp:6,damage:18,bulletSpeed:470,bulletRadius:5,fireInterval:.23,shootCd:0,
 dashCd:0,dashMax:1.45,dashTime:0,dashX:0,dashY:0,invuln:0,multishot:1,pierce:0,poisonChance:0,lifeSteal:0,critChance:.08,
 slowChance:0,bounty:0,items:0,credits:0,roomsCleared:1,kills:0,damageTaken:0,walk:0};}
function setRoom(node,from=null){
 const previousRoom=world.room;
 if(previousRoom && previousRoom!==node)previousRoom.savedPickups=game.pickups||[];
 world.room=node;node.visited=true;selectMusic(node.type==='boss'?'boss':'explore');
 // 'from' e' la porta da cui si e' USCITI. Nella nuova stanza si entra dal lato opposto.
 if(from){const p=game.p;if(from==='left'){p.x=X2-80;p.y=H/2}else if(from==='right'){p.x=X1+80;p.y=H/2}
 else if(from==='top'){p.y=Y2-80;p.x=W/2}else if(from==='bottom'){p.y=Y1+80;p.x=W/2}
 p.dashTime=0;p.invuln=Math.max(p.invuln,.22);}
 game.bullets=[];game.hostile=[];game.enemies=[];game.pickups=node.savedPickups||[];game.particles=[];
 if(node.type==='treasure'&&!node.itemsReceived){node.cleared=true;node.itemsReceived=true;game.p.roomsCleared++;offerItems();return}
 if(node.type==='recovery'&&!node.spawned){node.cleared=true;node.spawned=true;game.p.roomsCleared++;game.pickups.push({x:W/2,y:H/2,type:'heart',t:0});toast('STANZA DI RIPARAZIONE')}
 if(!node.spawned&&!node.cleared){node.spawned=true;spawnRoom(node)}
 else if(node.cleared){toast(node.type==='start'?'SYSTEM ONLINE':'STANZA SICURA')}
}
function spawnRoom(room){
 if(room.type==='boss'){
  const hydra=room.variant==='hydra';
  game.enemies.push({type:'boss',variant:hydra?'hydra':'guardian',x:W/2,y:205,r:hydra?49:55,
    hp:hydra?680:760,max:hydra?680:760,speed:25,shootCd:hydra?.8:1,shootCd2:hydra?1.3:1.7,ang:0,poison:0,slow:0,flash:0,phaseTwo:false});
  toast('⚠ ZONA BOSS — '+BOSS_NAMES[room.variant||'guardian']);sfx(160,.42,'sawtooth',.08);return;
 }
 const depth=Math.abs(room.x)+Math.abs(room.y),n=clamp(3+Math.floor(depth*.8)+randi(0,2),3,8);
 for(let i=0;i<n;i++){
  const types=depth<2?['chaser','chaser','shooter','dasher']:['chaser','shooter','dasher','tank','turret'];
  const type=types[randi(0,types.length-1)];let x,y;
  for(let t=0;t<30;t++){x=rand(X1+85,X2-85);y=rand(Y1+85,Y2-85);if(Math.hypot(x-game.p.x,y-game.p.y)>170)break}
  const base={chaser:[32,12,83],shooter:[24,14,105],dasher:[28,13,92],tank:[90,19,47],turret:[48,17,0]}[type];
  game.enemies.push({type,x,y,hp:base[0]+depth*6,max:base[0]+depth*6,r:base[1],speed:base[2],shootCd:rand(.8,2.4),lungeCd:rand(.9,2),lungeTime:0,vx:0,vy:0,poison:0,slow:0,flash:0,ang:0});
 }
}
function score(){const p=game.p;if(!p)return 0;const dur=Math.floor((Date.now()-game.startedAt)/1000);
 return Math.max(0,p.kills*120 + p.roomsCleared*420 + p.items*180 + p.credits*40 -p.damageTaken*35+(game.victory?6200+Math.max(0,360-dur)*8:0));}
async function startGame(){
 const nick=els.nick.value.trim().replace(/\s+/g,' ');els.error.textContent='';
 if(!/^[\p{L}\p{N}_ -]{2,16}$/u.test(nick)){els.error.textContent='Inserisci un nickname valido (2–16 caratteri).';els.nick.focus();return}
 if(abandoning)return;
 // Start button provides the gesture required to play audio on desktop browsers.
 selectMusic('explore');
 els.start.disabled=true;els.start.textContent='CONNESSIONE...';
 let online=true, bossVariant='guardian';
 try{const obj=await api('start',{method:'POST',body:JSON.stringify({nickname:nick})});runId=obj.run_id;bossVariant=obj.boss_variant==='hydra'?'hydra':'guardian';setStatus(true,'ONLINE');}
 catch(e){runId=null;online=false;bossVariant=offlineBoss();setStatus(false,'MODALITÀ LOCALE');}
 els.start.disabled=false;els.start.innerHTML='INIZIA LA PARTITA <span>↗</span>';
 game={p:makePlayer(),enemies:[],bullets:[],hostile:[],pickups:[],particles:[],text:[],shake:0,elapsed:0,startedAt:Date.now(),victory:false,ended:false,
 flash:0,online,nick,bossVariant,frame:0,roomClearedNotified:false,ownedItems:new Set()};
 world=graph();els.seed.textContent='SEED: '+world.seed;setRoom(world.room);state='playing';hidePanel();keys.clear();canvas.focus();sfx(580,.15,'sine',.06);
 if(!online)toast('DEMO OFFLINE: PUNTEGGI NON CONDIVISI');
}
function endGame(won){
 if(game.ended)return;game.ended=true;game.victory=won;state='ended';selectMusic('menu');keys.clear();pointer.down=false;
 const p=game.p,stats={run_id:runId,kills:p.kills,rooms:p.roomsCleared,items:p.items,coins:p.credits,damage_taken:p.damageTaken,victory:won,duration:Math.floor((Date.now()-game.startedAt)/1000)};
 $('#endEyebrow').textContent=won?'ACCESSO CORE / COMPLETATO':'ACCESSO CORE / INTERROTTO';
 $('#endTitle').innerHTML=won?'SISTEMA <em>LIBERATO</em>':'SEI STATO <em>SCONFITTO</em>';
 $('#endDescription').textContent=won?'Hai sconfitto '+BOSS_NAMES[game.bossVariant]+'. La rete è salva, ma il record può ancora essere migliorato.':'La simulazione ha avuto la meglio. Un altro tentativo, un nuovo percorso, un nuovo record.';
 $('#endScore').textContent=score().toLocaleString('it-IT');
 $('#endStats').innerHTML=`<span>${p.kills} NEMICI</span><span>${p.roomsCleared} STANZE</span><span>${p.items} ARTEFATTI</span><span>${stats.duration}s</span>`;
 els.save.className='save-status';els.save.textContent=runId?'Invio punteggio alla classifica online...':'Modalità locale: il punteggio non viene salvato online.';
 showPanel('end');sfx(won?800:140,.48,won?'triangle':'sawtooth',.09);
 if(runId){api('finish',{method:'POST',body:JSON.stringify(stats)}).then(x=>{
  els.save.textContent=`✓ Punteggio registrato online · posizione #${x.rank}`;els.save.className='save-status ok';
  $('#endScore').textContent=Number(x.score).toLocaleString('it-IT');
 }).catch(e=>{els.save.textContent='Punteggio non salvato: '+e.message;els.save.className='save-status fail';});}
}
function offerItems(){
 state='choose';keys.clear();pointer.down=false;
 const available=itemDefs.filter(item=>!game.ownedItems.has(item.name));
 const pool=available.length>=3?available:[...itemDefs];
 for(let i=pool.length-1;i>0;i--){const j=randi(0,i);[pool[i],pool[j]]=[pool[j],pool[i]]}
 const selected=pool.slice(0,3),choices=$('#itemChoices');choices.innerHTML='';
 for(const item of selected){const b=document.createElement('button');b.className='item-choice';
  const icon=document.createElement('span');icon.className='item-symbol';icon.textContent=item.symbol;
  const name=document.createElement('strong');name.textContent=item.name;
  const desc=document.createElement('small');desc.textContent=item.desc;
  b.append(icon,name,desc);b.addEventListener('click',()=>{item.give(game.p);game.ownedItems.add(item.name);game.p.items++;state='playing';hidePanel();sfx(780,.2,'sine',.055);toast('ARTEFATTO: '+item.name);canvas.focus();});choices.append(b);
 }
 showPanel('items');
}
function spawnParticle(x,y,color,n=8,power=120){for(let i=0;i<n;i++){
 if(game.particles.length>220)game.particles.shift();const a=rand(0,TAU),s=rand(power*.2,power);game.particles.push({x,y,vx:Math.cos(a)*s,vy:Math.sin(a)*s,t:rand(.23,.65),life:.7,r:rand(1.3,4),color});
}}
function floating(x,y,value,color='#ffffff'){game.text.push({x,y,t:.7,value,color});}
function bullet(x,y,dx,dy,from,opts={}){
 const arr=from==='player'?game.bullets:game.hostile;
 if(arr.length>250)return;
 arr.push({x,y,vx:dx,vy:dy,r:opts.r||6,damage:opts.damage||1,pierce:opts.pierce||0,t:opts.t||2.5,color:opts.color||'#ff6c92',poison:opts.poison||false,crit:opts.crit||false,slow:opts.slow||false,hit:new Set()});
}
function playerShoot(dx,dy){const p=game.p;if(p.shootCd>0)return;p.shootCd=p.fireInterval;
 const a=Math.atan2(dy,dx);p.aim=a;const count=clamp(p.multishot,1,7);
 for(let i=0;i<count;i++){
  const ang=a+(i-(count-1)/2)*.18,crit=Math.random()<p.critChance;
  bullet(p.x+Math.cos(ang)*23,p.y+Math.sin(ang)*23,Math.cos(ang)*p.bulletSpeed,Math.sin(ang)*p.bulletSpeed,'player',
   {r:p.bulletRadius+(crit?1:0),damage:p.damage*(crit?1.8:1),pierce:p.pierce,color:crit?'#ffdd89':'#bdfb75',poison:Math.random()<p.poisonChance,crit,slow:Math.random()<p.slowChance});
 }
 sfx(480+rand(-50,50),.045,'triangle',.014);
}
function hurt(amount=1){const p=game.p;if(p.invuln>0||game.ended)return;
 p.hp=Math.max(0,p.hp-amount);p.invuln=1.05;p.damageTaken+=amount;game.shake=11;game.flash=.35;sfx(135,.24,'sawtooth',.06);
 spawnParticle(p.x,p.y,'#ff7991',15,190);floating(p.x,p.y-24,'-'+amount,'#ff7991');if(p.hp<=0)endGame(false);
}
function enemyKill(e){if(e.dead)return;e.dead=true;game.p.kills++;game.shake=Math.min(8,game.shake+2);
 spawnParticle(e.x,e.y,e.type==='boss'?'#eeb8ff':'#ff6785',e.type==='boss'?48:14,e.type==='boss'?300:150);sfx(195+rand(-20,80),.13,'sawtooth',.035);
 if(e.type==='boss'){world.room.cleared=true;game.p.roomsCleared++;endGame(true);return}
 const p=game.p;
 if(Math.random()<.33+p.bounty){game.pickups.push({x:e.x,y:e.y,type:'credit',t:0});}
 if(Math.random()<.10){game.pickups.push({x:e.x+12,y:e.y,type:'heart',t:0})}
 // I talismani ora possono cadere anche dai nemici, non soltanto nelle stanze evento.
 if(p.items<9 && Math.random()<.115){game.pickups.push({x:e.x-14,y:e.y-12,type:'relic',t:0})}
 if(Math.random()<p.lifeSteal){p.hp=clamp(p.hp+1,0,p.maxHp);floating(e.x,e.y-20,'+HP','#83f3ad');}
}
function damageEnemy(e,hit){if(e.dead)return;e.hp-=hit.damage;e.flash=.12;if(hit.poison)e.poison=Math.max(e.poison,2.8);if(hit.slow)e.slow=Math.max(e.slow,1.8);
 spawnParticle(hit.x,hit.y,hit.crit?'#ffdc91':'#a5f671',hit.crit?8:4,85);if(hit.crit)floating(e.x,e.y-15,'CRIT','#ffd78e');if(e.hp<=0)enemyKill(e);
}
function physics(dt){
 const p=game.p;p.shootCd=Math.max(0,p.shootCd-dt);p.dashCd=Math.max(0,p.dashCd-dt);p.invuln=Math.max(0,p.invuln-dt);p.dashTime=Math.max(0,p.dashTime-dt);
 let mx=Number(keys.has('KeyD')||keys.has('d'))-Number(keys.has('KeyA')||keys.has('a'));
 let my=Number(keys.has('KeyS')||keys.has('s'))-Number(keys.has('KeyW')||keys.has('w'));
 const mag=Math.hypot(mx,my)||1;mx/=mag;my/=mag;
 if(p.dashTime>0){mx=p.dashX;my=p.dashY}else{if((keys.has('Space'))&&p.dashCd<=0&&(mx||my)){p.dashTime=.19;p.dashCd=p.dashMax;p.dashX=mx;p.dashY=my;p.invuln=Math.max(p.invuln,.24);spawnParticle(p.x,p.y,'#68e4f2',14,170);sfx(610,.12,'triangle',.045)}}
 const speed=p.dashTime>0?650:p.speed;
 p.x=clamp(p.x+mx*speed*dt,X1+24,X2-24);p.y=clamp(p.y+my*speed*dt,Y1+24,Y2-24);p.walk+=dt*(mx||my?10:2);
 let ax=Number(keys.has('ArrowRight'))-Number(keys.has('ArrowLeft'));
 let ay=Number(keys.has('ArrowDown'))-Number(keys.has('ArrowUp'));
 if(ax||ay){const s=Math.hypot(ax,ay);playerShoot(ax/s,ay/s)}
 else if(pointer.down && pointer.inside){const dx=pointer.x-p.x,dy=pointer.y-p.y,s=Math.hypot(dx,dy);if(s>12)playerShoot(dx/s,dy/s)}
 const k=(x,y)=>x+','+y,r=world.room;
 if(r.cleared){const d=[['top',0,-1,Math.abs(p.x-W/2)<60&&p.y<Y1+32],['right',1,0,Math.abs(p.y-H/2)<60&&p.x>X2-32],
  ['bottom',0,1,Math.abs(p.x-W/2)<60&&p.y>Y2-32],['left',-1,0,Math.abs(p.y-H/2)<60&&p.x<X1+32]];
 for(const [which,dx,dy,near] of d)if(near){const dest=world.map.get(k(r.x+dx,r.y+dy));if(dest){ setRoom(dest,which);return}}}
}
function updateEnemies(dt){const p=game.p;
 for(const e of game.enemies){if(e.dead)continue;e.flash=Math.max(0,e.flash-dt);e.slow=Math.max(0,e.slow-dt);
 if(e.poison>0){e.poison-=dt;e.hp-=5*dt;if(e.hp<=0){enemyKill(e);continue}}
 const a=angle(e,p),d=dist(e,p),mul=e.slow>0?.42:1;
 if(e.type==='chaser'||e.type==='tank'){e.x+=Math.cos(a)*e.speed*mul*dt;e.y+=Math.sin(a)*e.speed*mul*dt}
 if(e.type==='shooter'){
  const move=(d>210?1:d<130?-1:0);e.x+=(Math.cos(a)*move-Math.sin(a)*.42)*e.speed*mul*dt;
  e.y+=(Math.sin(a)*move+Math.cos(a)*.42)*e.speed*mul*dt;
  e.shootCd-=dt;if(e.shootCd<=0){e.shootCd=rand(1.25,2.0);bullet(e.x,e.y,Math.cos(a)*220,Math.sin(a)*220,'enemy',{r:6,color:'#f78ab1',t:3});sfx(290,.07,'square',.012)}
 }
 if(e.type==='dasher'){
  e.lungeCd-=dt;
  if(e.lungeTime>0){e.x+=e.vx*dt*mul;e.y+=e.vy*dt*mul;e.lungeTime-=dt}
  else if(e.lungeCd<0){e.lungeTime=.42;e.lungeCd=rand(2,2.6);e.vx=Math.cos(a)*320;e.vy=Math.sin(a)*320;spawnParticle(e.x,e.y,'#ffab72',6,65)}
  else {e.x+=Math.cos(a)*e.speed*.34*dt*mul;e.y+=Math.sin(a)*e.speed*.34*dt*mul}
 }
 if(e.type==='turret'){
   e.shootCd-=dt;if(e.shootCd<=0){e.shootCd=2.2;for(let i=0;i<4;i++){const b=a+i*Math.PI/2;bullet(e.x,e.y,Math.cos(b)*180,Math.sin(b)*180,'enemy',{r:7,color:'#ffa6d9',t:4})}}
 }
 if(e.type==='boss'){
  const phase=e.hp<e.maxHp*.5?2:1;
  if(phase===2&&!e.phaseTwo){e.phaseTwo=true;toast('⚠ SECONDA FASE — '+BOSS_NAMES[e.variant]);spawnParticle(e.x,e.y,'#ff658f',26,250);sfx(110,.38,'sawtooth',.09)}
  e.ang+=dt*(e.variant==='hydra'?(phase===2?4.2:3.1):(phase===2?2.7:1.9));
  if(e.variant==='hydra'){
   // Null Hydra: serpentina aggressiva e doppia spirale; diversa dal Guardian.
   e.x=W/2+Math.sin(game.elapsed*1.3)*210;
   e.y=235+Math.sin(game.elapsed*1.8)*65;
   e.shootCd-=dt;e.shootCd2-=dt;
   if(e.shootCd<=0){e.shootCd=phase===2?.43:.71;
    for(let side of [-1,1]){const b=e.ang+side*.8;
     bullet(e.x+side*23,e.y,Math.cos(b)*(phase===2?252:205),Math.sin(b)*(phase===2?252:205),'enemy',{r:7,color:'#ff9c58',t:3.4});}
    sfx(225,.06,'sawtooth',.022);
   }
   if(e.shootCd2<=0){e.shootCd2=phase===2?1.4:2.0;
    const aim=angle(e,p),n=phase===2?7:5;
    for(let i=0;i<n;i++){const b=aim+(i-(n-1)/2)*.21;
     bullet(e.x,e.y,Math.cos(b)*235,Math.sin(b)*235,'enemy',{r:7,color:'#ffcb8e',t:3.5});}
   }
  }else{
   // Core Guardian: onde radiali e scariche mirate a tre colpi.
   e.x=W/2+Math.sin(game.elapsed*.75)*115;e.y=200+Math.cos(game.elapsed*.95)*43;
   e.shootCd-=dt;e.shootCd2-=dt;
   if(e.shootCd<=0){e.shootCd=phase===2?.86:1.35;
    const count=phase===2?13:9;for(let i=0;i<count;i++){const b=i/count*TAU+e.ang;
     bullet(e.x,e.y,Math.cos(b)*(phase===2?225:170),Math.sin(b)*(phase===2?225:170),'enemy',{r:6,color:phase===2?'#ff7899':'#ce8eff',t:4});}
    sfx(170,.09,'sawtooth',.03);
   }
   if(e.shootCd2<=0){e.shootCd2=phase===2?1.15:2;
    const aim=angle(e,p);for(const off of [-.3,0,.3])bullet(e.x,e.y,Math.cos(aim+off)*260,Math.sin(aim+off)*260,'enemy',{r:8,color:'#ffe0a0',t:4});
   }
  }
 }
 e.x=clamp(e.x,X1+e.r,X2-e.r);e.y=clamp(e.y,Y1+e.r,Y2-e.r);
 if(dist(e,p)<e.r+p.r*.68){hurt(e.type==='boss'?2:1)}
 }
 game.enemies=game.enemies.filter(e=>!e.dead);
 if(game.enemies.length===0&&!world.room.cleared&&world.room.type!=='boss'){
  world.room.cleared=true;p.roomsCleared++;game.pickups.push({x:W/2,y:H/2,type:Math.random()<.35?'heart':'credit',t:0});
  toast('STANZA COMPLETATA — PORTE SBLOCCATE');sfx(820,.2,'triangle',.055);
  if(p.items<9 && ([2,4,6].includes(p.roomsCleared)||Math.random()<.48))offerItems();
 }
}
function updateBullets(dt){
 for(const [arr,friendly] of [[game.bullets,true],[game.hostile,false]]){
 for(const b of arr){b.x+=b.vx*dt;b.y+=b.vy*dt;b.t-=dt;
 if(b.x<X1+6||b.x>X2-6||b.y<Y1+6||b.y>Y2-6){b.t=0;continue}
 if(friendly){for(const e of game.enemies){if(!e.dead&&!b.hit.has(e)&&dist(e,b)<e.r+b.r){b.hit.add(e);damageEnemy(e,b);b.pierce--;if(b.pierce<0){b.t=0;break}}}}
 else if(dist(b,game.p)<game.p.r+b.r){hurt(1);b.t=0}
 }
 }
 game.bullets=game.bullets.filter(b=>b.t>0);game.hostile=game.hostile.filter(b=>b.t>0);
}
function updatePickups(dt){for(const item of game.pickups){item.t+=dt;const p=game.p;if(dist(item,p)<p.r+18){
 if(item.type==='heart'){p.hp=Math.min(p.maxHp,p.hp+1);floating(item.x,item.y,'+1 HP','#8eeab5');sfx(850,.16,'sine',.03)}
 else if(item.type==='relic'){item.t=-999;offerItems();toast('TALISMANO TROVATO — SCEGLI UN POTERE');break;}
 else{p.credits++;floating(item.x,item.y,'+40','#ffe293');sfx(770,.12,'sine',.03)}item.t=-999;
 }}game.pickups=game.pickups.filter(p=>p.t>-100)}
function updateFx(dt){for(const p of game.particles){p.x+=p.vx*dt;p.y+=p.vy*dt;p.vx*=.96;p.vy*=.96;p.t-=dt}game.particles=game.particles.filter(p=>p.t>0);
 for(const t of game.text){t.y-=30*dt;t.t-=dt}game.text=game.text.filter(t=>t.t>0);game.shake=Math.max(0,game.shake-45*dt);game.flash=Math.max(0,game.flash-dt)}
function update(dt){
 if(state!=='playing'||!game.p)return;
 game.elapsed+=dt;game.frame++;
 physics(dt);if(state!=='playing')return;
 updateEnemies(dt);if(state!=='playing')return;
 updateBullets(dt);if(state!=='playing')return;
 updatePickups(dt);updateFx(dt);
 if(Date.now()-game.startedAt>8*60*1000){endGame(false);return}
 hudClock+=dt;if(hudClock>.12){hudClock=0;updateHUD()}
}
function updateHUD(){if(!game.p)return;const p=game.p;els.hp.style.width=(p.hp/p.maxHp*100)+'%';els.hpText.textContent=p.hp+' / '+p.maxHp;
 els.score.textContent=String(score()).padStart(6,'0');const t=Math.floor((Date.now()-game.startedAt)/1000);
 els.time.textContent=String(Math.floor(t/60)).padStart(2,'0')+':'+String(t%60).padStart(2,'0');els.rooms.textContent=p.roomsCleared+' / '+world.rooms;
}
// --- Canvas renderer ---
function rr(x,y,w,h,r=9){ctx.beginPath();ctx.roundRect(x,y,w,h,r)}
function rect(x,y,w,h,c){ctx.fillStyle=c;ctx.fillRect(x,y,w,h)}
function circle(x,y,r,color){ctx.beginPath();ctx.arc(x,y,r,0,TAU);ctx.fillStyle=color;ctx.fill()}
function outline(x,y,r,color,lw=2){ctx.beginPath();ctx.arc(x,y,r,0,TAU);ctx.strokeStyle=color;ctx.lineWidth=lw;ctx.stroke()}
function drawBackground(){
 rect(0,0,W,H,'#080d17');const t=performance.now()/1000;
 ctx.save();for(const s of decoStars){ctx.globalAlpha=.2+Math.sin(t*s.s+s.x)*.13;circle(s.x,s.y,s.r,'#a5d5df')}ctx.restore();
 const grd=ctx.createRadialGradient(480,300,80,480,300,550);grd.addColorStop(0,'#253b48');grd.addColorStop(1,'#0b111e');rect(0,0,W,H,grd);
 ctx.save();ctx.strokeStyle='#b4ebda0a';ctx.lineWidth=1;for(let x=0;x<W;x+=24){ctx.beginPath();ctx.moveTo(x,0);ctx.lineTo(x,H);ctx.stroke()}
 for(let y=0;y<H;y+=24){ctx.beginPath();ctx.moveTo(0,y);ctx.lineTo(W,y);ctx.stroke()}ctx.restore();
}
function drawRoomDetails(room,rng,t){
 const boss=room.type==='boss',hot=boss?'#ff5c6a':room.type==='treasure'?'#e8be61':room.type==='recovery'?'#74e8a6':'#60c7d4';
 // Ventilation and worn circuitry etched on the floor: decorative, no collision change.
 ctx.save();ctx.lineWidth=2;
 for(let i=0;i<16;i++){
  const x=X1+55+Math.floor(rng()*18)*39,y=Y1+55+Math.floor(rng()*9)*39;
  ctx.strokeStyle=rng()>.5?'#668e9b35':'#0a15225b';ctx.beginPath();ctx.moveTo(x,y);ctx.lineTo(x+24,y);ctx.lineTo(x+24,y+11);ctx.stroke();
  circle(x+24,y+11,2,hot);
 }
 for(const side of [-1,1]){
  const x=side<0?X1+28:X2-53;
  for(let i=0;i<4;i++){
   const y=Y1+60+i*103;if(Math.abs(y-H/2)<53)continue;
   rect(x-6,y-8,40,54,'#0b1822');rect(x-1,y-4,30,46,'#29404d');
   rect(x+3,y,22,5,hot);rect(x+3,y+12,22,2,'#09151f');rect(x+3,y+21,22,2,'#09151f');
   circle(x+6,y+35,2,'#e6d0a1');circle(x+16,y+35,2,'#7cf7aa');
  }
 }
 ctx.lineWidth=4;ctx.strokeStyle=boss?'#a242528c':'#285b6388';
 ctx.beginPath();ctx.moveTo(X1+75,Y1+32);ctx.lineTo(X1+112,Y1+32);ctx.lineTo(X1+112,Y1+84);
 ctx.moveTo(X2-75,Y2-32);ctx.lineTo(X2-112,Y2-32);ctx.lineTo(X2-112,Y2-84);ctx.stroke();
 // Animated central emblem uniquely identifies each kind of room.
 ctx.translate(W/2,H/2);ctx.strokeStyle=hot;ctx.globalAlpha=boss?.58:.26;ctx.lineWidth=boss?4:2;
 if(boss){
  ctx.rotate(t*.17);for(let j=0;j<3;j++){ctx.rotate(TAU/3);ctx.beginPath();ctx.moveTo(0,-110);ctx.lineTo(18,-74);ctx.lineTo(-18,-74);ctx.closePath();ctx.stroke()}
  outline(0,0,93,hot,3);outline(0,0,63,hot,2);ctx.rotate(-t*.17);ctx.globalAlpha=.65;
  ctx.font='900 54px monospace';ctx.textAlign='center';ctx.fillStyle=hot;ctx.fillText('☠',0,18);
 }else if(room.type==='treasure'){
  ctx.rotate(Math.PI/4);ctx.strokeRect(-59,-59,118,118);ctx.strokeRect(-42,-42,84,84);ctx.rotate(-Math.PI/4);
  ctx.font='900 53px monospace';ctx.textAlign='center';ctx.fillStyle=hot;ctx.fillText('✦',0,18);
 }else if(room.type==='recovery'){
  outline(0,0,69,hot,3);rect(-12,-41,24,82,hot);rect(-41,-12,82,24,hot);
 }else{
  ctx.rotate(Math.PI/4);ctx.strokeRect(-55,-55,110,110);ctx.strokeRect(-38,-38,76,76);
 }
 ctx.restore();
}
function drawArena(){
 if(!world)return;const room=world.room,t=performance.now()/1000,seed=world.seed+room.x*31+room.y*71;
 const rng=seeded(seed),boss=room.type==='boss';
 const palette=boss?['#30202b','#372431','#3d2936','#271d29']:
  room.type==='recovery'?['#19372e','#18352c','#214137','#183027']:
  room.type==='treasure'?['#383026','#403528','#322b27','#342c22']:
  ['#192d3b','#1f3541','#223744','#172a36'];
 rect(X1,Y1,X2-X1,Y2-Y1,palette[0]);
 for(let y=Y1+6;y<Y2-6;y+=34)for(let x=X1+6;x<X2-6;x+=34){
  const d=rng(),c=palette[Math.floor(d*palette.length)];rect(x,y,32,32,c);
  if(d>.89){rect(x+5,y+7,23,2,boss?'#94535d':'#406575');rect(x+5,y+11,2,12,'#0d1e29');}
  if(d<.09){rect(x+11,y+13,12,5,'#0a1720');circle(x+17,y+15,2,boss?'#ff8493':'#64d3d5');}
 }
 drawRoomDetails(room,rng,t);
 // Walls have depth, lights, bolts and dark recesses.
 rect(X1-18,Y1-19,X2-X1+36,24,'#060e19');rect(X1-18,Y2-5,X2-X1+36,24,'#07111b');
 rect(X1-18,Y1,23,Y2-Y1,'#07121d');rect(X2-5,Y1,23,Y2-Y1,'#07121d');
 const edge=boss?'#f46b83':room.type==='treasure'?'#ffd176':'#63c7bf';
 rect(X1+6,Y1-8,X2-X1-12,4,edge);rect(X1+6,Y2+3,X2-X1-12,3,edge);
 for(let i=0;i<13;i++){const x=X1+26+i*64;circle(x,Y1-12,3,'#314a59');circle(x,Y2+10,3,'#314a59');}
 // An adjacent boss room has a unique crimson gateway and warning emblem.
 for(const [side,dx,dy,x,y,horizontal] of [['top',0,-1,W/2,Y1,1],['right',1,0,X2,H/2,0],['bottom',0,1,W/2,Y2,1],['left',-1,0,X1,H/2,0]]){
  const target=world.map.get((room.x+dx)+','+(room.y+dy));if(!target)continue;
  const locked=!room.cleared,toBoss=target.type==='boss',glow=toBoss?'#ff697a':locked?'#ef607d':'#a7f67d';
  if(horizontal){rect(x-55,y-14,110,26,'#08111b');rect(x-45,y-10,90,20,toBoss?'#6b2635':locked?'#693243':'#254c49');rect(x-34,y-11,68,5,glow);}
  else{rect(x-13,y-55,26,110,'#08111b');rect(x-9,y-45,20,90,toBoss?'#6b2635':locked?'#693243':'#254c49');rect(x-12,y-34,5,68,glow);}
  if(toBoss){ctx.font='900 22px monospace';ctx.fillStyle='#ffb0b4';ctx.textAlign='center';ctx.fillText('☠',horizontal?x:x+(side==='left'?37:-37),horizontal?y+(side==='top'?41:-30):y+7);}
 }
 ctx.textAlign='center';ctx.font='900 15px monospace';ctx.fillStyle=boss?'#ff9fac':room.type==='recovery'?'#adf4c3':room.type==='treasure'?'#f8dfa5':'#9dd5e4';
 if(boss){ctx.fillText('⚠   BOSS CHAMBER   ⚠',W/2,Y1+35);ctx.font='700 11px monospace';ctx.fillText(BOSS_NAMES[game.bossVariant],W/2,Y1+53)}
 else if(room.type==='recovery')ctx.fillText('✚   RESTORATION ZONE',W/2,Y1+39);
 else if(room.type==='treasure')ctx.fillText('✦   ARTIFACT VAULT',W/2,Y1+39);
 ctx.save();ctx.globalAlpha=.35+.20*Math.sin(t*2);rect(X1+18,Y1+16,24,3,'#78b6c1');rect(X2-41,Y2-20,24,3,'#78b6c1');ctx.restore();
}
function drawPickup(p,t){ctx.save();ctx.translate(p.x,p.y+Math.sin(p.t*4)*3);ctx.rotate(p.t*1.8);
 ctx.shadowBlur=20;ctx.shadowColor=p.type==='heart'?'#91f6be':p.type==='relic'?'#c58dff':'#ffda79';
 if(p.type==='heart'){ctx.fillStyle='#83f6b4';ctx.font='bold 29px monospace';ctx.textAlign='center';ctx.fillText('♥',0,9)}
 else if(p.type==='relic'){ctx.rotate(-p.t*.9);ctx.fillStyle='#b58dff';ctx.beginPath();ctx.moveTo(0,-19);ctx.lineTo(15,0);ctx.lineTo(0,19);ctx.lineTo(-15,0);ctx.closePath();ctx.fill();circle(0,0,7,'#38235e');circle(0,0,3,'#ffffff')}
 else{ctx.fillStyle='#ffe391';ctx.beginPath();for(let i=0;i<6;i++){let a=i*TAU/6;const x=Math.cos(a)*11,y=Math.sin(a)*11;i?ctx.lineTo(x,y):ctx.moveTo(x,y)}ctx.closePath();ctx.fill();circle(0,0,4,'#6b5739')}
 ctx.restore()}
function drawEnemy(e,t){ctx.save();ctx.translate(e.x,e.y);const pulse=Math.sin(t*5+e.x)*.12;
 // shadow
 ctx.globalAlpha=.25;ctx.fillStyle='#020813';ctx.beginPath();ctx.ellipse(2,e.r*.8,e.r*1.1,e.r*.4,0,0,TAU);ctx.fill();ctx.globalAlpha=1;
 if(e.type==='boss'){
  if(e.variant==='hydra'){
   ctx.rotate(Math.sin(t*1.9)*.09);ctx.shadowBlur=29;ctx.shadowColor='#ff923b';
   // Hydra has three articulated heads, orange cores, rotating jaws.
   for(let i=-1;i<=1;i++){
    const a=(i-1)*.63+Math.sin(t*1.2+i)*.1;
    ctx.save();ctx.rotate(a);rect(-9,-68,18,50,'#593745');rect(-16,-87,32,31,e.flash?'#fff':'#af523d');
    circle(0,-81,8,'#ffcf72');rect(-20,-65,40,7,'#ec8457');ctx.restore();
   }
   for(let i=0;i<6;i++){ctx.save();ctx.rotate(e.ang+i*TAU/6);rect(27,-4,24,8,'#a2524e');circle(52,0,7,'#f8a164');ctx.restore()}
   circle(0,0,36,e.flash?'#ffffff':'#a9454a');outline(0,0,45,'#ffbb80',4);circle(0,0,20,'#2c2531');circle(0,0,12,'#ffe3a0');
  }else{
   ctx.rotate(Math.sin(t*1.2)*.06);ctx.shadowBlur=25;ctx.shadowColor='#e56cdb';
   for(let i=0;i<8;i++){const a=e.ang+i*TAU/8;ctx.save();ctx.rotate(a);rect(33,-7,24,14,'#8d496e');circle(59,0,8,'#ec82ac');ctx.restore()}
   ctx.rotate(Math.PI/4);rect(-38,-38,76,76,e.flash?'#ffffff':'#623b6f');rect(-28,-28,56,56,'#282744');rect(-13,-13,26,26,'#f999d1');
   ctx.rotate(-Math.PI/4);circle(0,0,10,'#ffdcf0');outline(0,0,47,'#ff95d2',3);
  }
  // La barra principale del boss viene disegnata nella HUD fissa, non sullo sprite che ruota.
  ctx.shadowBlur=0;
 }else if(e.type==='chaser'){
  ctx.rotate(t*.8);for(let i=0;i<5;i++){const a=i*TAU/5;ctx.save();ctx.rotate(a);rect(-3,-19,6,12,'#cf5577');ctx.restore()}
  circle(0,0,e.r,e.flash?'#ffffff':'#cf4c74');circle(0,0,7,'#4b213f');circle(-3,-3,2,'#f2b6c8');
 }else if(e.type==='shooter'){
  ctx.rotate(Math.PI/4);rect(-12,-12,24,24,e.flash?'#ffffff':'#9b70e3');rect(-7,-7,14,14,'#2d2a54');ctx.rotate(-Math.PI/4);rect(-3,-21,6,12,'#daacff');
 }else if(e.type==='dasher'){
  ctx.rotate(angle(e,game.p));ctx.beginPath();ctx.moveTo(21,0);ctx.lineTo(-14,-11);ctx.lineTo(-7,0);ctx.lineTo(-14,11);ctx.closePath();ctx.fillStyle=e.flash?'#fff':'#ffaa74';ctx.fill();
 }else if(e.type==='tank'){
  ctx.rotate(Math.sin(t)*.06);rect(-17,-17,34,34,e.flash?'#fff':'#b04c7b');rect(-12,-12,24,24,'#4b294d');rect(-5,-5,10,10,'#ffc3d9');
  for(const a of [-1,1]){rect(a*13-5,-22,10,6,'#d86f9b');rect(a*13-5,16,10,6,'#d86f9b')}
 }else if(e.type==='turret'){
  rect(-16,-16,32,32,e.flash?'#fff':'#6cafaf');circle(0,0,10,'#1a4554');ctx.rotate(angle(e,game.p));rect(0,-4,24,8,'#a5edeb')
 }
 ctx.restore()}
function drawPlayer(p,t){ctx.save();ctx.translate(p.x,p.y);
 ctx.globalAlpha=.35;ctx.fillStyle='#02101b';ctx.beginPath();ctx.ellipse(0,17,23,11,0,0,TAU);ctx.fill();ctx.globalAlpha=1;
 if(p.invuln>0&&Math.sin(t*24)>0)ctx.globalAlpha=.42;
 if(p.dashTime>0){ctx.shadowColor='#a6f4fa';ctx.shadowBlur=27;outline(0,0,27,'#87e2f6',2)}
 ctx.rotate(p.aim);ctx.fillStyle='#334b65';rect(-14,-14,28,28,'#334b65');
 ctx.fillStyle='#a7deee';rect(-9,-11,19,22,'#92d2de');rect(-1,-7,11,14,'#17384b');
 rect(6,-7,25,5,'#c8f07a');rect(6,2,25,5,'#c8f07a');
 rect(-17,-19,10,8,'#647d98');rect(-17,11,10,8,'#647d98');rect(-13,-10,6,20,'#092438');
 circle(-5,-4,3,'#f0fcff');circle(-5,5,3,'#a4ffca');ctx.restore();
}
function drawBullet(b){ctx.save();ctx.shadowBlur=13;ctx.shadowColor=b.color;circle(b.x,b.y,b.r+1,b.color);circle(b.x,b.y,b.r*.42,'#ffffff');ctx.restore()}
function drawMiniMap(){
 if(!world)return;
 // Only explored rooms and neighbors are visible (Isaac-style fog of war).
 const known=revealedRoomKeys(world.map,world.room);
 const rooms=[...world.map.values()].filter(r=>known.has(roomKey(r.x,r.y)));
 const {step,size,originX,originY}=minimapLayout(rooms,161,138);
 const cx=857,cy=102;
 const center=r=>[cx+originX+r.x*step,cy+originY+r.y*step];
 ctx.save();
 // No opaque panel: arena remains fully visible behind the map.
 ctx.shadowColor='#020912';ctx.shadowBlur=6;
 ctx.lineWidth=3;
 for(const r of rooms){
  const [x,y]=center(r);
  for(const [dx,dy] of [[1,0],[0,1]]){
   const next=roomKey(r.x+dx,r.y+dy);
   if(!known.has(next)||!world.map.has(next))continue;
   const [tx,ty]=center(world.map.get(next));
   ctx.beginPath();ctx.moveTo(x,y);ctx.lineTo(tx,ty);
   ctx.strokeStyle='#04121bd9';ctx.lineWidth=5;ctx.stroke();
   ctx.strokeStyle='#8eaabbbb';ctx.lineWidth=2.5;ctx.stroke();
  }
 }
 ctx.shadowBlur=2;
 for(const r of rooms){
  const [cX,cY]=center(r),x=cX-size/2,y=cY-size/2;
  const current=r===world.room,visited=r.visited,boss=r.type==='boss';
  const fill=current?'#ccf98ee8':visited?(boss?'#923a53c4':r.type==='treasure'?'#ad844fba':r.type==='recovery'?'#2c816fbc':'#2e6179b8'):'#12273748';
  const border=current?'#f3ffdc':visited?'#a8cfdf':'#7d9bae9e';
  ctx.fillStyle=fill;ctx.strokeStyle=border;ctx.lineWidth=current?2.5:1.4;
  ctx.beginPath();ctx.roundRect(x,y,size,size,2);ctx.fill();ctx.stroke();
  // Special-room icons appear only after that room is discovered as adjacent.
  ctx.textAlign='center';ctx.textBaseline='middle';ctx.font=`900 ${Math.max(10,Math.floor(size*.70))}px monospace`;
  ctx.fillStyle=current?'#12282b':'#f6f9ff';
  if(current)ctx.fillText('●',cX,cY+.5);
  else if(boss)ctx.fillText('☠',cX,cY+.5);
  else if(r.type==='treasure')ctx.fillText('✦',cX,cY+.5);
  else if(r.type==='recovery')ctx.fillText('+',cX,cY+.5);
  else if(!visited){ctx.fillStyle='#c1d6eccc';ctx.fillText('?',cX,cY+.5)}
 }
 ctx.restore();
}
function drawGameHUD(){
 if(!game.p)return;const p=game.p;
 ctx.save();ctx.fillStyle='#071423e8';ctx.strokeStyle='#6b8ca1';ctx.lineWidth=1;
 rr(19,12,244,47,9);ctx.fill();ctx.stroke();
 ctx.font='900 13px monospace';ctx.textAlign='left';ctx.fillStyle='#ffadbb';ctx.fillText('♥  INTEGRITÀ',32,31);
 ctx.font='900 13px monospace';ctx.textAlign='right';ctx.fillStyle='#ecf9ff';ctx.fillText(p.hp+' / '+p.maxHp,250,31);
 rect(32,38,217,11,'#283544');rect(32,38,217*clamp(p.hp/p.maxHp,0,1),11,p.hp<=2?'#f44365':'#ff6581');
 ctx.restore();
}
// Barra del boss ancorata allo schermo: visibile anche durante movimento,
// rotazioni, shake e modalità schermo intero. Disegnata nell'HUD (non nel mondo).
function drawBossHUD(){
 if(!world || !game.p || game.ended || world.room.type!=='boss')return;
 const boss=game.enemies.find(e=>e.type==='boss'&&!e.dead);
 if(!boss)return;
 const fraction=clamp(boss.hp/boss.max,0,1),isHydra=boss.variant==='hydra';
 const color=isHydra?'#ffae72':'#f18bd7',name=BOSS_NAMES[boss.variant]||'BOSS';
 const x=298,y=12,w=364,h=65;
 ctx.save();
 ctx.shadowBlur=18;ctx.shadowColor='#000a';
 ctx.fillStyle='#080e1bef';ctx.strokeStyle=isHydra?'#af654a':'#9e5285';ctx.lineWidth=2;
 rr(x,y,w,h,9);ctx.fill();ctx.stroke();ctx.shadowBlur=0;
 ctx.fillStyle='#fff4f7';ctx.font='900 15px monospace';ctx.textAlign='left';
 ctx.fillText('☠ '+name,x+16,y+24);
 ctx.fillStyle='#e7d5df';ctx.font='800 12px monospace';ctx.textAlign='right';
 ctx.fillText(Math.ceil(Math.max(0,boss.hp))+' / '+boss.max,x+w-16,y+24);
 rect(x+16,y+35,w-32,18,'#321f35');
 rect(x+16,y+35,(w-32)*fraction,18,color);
 ctx.strokeStyle='#f5e2ec99';ctx.lineWidth=1;ctx.strokeRect(x+16.5,y+35.5,w-33,17);
 if(fraction<=.5){ctx.fillStyle='#ffdfb3';ctx.textAlign='center';ctx.font='900 10px monospace';ctx.fillText('FASE 2',x+w/2,y+48)}
 ctx.restore();
}
function render(){
 const t=performance.now()/1000;drawBackground();
 if(!game.p||!world){
  ctx.save();ctx.translate(W/2,H/2);ctx.rotate(Math.PI/4);ctx.strokeStyle='#3c6672';ctx.lineWidth=5;ctx.strokeRect(-135,-135,270,270);ctx.strokeStyle='#a7f176';ctx.lineWidth=3;ctx.strokeRect(-57,-57,114,114);ctx.restore();
  ctx.fillStyle='#d5f6a8';ctx.font='900 23px monospace';ctx.textAlign='center';ctx.fillText('SYSTEM STANDBY',W/2,H/2+8);
 }else{
  ctx.save();if(game.shake)ctx.translate(rand(-game.shake,game.shake),rand(-game.shake,game.shake));
  drawArena();for(const item of game.pickups)drawPickup(item,t);
  for(const e of game.enemies)drawEnemy(e,t);
  for(const b of game.bullets)drawBullet(b);for(const b of game.hostile)drawBullet(b);
  drawPlayer(game.p,t);
  for(const p of game.particles){ctx.globalAlpha=clamp(p.t/p.life,0,1);circle(p.x,p.y,p.r,p.color)}ctx.globalAlpha=1;
  for(const f of game.text){ctx.globalAlpha=Math.min(1,f.t*2);ctx.fillStyle=f.color;ctx.font='900 15px monospace';ctx.textAlign='center';ctx.fillText(f.value,f.x,f.y)}ctx.globalAlpha=1;
  ctx.restore();
  if(game.flash>0){ctx.globalAlpha=game.flash*.45;rect(0,0,W,H,'#fd405e');ctx.globalAlpha=1}
  if(state==='paused'){rect(0,0,W,H,'#03081396');ctx.textAlign='center';ctx.fillStyle='#def8ed';ctx.font='900 34px monospace';ctx.fillText('PAUSA',W/2,H/2)}
 }
 // Subtle vignette and scan lines
 const vg=ctx.createRadialGradient(W/2,H/2,220,W/2,H/2,600);vg.addColorStop(0,'#00000000');vg.addColorStop(1,'#02060cc4');rect(0,0,W,H,vg);
 ctx.save();ctx.globalAlpha=.08;for(let y=0;y<H;y+=4)rect(0,y,W,1,'#060b19');ctx.restore();
 drawGameHUD();
 drawBossHUD();
 drawMiniMap();
}
function frame(now){const dt=Math.min(.033,(now-lastFrame)/1000||.016);lastFrame=now;update(dt);updateMusicFade(now);render();requestAnimationFrame(frame)}
// Il menu usa P: ESC resta riservato al browser per uscire dal fullscreen.
function openPauseMenu(){
 if(!['playing','choose'].includes(state))return;
 pausedFrom=state;state='paused';keys.clear();pointer.down=false;
 els.pause.classList.remove('hidden');
 const p=game.p;
 $('#pauseNickname').textContent=game.nick||'—';
 $('#pauseScore').textContent=score().toLocaleString('it-IT');
 $('#pauseHealth').textContent=p.hp+' / '+p.maxHp;
 $('#pauseRooms').textContent=p.roomsCleared+' / '+world.rooms;
 showPanel('pause');$('#resumeBtn').focus();
}
function resumeGame(){
 if(state!=='paused'||abandoning)return;
 state=pausedFrom;keys.clear();pointer.down=false;els.pause.classList.add('hidden');
 if(state==='choose')showPanel('items');else{hidePanel();canvas.focus()}
}
function openQuitConfirmation(){
 if(state!=='paused'||abandoning)return;
 $('#quitStatus').textContent='';showPanel('quitConfirm');$('#keepPlayingBtn').focus();
}
async function abandonGame(){
 if(state!=='paused'||abandoning)return;
 abandoning=true;state='abandon';game.ended=true;keys.clear();pointer.down=false;
 const id=runId,nick=game.nick;runId=null; // nessuna chiamata a /api/finish da qui in avanti
 const btn=$('#confirmQuitBtn');btn.disabled=true;btn.textContent='CHIUSURA PARTITA...';
 $('#quitStatus').textContent='Annullamento della sessione in corso...';
 try{
  if(id)await api('abandon',{method:'POST',body:JSON.stringify({run_id:id})});
 }catch(err){
  // Una run non conclusa non entra mai in classifica, neppure se la rete non risponde.
  console.warn('Impossibile eliminare subito la sessione incompleta:',err);
 }finally{
  game={};world=null;state='menu';selectMusic('menu');abandoning=false;
  btn.disabled=false;btn.textContent='ABBANDONA SENZA PUNTI';
  els.pause.classList.add('hidden');els.nick.value=nick;showPanel('menu');
  els.nick.focus();toast('PARTITA ABBANDONATA — NESSUN PUNTEGGIO REGISTRATO');
 }
}
function togglePause(){
 if(state==='playing'||state==='choose')openPauseMenu();
 else if(state==='paused'&&currentPanel==='pause')resumeGame();
 else if(state==='paused'&&currentPanel==='board')showPanel('pause');
}
function mapPointer(e){const box=canvas.getBoundingClientRect();pointer.x=(e.clientX-box.left)*W/box.width;pointer.y=(e.clientY-box.top)*H/box.height;pointer.inside=true}
window.addEventListener('keydown',e=>{
 if(['ArrowUp','ArrowDown','ArrowLeft','ArrowRight','Space'].includes(e.code)&&['playing','paused','choose'].includes(state))e.preventDefault();
 if(e.code==='KeyP'&&!e.repeat&&!e.ctrlKey&&!e.altKey&&!e.metaKey){
  if(['playing','paused','choose'].includes(state)){e.preventDefault();togglePause();return}
 }
 if(state==='playing'&&['KeyW','KeyA','KeyS','KeyD','Space','ArrowUp','ArrowDown','ArrowLeft','ArrowRight'].includes(e.code)){keys.add(e.code)}
});
window.addEventListener('keyup',e=>keys.delete(e.code));
window.addEventListener('blur',()=>{keys.clear();pointer.down=false;if(state==='playing')openPauseMenu()});
// Chiusura della scheda: invio best-effort dell'annullamento, senza pubblicare punti.
window.addEventListener('pagehide',()=>{
 if(runId&&['playing','paused','choose','abandon'].includes(state)){
  try{navigator.sendBeacon('/api/abandon',new Blob([JSON.stringify({run_id:runId})],{type:'application/json'}));}catch(_){/* la run resta incompleta e quindi esclusa dalla classifica */}
 }
});
canvas.addEventListener('pointermove',mapPointer);canvas.addEventListener('pointerdown',e=>{mapPointer(e);pointer.down=true;canvas.focus()});
window.addEventListener('pointerup',()=>pointer.down=false);canvas.addEventListener('pointerleave',()=>{pointer.inside=false;pointer.down=false});
$('#startBtn').addEventListener('click',startGame);
els.pauseButton.addEventListener('click',togglePause);
$('#resumeBtn').addEventListener('click',resumeGame);
$('#quitBtn').addEventListener('click',openQuitConfirmation);
$('#keepPlayingBtn').addEventListener('click',()=>{if(state==='paused'){showPanel('pause');$('#resumeBtn').focus()}});
$('#confirmQuitBtn').addEventListener('click',abandonGame);
$('#nickname').addEventListener('keydown',e=>{if(e.key==='Enter')startGame()});
$('#retryBtn').addEventListener('click',()=>{state='menu';showPanel('menu');els.nick.value=game.nick;els.nick.focus()});
$('#showBoardBtn').addEventListener('click',()=>{previousPanel='menu';showPanel('board')});
$('#lowerBoardBtn').addEventListener('click',()=>{
 if(state==='playing'||state==='choose')openPauseMenu();
 previousPanel=state==='paused'?'pause':state==='ended'?'end':'menu';
 showPanel('board');
});
$('#endBoardBtn').addEventListener('click',()=>{previousPanel='end';showPanel('board')});
$('#boardBackBtn').addEventListener('click',()=>{showPanel(previousPanel||'menu');if(previousPanel==='pause')$('#resumeBtn').focus()});
$('#refreshBtn').addEventListener('click',refreshBoard);
for(const id of ['audioBtn','hudAudioBtn','pauseMusicBtn'])$('#'+id).addEventListener('click',()=>setAudioEnabled(!audioEnabled));
$('#musicVolume').addEventListener('input',event=>{
 musicVolume=clamp(Number(event.target.value)/100,0,1);
 try{localStorage.setItem('overclock_music_volume',String(musicVolume))}catch(_){}
 if(audioEnabled)selectMusic(activeMusicScene());
 refreshAudioControls();
});
document.addEventListener('visibilitychange',()=>{
 if(document.hidden){for(const p of musicPlayers)p.pause()}
 else if(audioEnabled&&musicTrack){musicPlayers[musicIndex].play().catch(()=>{})}
});
refreshAudioControls();
const machine=document.querySelector('.machine'),gameFrame=document.querySelector('.game-frame');
function fitGameCanvas(){
 if(document.fullscreenElement===machine){
  const scale=Math.min(gameFrame.clientWidth/W,gameFrame.clientHeight/H);
  if(scale>0){canvas.style.width=Math.floor(W*scale)+'px';canvas.style.height=Math.floor(H*scale)+'px'}
 }else{canvas.style.width='';canvas.style.height=''}
}
$('#fullBtn').addEventListener('click',()=>{if(document.fullscreenElement)document.exitFullscreen().catch(()=>{});else machine.requestFullscreen?.()?.catch?.(()=>toast('Schermo intero non disponibile'))});
document.addEventListener('fullscreenchange',()=>{requestAnimationFrame(fitGameCanvas);$('#fullBtn').textContent=document.fullscreenElement?'⛶':'⛶'});
window.addEventListener('resize',fitGameCanvas);
// Hide stray default context menu over the canvas.
canvas.addEventListener('contextmenu',e=>e.preventDefault());
checkOnline();setInterval(()=>{if(currentPanel==='board')refreshBoard()},30000);
requestAnimationFrame(frame);
