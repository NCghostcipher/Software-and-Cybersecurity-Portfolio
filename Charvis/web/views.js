import {$, S, el, btn, row, stack, panel, field, check, empty, avatar, head, notice, perform, request, api, social, cmd, nonce, uid, who, modal, dismiss, form, submit, picker, go, time} from "./core.js";
const view=()=>$("#view");
const txt=(s, cls="")=>el("p", {class:cls}, s);
const options=(values)=>{
  const select=el("select", {});
  for (const [v, name] of values)select.append(el("option", {value:v}, name));
  return select;
};
export async function compressPhoto(file){
  const im=await createImageBitmap(file);
  try{
    const cv=document.createElement("canvas");
    cv.width=cv.height=96;
    const size=Math.min(im.width, im.height);
    cv.getContext("2d").drawImage(im, (im.width-size)/2, (im.height-size)/2, size, size, 0, 0, 96, 96);
    return cv.toDataURL("image/jpeg", .78).split(",")[1];
  } finally{
    im.close();
  }
}
function profileButton(person){
  return btn(person.name, ()=>go("profile", person.id), "light");
}
function cardPerson(user, detail, action){
  return el("div", {class:"panel person"}, el("div", {class:"who"}, avatar(user.name, user.photo), stack(profileButton(user), el("small", {}, "@"+user.username+(detail?" · "+detail:"")))), action);
}
let observer;
export function leaveFeed(){
  observer?.disconnect();
  observer=null;
}
export async function feed(){
  head("Feed", "Pubblicazioni", btn("＋ Pubblica", ()=>publish(), "primary"));
  const choices=row();
  for (const [id, title] of [["reel", "Reel"], ["all", "Tutti i post"]]){
    const b=btn(title, ()=>{
      S.feedKind=id;
      feed();
    });
    b.setAttribute("aria-pressed", S.feedKind===id);
    choices.append(b);
  }
  const hero=el("section", {class:"stage"}, el("img", {class:"art", src:"/links.png", alt:""}), el("h2", {}, S.feedKind==="reel"?"Reel della community":"Post della community"));
  const container=stack();
  view().replaceChildren(stack(hero, choices, container));
  await postList(container, {kind:S.feedKind});
}
async function postList(target, filter){
  leaveFeed();
  const list=el("div", {class:"feed", tabindex:"0", role:"region", "aria-label":"Pubblicazioni a scorrimento verticale"}), more=btn("Carica altri", ()=>load()), sentinel=el("div", {"aria-hidden":"true"});
  target.replaceChildren(list);
  const controls=row(btn("↑ Precedente", ()=>step(-1)), btn("↓ Successivo", ()=>step(1)), more);
  target.append(controls);
  let last, loading=false, ended=false;
  const cards=[];
  function step(n){
    if (!cards.length)return;
    let idx=cards.findIndex(x=>x.getBoundingClientRect().bottom>list.getBoundingClientRect().top+50);
    idx=Math.max(0, Math.min(cards.length-1, idx+n));
    cards[idx].scrollIntoView({block:"nearest"});
    cards[idx].focus({preventScroll:true});
  }
  async function load(){
    if (loading||ended||!target.isConnected)return;
    loading=true;
    try{
      const p={...filter, ...(last?{before:last.created, cursor:last.id}:{})};
      const {items}=await social("FEED", p);
      if (!target.isConnected)return;
      sentinel.remove();
      for (const item of items){
        const card=postCard(item);
        cards.push(card);
        list.append(card);
        last=item;
      }
      if (items.length<8){
        ended=true;
        more.hidden=true;
      } else list.append(sentinel);
      if (!cards.length){
        target.replaceChildren(empty("Ancora nessuna pubblicazione", filter.user?"I contenuti pubblicati da questo profilo appariranno qui.":"Pubblica il primo contenuto dal pulsante in alto."));
        return;
      }
      if (!observer&&!ended){
        observer=new IntersectionObserver(entries=>{
          if (entries.some(x=>x.isIntersecting))perform(load);
        }, {root:list, rootMargin:"180px"});
        observer.observe(sentinel);
      }
    } finally{
      loading=false;
    }
  }
  await load();
}
function postCard(p){
  const card=el("article", {class:"post"+(p.kind==="post"?" text":""), tabindex:"-1", "aria-label":p.caption});
  if (p.kind==="reel"){
    const video=el("video", {class:"media", src:"/media/"+p.id, controls:true, playsinline:true, preload:"metadata", "aria-label":p.alternative});
    video.addEventListener("play", ()=>document.querySelectorAll("video.media").forEach(v=>{
      if (v!==video)v.pause();
    }));
    if (p.captions){
      const track=el("track", {kind:"captions", srclang:"it", label:"Italiano", default:true, src:"data:text/vtt;charset=utf-8,"+encodeURIComponent(p.captions)});
      video.append(track);
    }card.append(video);
  }
  if (p.kind==="photo")card.append(el("img", {class:"media", src:"/media/"+p.id, alt:p.alternative, loading:"lazy"}));
  let liked=p.liked, n=p.likes;
  const like=btn("", async b=>{
    b.disabled=true;
    try{
      await social("LIKE", {post:p.id, on:!liked});
      const fresh=await social("POST", {post:p.id});
      liked=fresh.liked;
      n=fresh.likes;
      label();
    } finally{
      b.disabled=false;
    }
  });
  function label(){
    like.textContent="♥ "+n+" · Mi piace";
    like.setAttribute("aria-pressed", liked);
  }label();
  const comments=btn("Commenti · "+p.comments, ()=>commentPanel(p, comments));
  const share=btn("Condividi", ()=>{
    const batch=nonce();
    picker("Condividi nella chat", async ids=>{
      for (const cid of ids)await api("say", {conversationId:cid, kind:"text", nonce:batch, data:{text:"Pubblicazione di "+p.name+" · "+p.caption, postId:p.id}});
      notice("Pubblicazione condivisa");
    }, true);
  });
  const copy=el("div", {class:"copy"}, el("span", {class:"badge"}, p.kind==="reel"?"REEL":p.kind==="photo"?"FOTO":"POST"), row(avatar(p.name), profileButton({id:p.author, name:p.name})), el("h2", {}, p.caption));
  if (p.kind==="reel")copy.append(txt(p.alternative, "muted"));
  copy.append(row(like, comments, share));
  if (p.author===uid())copy.append(btn("Elimina pubblicazione", ()=>{
    const f=form(txt("Eliminare questa pubblicazione e i suoi commenti?"));
    modal("Elimina pubblicazione", submit(f, "Elimina", async()=>{
      await social("POST_DELETE", {post:p.id});
      dismiss();
      card.remove();
    }));
  }, "light"));
  card.append(copy);
  return card;
}
export async function sharedPost(id){
  const p=await social("POST", {post:id});
  modal("Pubblicazione condivisa", postCard(p));
}
async function commentPanel(p, trigger){
  const list=stack(), input=el("textarea", {required:true, maxlength:500, rows:2});
  const f=form(field("Il tuo commento", input));
  async function refresh(){
    const {items}=await social("COMMENTS", {post:p.id});
    list.replaceChildren(...items.slice().reverse().map(m=>panel(el("strong", {}, m.name), txt(m.body))));
    if (!items.length)list.append(txt("Scrivi il primo commento.", "muted"));
  }
  modal("Commenti", stack(list, submit(f, "Commenta", async()=>{
    await social("COMMENT", {post:p.id, text:input.value, nonce:nonce()});
    input.value="";
    await refresh();
    const data=await social("POST", {post:p.id});
    trigger.textContent="Commenti · "+data.comments;
  })));
  await refresh();
}
function publish(){
  const kind=options([["reel", "Reel video"], ["photo", "Foto"], ["post", "Testo"]]), caption=el("textarea", {required:true, maxlength:600, rows:2}), file=el("input", {type:"file"}), alt=el("textarea", {maxlength:600, rows:2}), silent=el("input", {type:"checkbox"}), vtt=el("textarea", {rows:4, maxlength:12000, placeholder:"WEBVTT\n\n00:00:00.000 --> 00:00:03.000\nLe prime parole del video"});
  const f=form(field("Tipo di pubblicazione", kind), field("Didascalia", caption));
  const fileField=field("File da pubblicare", file), altField=field("Descrizione di ciò che si vede", alt), sound=check("Questo video è senza parlato", silent), sub=field("Sottotitoli sincronizzati in formato WebVTT", vtt);
  f.append(fileField, altField, sound, sub);
  function update(){
    const media=kind.value!=="post", reel=kind.value==="reel";
    fileField.hidden=altField.hidden=!media;
    file.required=alt.required=media;
    sound.hidden=!reel;
    sub.hidden=!reel||silent.checked;
    vtt.required=!sub.hidden;
    file.accept=reel?"video/mp4":"image/png,image/jpeg";
  }
  kind.onchange=update;
  silent.onchange=update;
  update();
  const note=txt("Reel MP4 fino a 60 secondi e 24 MiB.", "muted");
  f.append(note);
  let idempotency=nonce();
  f.addEventListener("input", ()=>idempotency=nonce());
  modal("Nuova pubblicazione", submit(f, "Pubblica", async()=>{
    const blob=file.files[0], media=kind.value!=="post";
    if (media&&(!blob||blob.size>24*1024*1024))throw Error("Scegli un file fino a 24 MiB");
    const post=await social("POST_CREATE", {kind:kind.value, caption:caption.value, alternative:media?alt.value:"", mime:media?blob.type:"", silent:silent.checked, captions:kind.value==="reel"&&!silent.checked?vtt.value:"", nonce:idempotency});
    if (media&&!post.published)await request("/media/"+post.id, {method:"POST", headers:{"X-Charvis":"1"}, body:blob});
    dismiss();
    notice("Pubblicazione disponibile");
    go("profile", uid());
  }));
}
export async function profile(){
  const id=S.person||uid(), p=await social("PERSON", {user:id});
  if (S.route!=="profile"||id!==(S.person||uid()))return;
  const own=id===uid();
  head(own?"Il tuo profilo":p.name, "Profilo", own?btn("Modifica profilo", ()=>editProfile(p)):btn(p.following?"Smetti di seguire":"Segui", async()=>{
    await social("FOLLOW", {user:id, on:!p.following});
    profile();
  }, "primary"));
  const content=stack();
  view().replaceChildren(stack(panel(row(avatar(p.name, p.photo), stack(el("h2", {}, p.name), txt("@"+p.username, "muted"))), txt(p.bio||"Bio da aggiungere"), row(...p.interests.map(t=>el("span", {class:"chip"}, t.tag))), row(btn(p.followers+" follower", ()=>people(id, "followers")), btn(p.follows+" seguiti", ()=>people(id, "following")), own?btn("Pubblica", publish, "primary"):document.createTextNode(""))), el("h2", {}, "Pubblicazioni"), content));
  await postList(content, {user:id});
}
async function editProfile(p){
  const name=el("input", {value:p.name, required:true, maxlength:60}), bio=el("textarea", {maxlength:240}, p.bio||""), tags=el("input", {value:p.interests.map(i=>i.tag).join(", ")}), photo=el("input", {type:"file", accept:"image/*"});
  const f=form(field("Nome", name), field("Bio", bio), field("Interessi separati da virgole", tags), field("Nuova foto profilo", photo));
  modal("Modifica profilo", submit(f, "Salva", async()=>{
    const data={name:name.value, bio:bio.value, tags:tags.value.split(",").map(s=>s.trim()).filter(Boolean)};
    if (photo.files[0])data.photo=await compressPhoto(photo.files[0]);
    await social("PROFILE_SAVE", data);
    dismiss();
    go("profile", uid());
  }));
}
async function people(id, direction){
  const list=stack();
  let after="";
  const load=btn("Carica altri", add);
  async function add(){
    const {items}=await social("PEOPLE", {user:id, direction, after});
    for (const u of items){
      list.append(cardPerson(u, "", btn("Apri profilo", ()=>{
        dismiss();
        go("profile", u.id);
      })));
      after=u.username;
    }load.hidden=items.length<30;
    if (!after)list.append(txt("La lista è vuota.", "muted"));
  }
  modal(direction==="followers"?"Follower":"Seguiti", stack(list, load));
  await add();
}
export async function discover(){
  head("Persone", "Scopri");
  const query=el("input", {type:"search", maxlength:40, placeholder:"Nome o username"}), list=stack(), f=form(field("Cerca una persona", query));
  submit(f, "Cerca", ()=>load(query.value));
  view().replaceChildren(stack(f, el("h2", {}, "Persone suggerite"), list));
  async function load(search){
    const {items}=await social("SUGGEST", {search});
    if (!list.isConnected)return;
    list.replaceChildren();
    for (const u of items){
      const rel=S.state.relations.find(r=>r.other===u.id)?.state;
      const follow=btn("Segui", async b=>{
        await social("FOLLOW", {user:u.id, on:true});
        b.textContent="Segui già";
        b.disabled=true;
      });
      const label=rel==="accepted"?"Apri chat":rel==="incoming"?"Accetta amicizia":rel==="outgoing"?"Richiesta inviata":"Aggiungi amico";
      const contact=btn(label, async b=>{
        if (rel==="accepted"){
          const c=await cmd("CONVERSATION_CREATE", {kind:"direct", members:[u.id]});
          go("chat", c.id);
        } else{
          await cmd("CONTACT", {other:u.id, action:rel==="incoming"?"accept":"request"});
          b.disabled=true;
          b.textContent=rel==="incoming"?"Accettata":"Richiesta inviata";
        }
      });
      contact.disabled=rel==="outgoing";
      list.append(cardPerson(u, [u.mutual?u.mutual+" amicizie in comune":"", u.common_tags?u.common_tags+" interessi comuni":""].filter(Boolean).join(" · "), row(follow, contact)));
    }
    if (!items.length)list.append(empty("Nessuna corrispondenza", "Prova una ricerca per nome o aggiorna gli interessi nel tuo profilo."));
  }await load("");
}
const states={invited:"Invito in attesa", ready:"Pronti al lancio", done:"Partita conclusa", cancelled:"Tavolo chiuso"};
export async function club(){
  head("Sala monete", "Area 18+");
  const gate=await social("AGE_VIEW");
  if (S.route!=="club")return;
  if (!gate.allowed){
    const status=gate.locked?"Il gestore ha attivato il blocco parentale.":!gate.declared?"Dichiara la data di nascita per richiedere la verifica.":gate.eligible?"Dichiarazione ricevuta. Il gestore deve verificare la maggiore età sul PC del server.":"La data dichiarata indica che non hai ancora 18 anni.";
    const section=panel(el("h2", {}, "Verifica dell’età"), txt(status), txt("Le monete sono virtuali, senza acquisti né riscatti.", "muted"));
    if (!gate.declared&&!gate.locked){
      const birth=el("input", {type:"date", required:true}), f=form(field("Data di nascita", birth));
      section.append(submit(f, "Richiedi verifica", async()=>{
        await social("AGE_DECLARE", {birth:birth.value});
        await club();
      }));
    }
    section.append(btn("Verifica stato di accesso", club));
    view().replaceChildren(section);
    return;
  }
  const home=await social("COIN_HOME");
  if (S.route!=="club")return;
  if (S.table){
    await tableView();
    return;
  }
  const list=stack();
  for (const t of home.tables)list.append(btn((t.guest?who(t.host===uid()?t.guest:t.host):"In solitaria")+" · "+t.stake+" monete · "+states[t.state], ()=>go("club", t.id)));
  const ledger=el("details", {}, el("summary", {}, "Movimenti monete"), ...home.ledger.map(l=>txt(({grant:"Dotazione iniziale", stake:"Puntata", win:"Vincita"}[l.action]||l.action)+" · "+(l.delta>0?"+":"")+l.delta)));
  view().replaceChildren(stack(el("div", {class:"stage stack"}, el("span", {class:"badge"}, "SALDO VIRTUALE"), el("h2", {}, home.balance+" monete"), row(btn("Nuovo tavolo", newTable, "primary"))), el("h2", {}, "I tuoi tavoli"), list, ledger));
}
function newTable(){
  const friends=S.state.relations.filter(x=>x.state==="accepted"), guest=options([["", "In solitaria"], ...friends.map(x=>[x.other, x.name])]), side=options([["testa", "Testa"], ["croce", "Croce"]]), stake=el("input", {type:"number", min:1, max:25, value:5, required:true}), f=form(field("Avversario", guest), field("Il tuo lato", side), field("Puntata da 1 a 25 monete", stake));
  const key=nonce();
  modal("Apri un tavolo", submit(f, "Apri tavolo", async()=>{
    const t=await social("COIN_CREATE", {guest:guest.value, side:side.value, stake:Number(stake.value), nonce:key});
    dismiss();
    go("club", t.id);
  }));
}
let tableArea, tableText;
async function tableView(){
  const id=S.table;
  const t=await social("COIN_INFO", {table:id});
  if (S.route!=="club"||S.table!==id)return;
  const saved=tableText?.isConnected?tableText.value:"";
  head("Testa o croce", "Tavolo privato", btn("Tutti i tavoli", ()=>go("club")));
  const action=(text, op)=>btn(text, async()=>{
    await social(op, {table:id});
    await tableView();
  }, "primary");
  const actions=row();
  if (t.state==="invited"&&t.guest===uid())actions.append(action("Accetta invito", "COIN_ACCEPT"));
  if (t.state==="ready"&&t.host===uid())actions.append(action("Lancia la moneta", "COIN_FLIP"));
  if (["ready", "invited"].includes(t.state))actions.append(action(t.state==="invited"&&t.guest===uid()?"Rifiuta":"Chiudi tavolo", "COIN_CANCEL"));
  const title=t.state==="done"?t.result.toUpperCase()+" · "+(t.winner===uid()?"Hai vinto":t.winner?who(t.winner)+" ha vinto":"Ha vinto il banco"):states[t.state];
  const game=panel(row(el("div", {class:"coin"+(t.state==="done"?" flip":""), "aria-hidden":"true"}, t.state==="done"?t.result[0].toUpperCase():"C"), stack(el("h2", {}, title), txt(t.stake+" monete a testa · "+who(t.host)+" sceglie "+t.side))), actions);
  const root=stack(game);
  if (t.guest&&["ready", "done"].includes(t.state)){
    const history=stack(...t.chat.map(m=>txt(m.name+" · "+m.body)));
    if (!t.chat.length)history.append(txt("Il tavolo è aperto. Scrivi il primo messaggio.", "muted"));
    tableText=el("input", {required:true, maxlength:500, value:saved}), tableArea=history;
    const input=tableText, f=form(field("Messaggio al tavolo", input));
    root.append(panel(el("h2", {}, "Chat del tavolo"), history, submit(f, "Invia al tavolo", async()=>{
      const text=input.value;
      await social("COIN_CHAT", {table:id, text, nonce:nonce()});
      input.value="";
      await tableView();
    })));
  }const focus=document.activeElement===document.querySelector('[data-table-input]');
  if (tableText)tableText.dataset.tableInput="1";
  view().replaceChildren(root);
  if (focus&&tableText?.isConnected)tableText.focus({preventScroll:true});
}
export async function clubLive(){
  if (S.route!=="club"||$("#dialog").open)return;
  if (S.table&&tableText?.isConnected&&document.activeElement===tableText){
    const t=await social("COIN_INFO", {table:S.table});
    if (!["ready", "done"].includes(t.state)){
      await club();
      return;
    }tableArea.replaceChildren(...t.chat.map(m=>txt(m.name+" · "+m.body)));
    return;
  }await club();
}
