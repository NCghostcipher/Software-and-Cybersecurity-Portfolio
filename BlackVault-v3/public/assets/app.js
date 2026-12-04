'use strict';
(() => {
  const $ = (selector) => document.querySelector(selector);
  async function request(route, body = null) {
    const options = {credentials: 'same-origin', headers: {Accept: 'application/json'}};
    if (body !== null) {
      options.method = 'POST';
      options.headers['Content-Type'] = 'application/json';
      options.headers['X-BV-Action'] = '1';
      options.body = JSON.stringify(body);
    }
    const response = await fetch(route, options);
    let data;
    try { data = await response.json(); } catch { throw Error('Il servizio non risponde correttamente.'); }
    if (!response.ok) throw Error(data.error || `Errore di rete ${response.status}`);
    return data;
  }
  function feedback(form, text, good = false) {
    const element = form.querySelector('.feedback');
    if (!element) return;
    element.textContent = text;
    element.classList.toggle('good',good);
  }
  function bindForm(selector, route, fields) {
    const form = $(selector); if (!form) return;
    form.addEventListener('submit', async event => {
      event.preventDefault();
      const data = {};
      for(const key of fields) data[key] = (form.elements.namedItem(key)?.value || '').trim();
      const button = form.querySelector('button[type="submit"]');
      if(button) button.disabled=true;
      feedback(form,'');
      try {
        const result = await request(route,data);
        if(result.redirect) { window.location.assign(result.redirect); return; }
        feedback(form,'Registrazione completata.',true);
      } catch(e) { feedback(form,e.message); }
      finally { if(button)button.disabled=false; }
    });
  }
  bindForm('#invite-form','/api/invite',['code']);
  bindForm('#login-form','/api/auth',['username','password']);
  bindForm('#audit-form','/api/audit/reconcile',['trace']);
  bindForm('#retention-form','/api/retention',['seal']);
  const search=$('#search-form');
  if(search) search.addEventListener('submit',async event=>{
    event.preventDefault();
    const term=$('#term')?.value || '';
    const button=search.querySelector('button[type="submit"]');
    if(button)button.disabled=true;
    try {
      const data=await request('/api/search',{term});
      const list=$('#search-results'); list.replaceChildren();
      if(data.records.length===0){list.textContent='Nessun documento corrispondente.';return;}
      for(const r of data.records){
        const a=document.createElement('a');a.className='record';a.href='/office/document?id='+encodeURIComponent(r.id);
        const id=document.createElement('span');id.textContent=String(r.id);
        const title=document.createElement('b');title.textContent=r.title;
        const cls=document.createElement('small');cls.textContent=r.class;
        a.append(id,title,cls);list.appendChild(a);
      }
    }catch(e){feedback(search,e.message);}finally{if(button)button.disabled=false;}
  });
  $('#audit-fetch')?.addEventListener('click',async event=>{
    const btn=event.currentTarget;btn.disabled=true;
    try {
      const data=await request('/api/audit/events');
      $('#audit-log').textContent=JSON.stringify(data,null,2);
    }catch(e){$('#audit-log').textContent=e.message;}
    finally{btn.disabled=false;}
  });
  $('#logout')?.addEventListener('click',async()=>{
    try{await request('/api/logout',{});window.location.assign('/');}catch(e){alert(e.message);}
  });
  if($('#export-code')) request('/api/export').then(d=>{$('#export-code').textContent=d.flag;}).catch(e=>{$('#export-code').textContent=e.message;});
})();
