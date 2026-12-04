import {$, S, el, btn, row, stack, head, empty, panel, api, uid, who, notice, nonce, time, perform} from "./core.js";
let active=null, owned=false, chain=Promise.resolve(), ctx=null, soundEnabled=true;
const effects={chime:"Campanello", orbit:"Orbita", echo:"Eco"}, sounds=new Map();
async function unlockAudio(){
  try{
    ctx??=new AudioContext();
    if (ctx.state==="suspended")await ctx.resume();
  } catch{}
}
async function effect(key){
  if (!soundEnabled||!effects[key]||!ctx)return;
  let b=sounds.get(key);
  if (!b){
    const r=await fetch("/sound/"+key+".wav");
    b=await ctx.decodeAudioData(await r.arrayBuffer());
    sounds.set(key, b);
  }const s=ctx.createBufferSource();
  s.buffer=b;
  s.connect(ctx.destination);
  s.start();
}
async function claim(){
  await api("callClaim");
  owned=true;
  await unlockAudio();
}
export async function receiveHere(){await api("callClaim");owned=true;}
const send=(to, action, content={})=>api("signal", {to, action, content, conversationId:active.cid, callId:active.id});
function newCall(id, cid, mode){
  return {id, cid, mode, peers:new Map(), pending:new Set(), local:null, accepted:false, effectAt:new Map(), timer:null};
}
async function acquire(){
  if (!navigator.mediaDevices?.getUserMedia)throw Error("Microfono e camera richiedono una connessione HTTPS attendibile");
  const current=active;
  const local=await navigator.mediaDevices.getUserMedia({audio:true,video:false});
  if(current.mode==="video"){
    try{const cam=await navigator.mediaDevices.getUserMedia({video:true,audio:false});const track=cam.getVideoTracks()[0];if(track)local.addTrack(track);}
    catch{notice("Webcam non disponibile. Il microfono è attivo.");}
  }
  if (active!==current){
    local.getTracks().forEach(t=>t.stop());
    throw Error("Chiamata già terminata");
  }current.local=local;
}
function stopLocal(){
  if (!active)return;
  clearTimeout(active.timer);
  for (const p of active.peers.values())p.pc.close();
  active.screen?.stop();
  active.local?.getTracks().forEach(t=>t.stop());
  active=null;
  $("#call").hidden=true;
  $("#call").replaceChildren();
}
export async function hangup(action="END"){
  if (!active)return;
  const ids=new Set([...active.peers.keys(), ...active.pending]);
  await Promise.allSettled([...ids].map(id=>send(id, action)));
  stopLocal();
}
function peer(id){
  let p=active.peers.get(id);
  if (p)return p;
  const current=active, pc=new RTCPeerConnection({iceServers:S.state.ice||[]});
  p={pc, ice:[], stream:null, connection:"new"};
  active.peers.set(id, p);
  for(const track of active.local.getAudioTracks())pc.addTrack(track,active.local);

  pc.onicecandidate=e=>{
    if (e.candidate&&active===current)perform(()=>send(id, "ICE", {sdp:e.candidate.candidate, mid:e.candidate.sdpMid||"0", index:e.candidate.sdpMLineIndex||0}));
  };
  pc.ontrack=e=>{
    p.stream??=new MediaStream();
    if(!p.stream.getTracks().includes(e.track))p.stream.addTrack(e.track);
    e.track.onunmute=()=>{if(current===active)draw();};
    draw();
  };
  pc.onconnectionstatechange=()=>{
    if (active!==current)return;
    p.connection=pc.connectionState;
    if (p.connection==="connected")clearTimeout(current.timer);
    draw();
  };
  return p;
}
async function offer(id){
  const p=peer(id);
  if(!p.sender)p.sender=p.pc.addTransceiver(active.screen||active.local.getVideoTracks()[0]||"video",{direction:"sendrecv",streams:[active.local]}).sender;
  await p.pc.setLocalDescription(await p.pc.createOffer());
  await send(id, "OFFER", {sdp:p.pc.localDescription.sdp});
}
async function remote(p, type, sdp){
  await p.pc.setRemoteDescription({type, sdp});
  if(type==="offer"){
    const video=p.pc.getTransceivers().find(t=>t.mid!==null&&t.receiver.track.kind==="video");
    if(video){video.direction="sendrecv";p.sender=video.sender;p.sender.setStreams?.(active.local);
      await p.sender.replaceTrack(active.screen||active.local.getVideoTracks()[0]||null);}
  }
  while (p.ice.length)await p.pc.addIceCandidate(p.ice.shift());
}
function startTimer(){
  const c=active;
  if (!c)return;
  c.timer=setTimeout(()=>{
    if (c===active&&![...c.peers.values()].some(p=>p.connection==="connected"))perform(()=>hangup().then(()=>notice("Chiamata senza risposta")));
  }, 45000);
}
export async function startCall(c, mode){
  if (active)throw Error("Hai già una chiamata in corso");
  await claim();
  const users=c.members.filter(m=>m.id!==uid()&&m.online);
  if (!users.length)throw Error("Nessun altro membro è online");
  if (users.length>(mode==="video"?3:7))throw Error("Limite di partecipanti superato");
  active=newCall(nonce(), c.id, mode);
  try{
    await acquire();
    active.accepted=true;
    for (const u of users){
      await send(u.id, "INVITE", {mode});
      active.pending.add(u.id);
    }startTimer();
    draw();
  } catch (e){
    await hangup();
    throw e;
  }
}
async function receive(e){
  if (!owned)return;
  const {callId, conversationId, from, action, content}=e;
  if (action==="INVITE"){
    if (active&&active.id!==callId)return;
    if (!active){
      active=newCall(callId, conversationId, content.mode);
      active.pending.add(from);
      startTimer();
      draw();
      return;
    }
    active.pending.add(from);
    if (active.accepted){
      peer(from);
      await send(from, "ACCEPT");
    }return;
  }
  if (!active||active.id!==callId)return;
  switch (action){
  case "ACCEPT":active.pending.delete(from);
  await offer(from);
  {
    const users=[...active.peers.keys(), uid()];
    for (const u of active.peers.keys())await send(u, "PEERS", {users});
  }break;
  case "PEERS":for (const u of content.users||[]){
    const c=S.state.chats.find(c=>c.id===active.cid);
    if (u!==uid()&&uid()<u&&!active.peers.has(u)&&!active.pending.has(u)&&c?.members.some(m=>m.id===u)){
      active.pending.add(u);
      await send(u, "INVITE", {mode:active.mode});
    }
  }break;
  case "OFFER":{
    const p=peer(from);
    await remote(p, "offer", content.sdp);
    await p.pc.setLocalDescription(await p.pc.createAnswer());
    await send(from, "ANSWER", {sdp:p.pc.localDescription.sdp});
    break;
  }
  case "ANSWER":await remote(peer(from), "answer", content.sdp);
  break;
  case "ICE":{
    const p=peer(from), ice={candidate:content.sdp, sdpMid:content.mid, sdpMLineIndex:content.index};
    if (p.pc.remoteDescription)await p.pc.addIceCandidate(ice);
    else p.ice.push(ice);
    break;
  }
  case "SOUND":{
    const p=active.peers.get(from), key=content.effect;
    if (!p||p.connection!=="connected"||!effects[key]||Date.now()-(active.effectAt.get(from)||0)<750)return;
    active.effectAt.set(from, Date.now());
    notice(who(from)+" · "+effects[key]);
    await effect(key);
    break;
  }
  case "BUSY":case "REJECT":case "END":active.pending.delete(from);
  active.peers.get(from)?.pc.close();
  active.peers.delete(from);
  if (!active.peers.size&&!active.pending.size){
    stopLocal();
    notice(action==="BUSY"?"Contatto occupato":action==="REJECT"?"Chiamata rifiutata":"Chiamata terminata");
  } else draw();
  break;
  }
}
export function signal(e){
  chain=chain.then(()=>receive(e)).catch (async err=>{
    notice(err.message);
    await hangup();
  });
}
async function replaceVideo(c,track){
  const changed=[];
  try{for(const p of c.peers.values()){if(!p.sender)continue;const old=p.sender.track;await p.sender.replaceTrack(track);changed.push([p,old]);}}
  catch(err){await Promise.allSettled(changed.map(([p,old])=>p.sender.replaceTrack(old)));throw err;}
}
async function camera(c){
  if(c.switching)return;c.switching=true;
  try{const old=c.local.getVideoTracks()[0];
    if(old){if(!c.screen)await replaceVideo(c,null);c.local.removeTrack(old);old.stop();}
    else{const cap=await navigator.mediaDevices.getUserMedia({video:true,audio:false}),t=cap.getVideoTracks()[0];
      try{if(c!==active){t.stop();return;}if(!c.screen)await replaceVideo(c,t);c.local.addTrack(t);}catch(e){t.stop();throw e;}}
  }finally{c.switching=false;draw();}
}
async function stopScreen(c){
  if(!c.screen)return;
  const old=c.screen;await replaceVideo(c,c.local.getVideoTracks()[0]||null);c.screen=null;old.onended=null;old.stop();draw();
}
async function screen(c){
  if(c.switching)return;c.switching=true;
  try{if(c.screen){await stopScreen(c);return;}
    const stream=await navigator.mediaDevices.getDisplayMedia({video:true,audio:false}),t=stream.getVideoTracks()[0];
    if(c!==active){t.stop();return;}
    try{await replaceVideo(c,t);}catch(e){t.stop();throw e;}
    c.screen=t;t.onended=()=>{if(active===c)perform(()=>stopScreen(c));};
  }finally{c.switching=false;draw();}
}
function draw(){
  if (!active)return;
  const root=$("#call"), call=active;
  root.hidden=false;
  if (!call.accepted){
    const id=[...call.pending][0];
    root.replaceChildren(stack(el("h2", {}, "Chiamata in arrivo"), el("p", {}, who(id)+" · "+(call.mode==="video"?"Video":"Audio")), row(btn("Rispondi", async()=>{
      try{
        await unlockAudio();
        await acquire();
        call.accepted=true;
        peer(id);
        await send(id, "ACCEPT");
        call.pending.delete(id);
        draw();
      } catch (e){
        await hangup("REJECT");
        throw e;
      }
    }, "primary"), btn("Rifiuta", ()=>hangup("REJECT")))));
    return;
  }
  const vids=row(), connected=[...call.peers.values()].some(p=>p.connection==="connected");
  for (const [id, p] of call.peers){
    if (!p.stream)continue;
    const media=el("video", {autoplay:true, playsinline:true, "aria-label":"Flusso di "+who(id)});
    media.srcObject=p.stream;
    vids.append(media);
  }
  const toggles=row(),mic=call.local?.getAudioTracks()[0];
  if(mic)toggles.append(btn(mic.enabled?"Silenzia microfono":"Attiva microfono",()=>{mic.enabled=!mic.enabled;draw();}));
  toggles.append(btn(call.local?.getVideoTracks().length?"Spegni videocamera":"Attiva videocamera",()=>camera(call)));
  if(navigator.mediaDevices?.getDisplayMedia)toggles.append(btn(call.screen?"Interrompi condivisione":"Condividi schermo",()=>screen(call)));
  const fx=row();
  for (const [key, label] of Object.entries(effects)){
    const b=btn(label, async()=>{
      if (!active||Date.now()-(call.effectAt.get(uid())||0)<750)return;
      call.effectAt.set(uid(), Date.now());
      await effect(key);
      for (const [id, p] of call.peers)if (p.connection==="connected")await send(id, "SOUND", {effect:key});
      notice("Effetto · "+label);
    });
    b.disabled=!connected;
    fx.append(b);
  }
  root.replaceChildren(stack(el("h2", {}, connected?"Chiamata in corso":"Collegamento…"), vids, toggles, el("h3", {}, "Soundboard"), fx, row(btn(soundEnabled?"Silenzia effetti":"Attiva effetti", ()=>{
    soundEnabled=!soundEnabled;
    draw();
  }), btn("Termina", ()=>hangup(), "primary"))));
}
export async function callsPage(){
  head("Chiamate", "Registro");
  const button=btn(owned?"Ricevi sul PC":"Ricevi su questo browser", async()=>{
    if (owned){
      await hangup();
      await api("callRelease");
      owned=false;
    } else await claim();
    await callsPage();
  }, "primary");
  const rows=Object.values(S.state.history||{}).sort((a, b)=>b.time-a.time).map(h=>panel(el("h3", {}, h.name), el("p", {}, h.direction+" · "+h.status+" · "+time(h.time))));
  $("#view").replaceChildren(stack(panel(el("h2", {}, owned?"Il browser riceve le chiamate":"Il PC riceve le chiamate"), el("p", {}, "Per chiamare una persona, apri la conversazione e scegli Audio o Video."), button), ...(rows.length?rows:[empty("Nessuna chiamata", "Il registro apparirà qui dopo la prima chiamata.")])));
}
