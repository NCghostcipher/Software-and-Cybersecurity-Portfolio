import {strict as assert} from 'node:assert';
import {readFileSync,statSync} from 'node:fs';
const js=readFileSync(new URL('./public/game.js',import.meta.url),'utf8');
const html=readFileSync(new URL('./public/index.html',import.meta.url),'utf8');
for (const track of ['menu','explore','boss']) {
 const p=new URL(`./public/audio/${track}.mp3`,import.meta.url);
 const data=readFileSync(p);
 assert.ok(statSync(p).size>150000,`${track}: musica mancante o troppo corta`);
 assert.ok(data.subarray(0,3).toString('utf8')==='ID3'||(data[0]===255&&(data[1]&224)===224),`${track}: formato MP3 non valido`);
 assert.ok(js.includes(`/audio/${track}.mp3`),`${track}: brano non richiamato`);
}
for(const id of ['hudAudioBtn','pauseMusicBtn','musicVolume','musicVolumeValue'])assert.match(html,new RegExp(`id="${id}"`));
assert.match(js,/function selectMusic\(track\)/);
assert.match(js,/selectMusic\('explore'\)/);
assert.match(js,/selectMusic\('menu'\)/);
assert.match(js,/node\.type==='boss'\?'boss':'explore'/);
console.log('AUDIO TEST PASS: tre MP3 originali inclusi, tracce collegate, controlli e volume');
