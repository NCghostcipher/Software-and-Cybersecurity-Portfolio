'use strict';
// Il terminale è un'interfaccia per il giocatore; tutte le verifiche dei codici avvengono sul server.
// Sfida: presta attenzione a robots.txt e alle API invocate dal browser.
const $ = (sel) => document.querySelector(sel);
const terminal = $('#terminal-feed');
const chatFeed = $('#chat-feed');
const states = ['coolant', 'relay', 'core'];

function terminalLog(message, type = '') {
  const node = document.createElement('p');
  node.className = `terminal-entry ${type}`;
  const time = new Date().toLocaleTimeString('it-IT', {hour12:false});
  node.textContent = `[${time}] ${message}`;
  terminal.append(node);
  terminal.scrollTop = terminal.scrollHeight;
}
function addChat(author, message) {
  const line = document.createElement('div');
  line.className = 'chat-line' + (author === 'YOU' ? ' user-line' : '');
  const name = document.createElement('span');
  name.className = 'speaker';
  name.textContent = author;
  const p = document.createElement('p');
  p.textContent = message; // Mai interpretare come HTML messaggi non fidati.
  line.append(name, p);
  chatFeed.append(line);
  chatFeed.scrollTop = chatFeed.scrollHeight;
}
async function requestJSON(url, options={}) {
  const resp = await fetch(url, {credentials:'same-origin', ...options});
  const data = await resp.json();
  if (!resp.ok) throw new Error(data.message || `HTTP ${resp.status}`);
  return data;
}
function paint(systems) {
  const n = states.filter(s => systems[s]).length;
  $('#progress-text').innerHTML = `${n} <span>/ 3</span>`;
  $('#system-clearance').textContent = n === 3 ? 'RESTORED' : 'LOCKDOWN';
  $('#system-clearance').classList.toggle('warn', n !== 3);
  states.forEach(s => {
    const card = $(`#card-${s}`);
    card.classList.toggle('recovered', Boolean(systems[s]));
    card.querySelector('.status-pill').textContent = systems[s] ? 'RESTORED' : 'LOCKED';
  });
}
async function refresh() {
  try { const data = await requestJSON('/api/status'); paint(data.systems); if (data.flag) { $('#final-flag').textContent = data.flag; $('#victory').hidden = false; } }
  catch (e) { terminalLog('ERRORE NETWORK: '+e.message, 'error-entry'); }
}
$('#restore-form').addEventListener('submit', async e => {
  e.preventDefault();
  const system = $('#module').value;
  const code = $('#restore-code').value.trim();
  try {
    const result = await requestJSON(`/api/restore/${encodeURIComponent(system)}`, {
      method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({code})
    });
    terminalLog(result.message, 'success-entry');
    paint(result.systems);
    $('#restore-code').value='';
    if (result.flag) {
      $('#final-flag').textContent=result.flag;
      $('#victory').hidden=false;
      $('#victory').scrollIntoView({behavior:'smooth', block:'center'});
    }
  } catch(e) { terminalLog(`ACCESS DENIED: ${e.message}`, 'error-entry'); }
});
$('#chat-form').addEventListener('submit', async e => {
  e.preventDefault();
  const input = $('#chat-input');
  const message=input.value.trim();
  if(!message)return;
  input.value=''; addChat('YOU',message);
  try {
    const result = await requestJSON('/api/chat',{method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({message})});
    addChat('ORION', result.reply);
  } catch(e) { addChat('SYSTEM', 'Errore di rete: '+e.message); }
});
$('#reset-btn').addEventListener('click', async () => {
  if (!confirm('Azzerare tutti i progressi della simulazione?')) return;
  try {
    await requestJSON('/api/restart',{method:'POST'});
    $('#victory').hidden=true;
    $('#final-flag').textContent='';
    terminalLog('SIMULAZIONE RIAVVIATA', 'hint-entry');
    await refresh();
  } catch (e) {terminalLog(e.message,'error-entry');}
});
$('#copy-flag').addEventListener('click', async()=>{
  try { await navigator.clipboard.writeText($('#final-flag').textContent); $('#copy-flag').textContent='COPIATA ✓'; }
  catch(e) { terminalLog('Seleziona e copia manualmente la flag.','hint-entry'); }
});
refresh();
