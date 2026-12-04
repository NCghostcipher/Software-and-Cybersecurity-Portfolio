import {$, S, el, btn, row, stack, panel, field, check, empty, avatar, head, notice, perform, request, api, social, cmd, nonce, uid, who, modal, dismiss, form, submit, picker, go, time, preferences, applyPrefs} from "./core.js";
import {feed, profile, discover, club, clubLive, sharedPost, leaveFeed, compressPhoto} from "./views.js";
import {callsPage, startCall, signal, hangup} from "./calls.js";
const routes=[["chat", "◌", "Chat"], ["feed", "▤", "Feed"], ["people", "◎", "Persone"], ["status", "◉", "Stati"], ["calls", "↗", "Chiamate"], ["club", "◈", "Sala 18+"], ["profile", "◇", "Profilo"]];
const drafts=new Map();
let gen=0, lastSeq=0, socket=null, retry, heartbeat, chatBox=null, selectedMode=false, polling=false, again=false, refreshTimer;
const nav=$("#nav");
$("#dismiss").onclick=dismiss;
applyPrefs();
for (const [key, icon, title] of routes){
  const b=btn("", ()=>go(key));
  b.dataset.key=key;
  b.append(el("span", {class:"glyph", "aria-hidden":"true"}, icon), title);
  nav.append(b);
}
function paired(on){
  $("a.skip").setAttribute("href", on?"#main":"#code");
  $("#pairing").hidden=on;
  $("#shell").hidden=!on;
  $("#main").tabIndex=-1;
}
S.expired=()=>{
  if (!S.state)return;
  S.state=null;
  clearInterval(heartbeat);
  clearTimeout(retry);
  if (socket){
    socket.onclose=null;
    socket.close();
    socket=null;
  }$("#call").hidden=true;
  paired(false);
  if ($("#dialog").open)dismiss();
  $("#code").focus();
};
function account(){
  const p=S.state.me;
  $("#account").replaceChildren(avatar(p.name), el("span", {class:"who"}, p.name.split(" ")[0]), btn("Aspetto", preferences), btn("Esci", async()=>{
    await hangup();
    await api("logout");
    S.expired();
  }, "light"));
}
S.onNav=(route, id="")=>perform(async()=>{
  const version=++gen;
  leaveFeed();
  if (!routes.some(r=>r[0]===route))route="chat";
  if (route==="chat"&&S.chat!==id){
    S.selected.clear();
    selectedMode=false;
  }S.route=route;
  S.chat=route==="chat"?id:S.chat;
  S.person=route==="profile"?id:"";
  S.table=route==="club"?id:"";
  chatBox=null;
  for (const n of nav.children)if (n.dataset.key===route)n.setAttribute("aria-current", "page");
  else n.removeAttribute("aria-current");
  if ($("#dialog").open)dismiss();
  $("#actions").replaceChildren();
  $("#view").replaceChildren();
  S.state=await api("state");
  if (version!==gen)return;
  account();
  $("#view").replaceChildren();
  const f={feed, profile, people:discover, club, status:statuses, chat:chats, calls:callsPage}[route];
  await f();
  if (version===gen)$("#main").focus({preventScroll:true});
});
function chatRow(c){
  const b=btn("", ()=>go("chat", c.id), "panel person");
  const last=c.last||"Apri la conversazione";
  b.append(el("span", {class:"who"}, avatar(c.name), stack(el("strong", {}, c.name), el("small", {}, last.length>80?last.slice(0, 80)+"…":last))));
  return b;
}
function newChat(){
  const approved=S.state.relations.filter(r=>r.state==="accepted"), kind=el("select", {}, el("option", {value:"direct"}, "Privata"), el("option", {value:"group"}, "Gruppo")), name=el("input", {maxlength:80}), names=field("Nome del gruppo", name), f=form(field("Tipo", kind), names);
  names.hidden=true;
  kind.onchange=()=>{
    names.hidden=kind.value!=="group";
    name.required=!names.hidden;
  };
  const choices=[];
  for (const user of approved){
    const i=el("input", {type:"checkbox", value:user.other});
    choices.push(i);
    f.append(check(user.name, i));
  }
  modal("Nuova chat", submit(f, "Crea", async()=>{
    const members=choices.filter(i=>i.checked).map(i=>i.value);
    if (!members.length||kind.value==="direct"&&members.length!==1)throw Error("Seleziona i partecipanti richiesti");
    const c=await cmd("CONVERSATION_CREATE", {kind:kind.value, name:name.value, members});
    dismiss();
    go("chat", c.id);
  }));
}
async function chats(){
  const c=S.state.chats.find(c=>c.id===S.chat);
  if (!c){
    head("Conversazioni", "Messaggi", btn("＋ Nuova chat", newChat, "primary"));
    const search=el("input", {type:"search", placeholder:"Nome della chat"}), list=el("div", {class:"cards"});
    function show(){
      const q=search.value.toLocaleLowerCase();
      list.replaceChildren(...S.state.chats.filter(c=>c.name.toLocaleLowerCase().includes(q)).map(chatRow));
    }search.oninput=show;
    $("#view").replaceChildren(stack(field("Cerca nelle conversazioni", search), list));
    show();
    return;
  }
  head(c.name, c.kind==="direct"?"Chat privata":c.kind==="self"?"Appunti personali":"Conversazione", btn("← Tutte le chat", ()=>go("chat")));
  const approved=c.kind!=="direct"||c.members.some(m=>m.id!==uid()&&S.state.relations.some(r=>r.state==="accepted"&&r.other===m.id)), toolbar=row(), root=stack(toolbar);
  if (approved&&c.kind!=="self")toolbar.append(btn("Audio", ()=>startCall(c, "audio")), btn("Video", ()=>startCall(c, "video")));
  if (c.kind==="direct"&&approved){
    const eggButton=btn("Uovo e sfondi", ()=>egg(c.id));
    eggButton.id="egg-action";
    toolbar.append(eggButton);
  }
  toolbar.append(btn("Seleziona messaggi", async b=>{
    selectedMode=!selectedMode;
    S.selected.clear();
    b.setAttribute("aria-pressed", selectedMode);
    await updateThread();
  }));
  const forward=btn("Inoltra selezione", ()=>{
    const ids=[...S.selected], batch=nonce();
    if (!ids.length)throw Error("Seleziona almeno un messaggio");
    picker("Inoltra in una o più chat", async destinations=>{
      const r=await api("forward", {from:c.id, messages:ids, destinations, nonce:batch});
      S.selected.clear();
      selectedMode=false;
      await updateThread();
      notice(r.sent+" copie inviate");
    }, true);
  });
  forward.id="forward";
  forward.hidden=!selectedMode;
  toolbar.append(forward);
  chatBox=el("div", {class:"thread", tabindex:"0", role:"region", "aria-label":"Cronologia messaggi"});
  root.append(chatBox);
  if (approved&&(c.kind!=="channel"||c.role!=="member")){
    const input=el("textarea", {rows:2, maxlength:4000, required:true, placeholder:"Scrivi un messaggio…", "aria-label":"Testo del messaggio"});
    input.value=drafts.get(c.id)||"";
    input.oninput=()=>drafts.set(c.id, input.value);
    const f=form(input);
    f.className="compose";
    let key=nonce();
    input.addEventListener("input", ()=>key=nonce());
    submit(f, "Invia", async()=>{
      if (!input.value.trim())return;
      await api("say", {conversationId:c.id, kind:"text", data:{text:input.value}, nonce:key});
      input.value="";
      drafts.delete(c.id);
      key=nonce();
      await updateThread();
      input.focus();
    });
    input.addEventListener("keydown", e=>{
      if (e.key==="Enter"&&!e.shiftKey&&!e.isComposing&&!matchMedia("(pointer:coarse)").matches){
        e.preventDefault();
        f.requestSubmit();
      }
    });
    const attachment=el("input", {type:"file", "aria-label":"Allegato"});
    attachment.onchange=()=>perform(async()=>{
      const file=attachment.files[0];
      if (!file)return;
      await uploadChat(c.id, file);
      attachment.value="";
      await updateThread();
    });
    root.append(f, el("details", {}, el("summary", {}, "Allegati e altri messaggi"), stack(field("Invia un file", attachment), row(btn("Sondaggio", ()=>poll(c.id)), btn("Evento", ()=>eventForm(c.id)), btn("Vocale", ()=>voice(c.id)), btn("Foto parlante", ()=>voice(c.id, true))))));
  } else root.append(el("p", {class:"muted"}, "Puoi leggere questa conversazione."));
  $("#view").replaceChildren(root);
  await updateThread();
}
function mediaType(d){
  return String(d.mime||"").split(";")[0];
}
async function updateThread(){
  const box=chatBox, cid=S.chat;
  if (!box||S.route!=="chat")return;
  const result=await api("thread", {conversationId:cid});
  if (box!==chatBox||cid!==S.chat)return;
  const eggAction=$("#egg-action");
  if (eggAction){
    const st=result.streak;
    eggAction.textContent=st.status==="pending"&&st.inviter!==uid()?"Uovo e sfondi · invito ricevuto":st.status==="active"?"Uovo e sfondi · "+st.days+(st.days===1?" giorno":" giorni"):"Uovo e sfondi";
  }
  box.className="thread wall"+(result.streak.wallpaper||0);
  const stamp=JSON.stringify(result.items)+selectedMode;
  const f=$("#forward");
  if (f)f.hidden=!selectedMode;
  if (stamp===box.renderedStamp)return;
  const atEnd=box.scrollHeight-box.scrollTop-box.clientHeight<75, rows=[];
  for (const m of result.items){
    const d=m.data, entry=el("article", {class:"bubble"+(m.sender===uid()?" mine":"")});
    if (selectedMode){
      const select=el("input", {type:"checkbox", "aria-label":"Seleziona "+(d.text||"messaggio").slice(0, 45)});
      select.checked=S.selected.has(m.id);
      select.onchange=()=>select.checked?S.selected.add(m.id):S.selected.delete(m.id);
      entry.append(check("Seleziona", select));
    }
    entry.append(el("small", {}, m.name+" · "+time(m.created)+(d.forwarded?" · Inoltrato":"")), el("p", {}, d.text||""));
    if (d.postId)entry.append(btn("Apri pubblicazione", ()=>sharedPost(d.postId)));
    if (!d.deleted&&!d.unavailable&&m.kind==="file"){
      const url="/file/"+cid+"/"+m.id, mime=mediaType(d);
      if (["image/jpeg", "image/png", "image/gif"].includes(mime))entry.append(el("img", {src:url, alt:d.name||"Foto allegata", loading:"lazy"}));
      else if (mime.startsWith("audio/")||/\.wav$/i.test(d.name||""))entry.append(el("audio", {src:url, controls:true, preload:"none", "aria-label":"Ascolta "+d.name}));
      else if (mime.startsWith("video/"))entry.append(el("video", {src:url, controls:true, playsinline:true, preload:"metadata", "aria-label":d.name}));
      entry.append(el("a", {href:url, download:d.name||"allegato"}, "Scarica allegato"));
    }
    if (!d.deleted&&m.kind==="poll"){
      for (const [i, opt] of (d.options||[]).entries())entry.append(btn(opt+" · "+Object.values(m.votes).filter(v=>v===i).length, ()=>act("vote", {option:i})));
    }if (!d.deleted&&m.kind==="event"){
      entry.append(el("p", {}, (d.date||"")+" · "+(d.place||"")));
      for (const s of ["Partecipo", "Forse", "Non partecipo"])entry.append(btn(s, ()=>act("rsvp", {answer:s})));
    }
    async function act(kind, data){
      await api("act", {conversationId:cid, target:m.id, kind, data});
      await updateThread();
    }
    rows.push(entry);
  }
  box.replaceChildren(...(rows.length?rows:[empty("Ancora nessun messaggio", "Scrivi per iniziare la conversazione.")]));
  box.renderedStamp=stamp;
  if (atEnd)box.scrollTop=box.scrollHeight;
}
async function egg(cid){
  const {streak:s}=await api("thread", {conversationId:cid});
  const data=stack(el("span", {class:"egg", "aria-hidden":"true"}, "🥚"), el("p", {}, "Dopo l’accettazione, ogni giornata in cui scrivete entrambi vale un giorno. Il conteggio segue l’ora italiana."));
  const act=(title, action, extra={})=>btn(title, async()=>{
    await social("STREAK", {conversationId:cid, action, ...extra});
    await updateThread();
    await egg(cid);
  }, "primary");
  if (!s.status)data.append(act("Invia un uovo", "send"));
  else if (s.status==="pending"){
    data.append(el("p", {}, "Uovo in attesa di risposta"));
    if (s.inviter!==uid())data.append(row(act("Accetta uovo", "accept"), act("Rifiuta", "decline")));
  }
  else{
    data.append(el("h3", {}, s.days+(s.days===1?" giorno":" giorni")+" · record "+s.best));
    const group=row();
    for (const t of [0, 10, 50, 100, 200, 300]){
      const b=act(t?t+" giorni":"Sfondo base", "wall", {tier:t});
      b.disabled=t>s.best;
      b.setAttribute("aria-pressed", s.wallpaper===t);
      group.append(b);
    }data.append(group);
  }modal("La vostra streak", data);
}
async function uploadChat(cid, file){
  if (file.size>50*1024*1024)throw Error("Massimo 50 MiB");
  return request("/attach/"+cid, {method:"POST", headers:{"X-Charvis":"1", "X-Nonce":nonce(), "X-Name":encodeURIComponent(file.name), "Content-Type":file.type.split(";")[0]||"application/octet-stream"}, body:file});
}
function poll(cid){
  const q=el("input", {required:true, maxlength:240}), opts=el("textarea", {required:true, rows:4, placeholder:"Prima opzione\nSeconda opzione"}), f=form(field("Domanda", q), field("Un’opzione per riga", opts));
  const key=nonce();
  modal("Nuovo sondaggio", submit(f, "Invia sondaggio", async()=>{
    const options=opts.value.split("\n").map(o=>o.trim()).filter(Boolean);
    await api("say", {conversationId:cid, kind:"poll", data:{text:q.value, options}, nonce:key});
    dismiss();
    await updateThread();
  }));
}
function eventForm(cid){
  const title=el("input", {required:true}), date=el("input", {required:true, type:"datetime-local"}), place=el("input", {}), f=form(field("Titolo", title), field("Data e ora", date), field("Luogo", place));
  const key=nonce();
  modal("Nuovo evento", submit(f, "Invia evento", async()=>{
    await api("say", {conversationId:cid, kind:"event", data:{text:title.value, date:date.value, place:place.value}, nonce:key});
    dismiss();
    await updateThread();
  }));
}
function voice(cid, photo=false){
  if (!window.MediaRecorder||!navigator.mediaDevices)throw Error("Registrazione non supportata da questo browser");
  const data=stack(), d=$("#dialog"), file=el("input", {type:"file", accept:"image/*"}), canvas=el("canvas", {width:720, height:480, "aria-label":"Foto: indica un punto con il mouse, il tocco o le frecce", tabindex:0}), preview=el(photo?"video":"audio", {controls:true, playsinline:true});
  let image, x=.5, y=.5, rec, stream, combined, frame, chunks=[], blob, url, limit, starting=false, closed=false;
  const update=(nx, ny)=>{
    x=Math.max(0, Math.min(1, nx));
    y=Math.max(0, Math.min(1, ny));
  };
  function paint(){
    if (!image)return;
    const g=canvas.getContext("2d");
    g.drawImage(image, 0, 0, canvas.width, canvas.height);
    g.beginPath();
    g.arc(x*canvas.width, y*canvas.height, 14, 0, 2*Math.PI);
    g.strokeStyle="#0b2721";
    g.lineWidth=8;
    g.stroke();
    g.strokeStyle="#a0ffe0";
    g.lineWidth=4;
    g.stroke();
  }
  if (photo){
    data.append(field("Foto da commentare", file), canvas, el("small", {}, "Durante la registrazione tocca la foto, muovi il mouse o usa le frecce per indicare i dettagli."));
    file.onchange=()=>perform(async()=>{
      if (!file.files[0])return;
      image?.close();
      image=await createImageBitmap(file.files[0]);
      const z=Math.min(1, 800/Math.max(image.width, image.height));
      canvas.width=Math.max(2, Math.round(image.width*z/2)*2);
      canvas.height=Math.max(2, Math.round(image.height*z/2)*2);
      paint();
    });
    for (const action of ["pointermove", "pointerdown"])canvas.addEventListener(action, e=>{
      const r=canvas.getBoundingClientRect();
      update((e.clientX-r.left)/r.width, (e.clientY-r.top)/r.height);
      paint();
    });
    canvas.onkeydown=e=>{
      const moves={ArrowUp:[0, -.03], ArrowDown:[0, .03], ArrowLeft:[-.03, 0], ArrowRight:[.03, 0]};
      if (moves[e.key]){
        e.preventDefault();
        update(x+moves[e.key][0], y+moves[e.key][1]);
        paint();
      }
    };
  }
  function clean(){
    clearTimeout(limit);
    clearInterval(frame);
    stream?.getTracks().forEach(t=>t.stop());
    combined?.getTracks().forEach(t=>t.stop());
  }
  const start=btn("Registra", async()=>{
    if (starting||rec?.state==="recording")return;
    if (photo&&!image)throw Error("Seleziona una foto");
    starting=true;
    try{
      stream=await navigator.mediaDevices.getUserMedia({audio:true});
      if (closed){
        clean();
        return;
      }combined=stream;
      if (photo){
        const visual=canvas.captureStream(15);
        combined=new MediaStream([...visual.getVideoTracks(), ...stream.getAudioTracks()]);
        frame=setInterval(paint, 100);
      }
      const types=photo?["video/webm;codecs=vp8,opus", "video/mp4", "video/webm"]:["audio/webm;codecs=opus", "audio/mp4", "audio/ogg"];
      const mime=types.find(t=>MediaRecorder.isTypeSupported(t));
      rec=new MediaRecorder(combined, mime?{mimeType:mime}:{});
      chunks=[];
      rec.ondataavailable=e=>{
        if (e.data.size)chunks.push(e.data);
      };
      rec.onstop=()=>{
        clean();
        if (closed)return;
        blob=new Blob(chunks, {type:rec.mimeType.split(";")[0]});
        if (url)URL.revokeObjectURL(url);
        url=URL.createObjectURL(blob);
        preview.src=url;
        preview.hidden=false;
        send.disabled=false;
        stop.disabled=true;
        start.disabled=false;
        file.disabled=false;
      };
      rec.start();
      start.disabled=true;
      stop.disabled=false;
      send.disabled=true;
      file.disabled=true;
      limit=setTimeout(()=>{
        if (rec.state==="recording")rec.stop();
      }, 60000);
    } catch (e){
      clean();
      throw e;
    } finally{
      starting=false;
    }
  }, "primary"), stop=btn("Ferma", ()=>rec?.stop()), send=btn("Invia in chat", async()=>{
    const ext=blob.type.includes("mp4")?"mp4":blob.type.includes("ogg")?"ogg":"webm";
    await uploadChat(cid, new File([blob], (photo?"Foto parlante":"Vocale")+"."+ext, {type:blob.type}));
    dismiss();
    await updateThread();
  }, "primary");
  stop.disabled=send.disabled=true;
  preview.hidden=true;
  data.append(row(start, stop), preview, send);
  modal(photo?"Foto parlante":"Registra un vocale", data);
  d.addEventListener("close", ()=>{
    closed=true;
    if (rec?.state==="recording")rec.stop();
    clean();
    image?.close();
    if (url)URL.revokeObjectURL(url);
  }, {once:true});
}
async function statuses(){
  head("Stati", "Aggiornamenti", btn("＋ Pubblica stato", ()=>{
    const text=el("textarea", {required:true, maxlength:1200}), image=el("input", {type:"file", accept:"image/*"}), f=form(field("Testo dello stato", text), field("Foto facoltativa", image));
    modal("Nuovo stato", submit(f, "Pubblica", async()=>{
      await cmd("STATUS_CREATE", {content:text.value, style:"#263c32", image:image.files[0]?await compressPhoto(image.files[0]):""});
      dismiss();
      go("status");
    }));
  }, "primary"));
  const cards=S.state.statuses.map(s=>panel(el("h2", {}, s.name), s.image?el("img", {class:"status-photo", src:"data:image/jpeg;base64,"+s.image, alt:s.content}):document.createTextNode(""), el("p", {}, s.content), el("small", {}, "Scade alle "+time(s.expires)), ...(s.author===uid()?[btn("Elimina", async()=>{
    await cmd("STATUS_DELETE", {id:s.id});
    go("status");
  })]:[])));
  $("#view").replaceChildren(stack(...(cards.length?cards:[empty("Nessuno stato", "Gli stati dei tuoi amici rimangono visibili per 24 ore.")])));
}
async function pollEvents(){
  if (!S.state)return;
  if (polling){
    again=true;
    return;
  }polling=true;
  try{
    const r=await api("events", {since:lastSeq});
    lastSeq=r.seq;
    let socialChange=false, chatChange=false;
    for (const e of r.events){
      if (e.type==="signal")signal(e.data);
      if (e.type==="callError")notice(e.data.text);
      if (e.type==="social")socialChange=true;
      if (e.type==="chat")chatChange=true;
    }
    if (chatChange||socialChange||r.reset){
      clearTimeout(refreshTimer);
      refreshTimer=setTimeout(()=>perform(async()=>{
        if (!S.state)return;
        S.state=await api("state");
        if (S.route==="club"&&(socialChange||chatChange))await clubLive();
        else if (S.route==="chat"&&chatBox)await updateThread();
        else if (S.route==="chat"&&!S.chat&&!$("#dialog").open&&document.activeElement?.tagName!=="INPUT")await chats();
        else if (S.route==="calls"&&!$("#dialog").open)await callsPage();
      }), 100);
    }
  } finally{
    polling=false;
    if (again){
      again=false;
      perform(pollEvents);
    }
  }
}
async function connectLive(){
  if (!S.state)return;
  try{
    const w=await api("socket");
    socket=new WebSocket("wss://"+location.hostname+":"+w.port+"/events/"+w.ticket);
    socket.onmessage=()=>perform(pollEvents);
    socket.onerror=()=>{};
    socket.onclose=()=>{
      if (S.state)retry=setTimeout(connectLive, 2500);
    };
  } catch{
    if (S.state)retry=setTimeout(connectLive, 3500);
  }
}
const fragment=new URLSearchParams(location.hash.slice(1)), first=fragment.get("view")||"feed";
history.replaceState(null, "", location.pathname);
async function boot(){
  S.state=await api("state");
  lastSeq=0;
  paired(true);
  go(first);
  connectLive();
  clearInterval(heartbeat);
  heartbeat=setInterval(()=>perform(pollEvents), 9000);
}
$("#pair-form").addEventListener("submit", e=>{
  e.preventDefault();
  perform(async()=>{
    await request("/pair", {method:"POST", headers:{"X-Charvis":"1", "Content-Type":"application/json"}, body:JSON.stringify({code:$("#code").value.trim()})});
    $("#code").value="";
    await boot();
  });
});
if (fragment.has("pair")){
  $("#code").value=fragment.get("pair");
  $("#pair-form").requestSubmit();
} else boot().catch (()=>{
  paired(false);
  $("#code").focus();
});
