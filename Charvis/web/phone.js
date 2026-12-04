import {$,S,el,btn,api,request,perform,notice,nonce,uid,time,initials,preferences,applyPrefs,dismiss,modal} from "./core.js";
import {startCall,signal,hangup,receiveHere} from "./calls.js";
let seq=0,socket=null,retry,heartbeat,refreshing=false,again=false,sessionEpoch=0,threadEpoch=0,stopTimer,lastStart=0,writing="",draftKey="",lastRows="";
const drafts=new Map(),typists=new Map();
const fragment=new URLSearchParams(location.hash.slice(1));history.replaceState(null,"",location.pathname);
applyPrefs();$("#dismiss").onclick=dismiss;
function viewport(){document.documentElement.style.setProperty("--view-height",(visualViewport?.height||innerHeight)+"px");}
if(window.visualViewport){visualViewport.addEventListener("resize",viewport);viewport();}
function paired(on){$("#pairing").hidden=on;$("#shell").hidden=!on;$(".skip").href=on?"#title":"#code";}
S.expired=()=>{sessionEpoch++;stop();if(socket){socket.onclose=null;socket.close();socket=null;}clearInterval(heartbeat);clearTimeout(retry);
  S.state=null;S.chat="";drafts.clear();typists.clear();$("#call").hidden=true;paired(false);$("#code").focus();};
function cinfo(){return S.state?.chats.find(c=>c.id===S.chat);}
function allowed(c){return c.kind!=="direct"||c.members.some(m=>m.id!==uid()&&S.state.relations.some(r=>r.other===m.id&&r.state==="accepted"));}
function typingEvent(cid,active){
  if(!cid)return;const type=active?"typing_start":"typing_stop";
  if(socket?.readyState===WebSocket.OPEN)socket.send(JSON.stringify({type,conversationId:cid}));
  else perform(()=>api("typing",{conversationId:cid,active}));
}
function stop(){clearTimeout(stopTimer);if(writing)typingEvent(writing,false);writing="";lastStart=0;}
function caption(){const c=cinfo();if(!c)return;const tm=Date.now(),names=new Set();
  for(const [k,v] of typists){if(v.until<tm){typists.delete(k);continue;}if(v.cid===c.id)names.add(c.members.find(m=>m.id===v.user)?.name||"Contatto");}
  const text=names.size?[...names].join(", ")+(names.size===1?" sta scrivendo…":" stanno scrivendo…"):c.kind==="direct"?(c.members.some(m=>m.id!==uid()&&m.online)?"Online":"Offline"):c.kind==="self"?"Messaggi personali":c.members.length+" membri";
  if($("#sub").textContent!==text)$("#sub").textContent=text;
}
function newChat(){const friends=S.state.relations.filter(r=>r.state==="accepted"),list=el("div",{class:"stack"});
  for(const person of friends)list.append(btn(person.name,async()=>{const c=await api("phone_direct",{user:person.other});S.state=await api("phone_state");dismiss();await open(c.id);}));
  if(!friends.length)list.append(el("p",{},"Gli amici accettati sul computer appariranno qui."));modal("Scrivi a un amico",list);}
function drawList(){const list=$("#list");list.replaceChildren(...S.state.chats.map(c=>{
  const b=btn("",()=>open(c.id));b.append(el("span",{class:"avatar","aria-hidden":"true"},initials(c.name)),el("span",{class:"snippet"},el("strong",{},c.name),el("small",{},c.last||"Apri conversazione")));return b;}));
  if(!list.childElementCount)list.append(el("p",{class:"empty"},"Le conversazioni create sul PC appariranno qui."));
}
async function open(id=""){
  stop();threadEpoch++;lastRows="";S.chat=id;$("#messages").replaceChildren();const c=cinfo(),t=$("#tools");t.replaceChildren();$("#chat").hidden=!c;$("#list").hidden=!!c;$("#back").hidden=!c;
  if(!c){$("#title").textContent="Messaggi";$("#sub").textContent=S.state.me.name;t.append(btn("Scrivi",newChat),btn("Aspetto",preferences),btn("Esci",async()=>{await hangup();await api("logout");S.expired();}));drawList();}
  else{$("#title").textContent=c.name;caption();if(allowed(c)&&c.kind!=="self")t.append(btn("Audio",()=>startCall(c,"audio")),btn("Video",()=>startCall(c,"video")));
    $("#composer").hidden=!allowed(c)||c.kind==="channel"&&c.role==="member";$("#message").value=drafts.get(id)||"";draftKey=nonce();await thread();}
  $("#title").focus({preventScroll:true});
}
$("#back").onclick=()=>perform(()=>open());
$("#message").addEventListener("input",()=>{const t=$("#message");drafts.set(S.chat,t.value);draftKey=nonce();t.style.height="auto";t.style.height=Math.min(t.scrollHeight,92)+"px";
  if(!t.value.trim()){stop();return;}if(writing!==S.chat)stop();const now=Date.now();if(!writing||now-lastStart>1400){writing=S.chat;lastStart=now;typingEvent(writing,true);}clearTimeout(stopTimer);stopTimer=setTimeout(stop,1700);});
$("#message").addEventListener("blur",stop);
$("#message").addEventListener("keydown",e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.isComposing){e.preventDefault();$("#composer").requestSubmit();}});
$("#composer").onsubmit=e=>{e.preventDefault();const t=$("#message"),send=$("#composer button"),value=t.value.trim(),cid=S.chat,key=draftKey;if(!value||send.disabled)return;
  send.disabled=true;stop();perform(async()=>{await api("say",{conversationId:cid,kind:"text",data:{text:value},nonce:key});if(S.chat===cid&&t.value.trim()===value){drafts.delete(cid);t.value="";t.style.height="auto";draftKey=nonce();}if(S.chat===cid)await thread();}).finally(()=>{send.disabled=false;});};
async function thread(){const c=cinfo(),version=++threadEpoch;if(!c)return;const r=await api("thread",{conversationId:c.id});if(version!==threadEpoch||c.id!==S.chat)return;
  const signature=JSON.stringify(r.items);if(signature===lastRows)return;lastRows=signature;const box=$("#messages"),end=box.scrollHeight-box.scrollTop-box.clientHeight<80,old=box.scrollTop;
  const elements=r.items.map(m=>{const d=m.data,mine=m.sender===uid(),n=el("article",{class:"bubble"+(mine?" mine":"")});if(!mine&&c.kind!=="direct")n.append(el("small",{},m.name));
    n.append(el("span",{},d.text||d.name||"Allegato"));if(m.kind==="file"&&!d.deleted){const link="/file/"+c.id+"/"+m.id,mime=d.mime||"";
      if(mime.startsWith("image/"))n.append(el("img",{src:link,alt:d.name||"Immagine",loading:"lazy"}));
      else if(mime.startsWith("audio/")||/\.wav$/i.test(d.name||""))n.append(el("audio",{src:link,controls:true,preload:"none","aria-label":"Messaggio vocale"}));
      else if(mime.startsWith("video/"))n.append(el("video",{src:link,controls:true,playsinline:true,preload:"metadata","aria-label":d.name||"Video"}));}
    n.append(el("time",{},time(m.created)));return n;});
  box.replaceChildren(...elements);if(!elements.length)box.append(el("p",{class:"empty"},"Scrivi il primo messaggio."));if(end)box.scrollTop=box.scrollHeight;else box.scrollTop=old;
}
async function poll(){if(!S.state)return;if(refreshing){again=true;return;}refreshing=true;const epoch=sessionEpoch;
  try{const r=await api("events",{since:seq});if(epoch!==sessionEpoch)return;seq=r.seq;let dirty=!!r.reset;
    for(const e of r.events){if(e.type==="signal")signal(e.data);if(e.type==="callError")notice(e.data.text);if(e.type==="chat")dirty=true;
      if(e.type==="typing_start"||e.type==="typing_stop"){const d=e.data,k=[d.conversationId,d.userId,d.deviceId].join(":");if(e.type==="typing_start")typists.set(k,{cid:d.conversationId,user:d.userId,until:Date.now()+4800});else typists.delete(k);}}
    if(dirty){const state=await api("phone_state");if(epoch!==sessionEpoch)return;S.state=state;if(cinfo())await thread();else if(S.chat)await open();else drawList();}caption();
  }finally{refreshing=false;if(again){again=false;perform(poll);}}
}
async function connect(){const epoch=sessionEpoch;if(!S.state)return;
  try{const w=await api("socket");if(epoch!==sessionEpoch)return;socket=new WebSocket("wss://"+location.hostname+":"+w.port+"/events/"+w.ticket);socket.onmessage=()=>perform(poll);
    socket.onclose=()=>{if(epoch===sessionEpoch&&S.state)retry=setTimeout(connect,1800);};}catch{if(epoch===sessionEpoch&&S.state)retry=setTimeout(connect,2500);}
}
async function boot(){S.state=await api("phone_state");sessionEpoch++;seq=0;paired(true);await open();await perform(receiveHere);connect();clearInterval(heartbeat);heartbeat=setInterval(()=>{caption();perform(poll);},2000);}
$("#pair-form").onsubmit=e=>{e.preventDefault();perform(async()=>{await request("/pair",{method:"POST",headers:{"X-Charvis":"1","Content-Type":"application/json"},body:JSON.stringify({code:$("#code").value.trim()})});$("#code").value="";await boot();});};
if(fragment.has("pair")){$("#code").value=fragment.get("pair");$("#pair-form").requestSubmit();}else boot().catch(()=>{paired(false);$("#code").focus();});
window.addEventListener("pagehide",stop);

let edge=null;$("#chat").addEventListener("touchstart",e=>{const t=e.touches[0];edge=t.clientX<32?[t.clientX,t.clientY]:null;},{passive:true});
$("#chat").addEventListener("touchend",e=>{const t=e.changedTouches[0];if(edge&&t.clientX-edge[0]>90&&Math.abs(t.clientY-edge[1])<45)perform(()=>open());edge=null;},{passive:true});
