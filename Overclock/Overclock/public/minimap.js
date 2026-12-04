// Nebbia di guerra in stile roguelite: si vedono solo le stanze visitate
// e quelle immediatamente adiacenti a una stanza gia' esplorata.
export const roomKey = (x,y) => `${x},${y}`;
export const NEIGHBORS = [[0,-1],[1,0],[0,1],[-1,0]];

export function revealedRoomKeys(map, currentRoom) {
  const seen = new Set();
  for (const room of map.values()) {
    if (!room.visited) continue;
    seen.add(roomKey(room.x,room.y));
    for (const [dx,dy] of NEIGHBORS) {
      const near = roomKey(room.x+dx,room.y+dy);
      if (map.has(near)) seen.add(near);
    }
  }
  if (currentRoom) seen.add(roomKey(currentRoom.x,currentRoom.y));
  return seen;
}

export function minimapLayout(rooms, maxWidth=164, maxHeight=134) {
  if (!rooms.length) return {step:22,size:18,originX:0,originY:0,width:0,height:0};
  const xs=rooms.map(r=>r.x), ys=rooms.map(r=>r.y);
  const minX=Math.min(...xs),maxX=Math.max(...xs),minY=Math.min(...ys),maxY=Math.max(...ys);
  const cols=maxX-minX+1,rows=maxY-minY+1;
  const step=Math.min(25, Math.floor(maxWidth/cols), Math.floor(maxHeight/rows));
  const size=Math.max(9,step-5);
  return {step,size,minX,minY,width:cols*step,height:rows*step,
    originX:-(minX+maxX)*step/2,
    originY:-(minY+maxY)*step/2};
}
