export const $=q=>document.querySelector(q);
export const S={state:null, route:"feed", chat:"", person:"", table:"", feedKind:"reel", selected:new Set(), dirty:null, onNav:null, onCall:null};
export const nonce=()=>crypto.randomUUID();
export function el(tag, attrs={}, ...children){
  const n=document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)){
    if (v===null||v===undefined||v===false)continue;
    if (k==="class")n.className=v;
    else if (k.startsWith("on"))n.addEventListener(k.slice(2), v);
    else if (k==="text")n.textContent=v;
    else n.setAttribute(k, v===true?"":String(v));
  }
  n.append(...children.filter(v=>v!==null&&v!==undefined));
  return n;
}
export function btn(label, run, css=""){
  return el("button", {type:"button", class:css, onclick:e=>perform(()=>run(e.currentTarget))}, label);
}
export const row=(...cs)=>el("div", {class:"row"}, ...cs);
export const stack=(...cs)=>el("div", {class:"stack"}, ...cs);
export const panel=(...cs)=>el("section", {class:"panel stack"}, ...cs);
export const field=(name, input)=>el("label", {class:"field"}, name, input);
export const check=(name, input)=>el("label", {class:"check"}, input, name);
export const empty=(title, info)=>el("div", {class:"empty"}, el("h2", {}, title), el("p", {class:"muted"}, info));
export const initials=name=>String(name||"?").trim().split(/\s+/).slice(0, 2).map(x=>x[0]).join("").toUpperCase();
export function avatar(name, photo){
  return el("span", {class:"avatar", "aria-hidden":"true"}, photo?el("img", {src:"data:image/jpeg;base64,"+photo, alt:""}):initials(name));
}
export function head(title, label="", ...actions){
  $("#title").textContent=title;
  document.title=title+" · Charvis";
  $("#section-label").textContent=label;
  $("#actions").replaceChildren(...actions);
}
let timer;
export function notice(text){
  if ($("#dialog").open){
    $("#dialog-status").textContent=text;
    return;
  }$("#notice").textContent=text;
  clearTimeout(timer);
  timer=setTimeout(()=>$("#notice").textContent="", 6500);
}
export async function perform(f){
  try{
    return await f();
  } catch (e){
    notice(e.message||"Operazione non riuscita");
  }
}
export async function request(path, opt){
  const res=await fetch(path, {credentials:"same-origin", ...opt});
  if (res.status===401){
    S.expired?.();
    throw Error("Associazione scaduta");
  }const data=await res.json();
  if (!res.ok)throw Error(data.error||"Richiesta non riuscita");
  return data;
}
export const api=(op, data={})=>request("/api", {method:"POST", headers:{"Content-Type":"application/json", "X-Charvis":"1"}, body:JSON.stringify({op, data})});
export const social=(op, data={})=>api("social", {...data, op});
export const cmd=(type, data)=>api("command", {type, data});
export const uid=()=>S.state.me.id;
export const who=id=>id===uid()?S.state.me.name:S.state.relations.find(x=>x.other===id)?.name||S.state.chats.flatMap(c=>c.members).find(m=>m.id===id)?.name||"Contatto";
export function modal(title, body){
  const d=$("#dialog");
  $("#dialog-title").textContent=title;
  $("#dialog-body").replaceChildren(body);
  $("#dialog-status").textContent="";
  if (!d.open)d.showModal();
  else d.querySelector("#dismiss").focus();
}
export const dismiss=()=>$("#dialog").close();
export function form(...children){
  const f=el("form", {class:"stack"}, ...children);
  return f;
}
export function submit(f, label, fn){
  f.append(el("button", {class:"primary", type:"submit"}, label));
  f.addEventListener("submit", e=>{
    e.preventDefault();
    const b=f.querySelector('[type="submit"]');
    if (b.disabled)return;
    b.disabled=true;
    perform(fn).finally(()=>b.disabled=false);
  });
  return f;
}
export function picker(title, done, multi=false){
  const f=form();
  const available=S.state.chats.filter(c=>c.kind!=="direct"||c.members.some(m=>m.id!==uid()&&S.state.relations.some(r=>r.other===m.id&&r.state==="accepted"))).filter(c=>c.kind!=="channel"||c.role!=="member");
  const inputs=available.map(c=>{
    const i=el("input", {type:multi?"checkbox":"radio", name:"destination", value:c.id});
    f.append(check(c.name, i));
    return i;
  });
  modal(title, submit(f, "Conferma", async()=>{
    const ids=inputs.filter(i=>i.checked).map(i=>i.value);
    if (!ids.length)throw Error("Scegli una chat");
    await done(ids);
    dismiss();
  }));
}
export function preferences(){
  const root=document.documentElement;
  const prefs=JSON.parse(localStorage.getItem("charvis-display")||"{}");
  const scale=el("select", {});
  for (const n of [100, 125, 150, 175, 200])scale.append(el("option", {value:n}, n+"%"));
  scale.value=prefs.scale||100;
  const motion=el("input", {type:"checkbox"}), contrast=el("input", {type:"checkbox"});
  motion.checked=!!prefs.reduce;
  contrast.checked=!!prefs.contrast;
  const f=form(field("Dimensione del testo", scale), check("Riduci il movimento", motion), check("Contrasto elevato", contrast));
  modal("Aspetto e accessibilità", submit(f, "Salva preferenze", ()=>{
    localStorage.setItem("charvis-display", JSON.stringify({scale:scale.value, reduce:motion.checked, contrast:contrast.checked}));
    applyPrefs();
    dismiss();
  }));
}
export function applyPrefs(){
  let p={};
  try{
    p=JSON.parse(localStorage.getItem("charvis-display")||"{}");
  } catch{}const root=document.documentElement;
  root.classList.toggle("reduce", !!p.reduce);
  root.classList.toggle("contrast", !!p.contrast);
  root.style.fontSize=(Number(p.scale)||100)+"%";
}
export function go(route, id=""){
  S.onNav?.(route, id);
}
export const time=ms=>new Intl.DateTimeFormat("it-IT", {hour:"2-digit", minute:"2-digit"}).format(ms);
