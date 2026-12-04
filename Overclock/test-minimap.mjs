import {strict as assert} from 'node:assert';
import {revealedRoomKeys,minimapLayout,roomKey} from './public/minimap.js';
const rooms=[
 {x:0,y:0,visited:true,type:'start'},
 {x:1,y:0,visited:false,type:'combat'},
 {x:2,y:0,visited:false,type:'boss'},
 {x:0,y:1,visited:false,type:'treasure'},
 {x:-1,y:0,visited:false,type:'combat'},
 {x:0,y:-1,visited:false,type:'combat'},
 {x:2,y:1,visited:false,type:'combat'},
 {x:3,y:1,visited:false,type:'combat'},
 {x:3,y:2,visited:false,type:'recovery'},
];
const map=new Map(rooms.map(r=>[roomKey(r.x,r.y),r]));
const initial=revealedRoomKeys(map,rooms[0]);
assert.deepEqual(initial,new Set(['0,0','1,0','0,1','-1,0','0,-1']),'solo partenza + stanze adiacenti');
assert.ok(!initial.has('2,0'),'boss distante non visibile');
rooms[1].visited=true;
const after=revealedRoomKeys(map,rooms[1]);
assert.ok(after.has('2,0'),'boss scoperto da stanza adiacente');
assert.ok(!after.has('3,1'),'stanza lontana ancora nascosta');
const s=minimapLayout(rooms.filter(r=>after.has(roomKey(r.x,r.y))),161,138);
assert.ok(s.width<=161 && s.height<=138,'minimappa compatta');
rooms[2].visited=true; rooms[6].visited=true;
const later=revealedRoomKeys(map,rooms[6]);
assert.ok(later.has('3,1'),'adiacente alle visitate ora visibile');
assert.ok(!later.has('3,2'),'stanza ancora lontana non visibile');
console.log('MINIMAP TEST PASS: nebbia di guerra, adiacenti, visited, boss rivelato solo quando vicino, bounds');
