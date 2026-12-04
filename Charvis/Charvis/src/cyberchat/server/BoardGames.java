package cyberchat.server;

import cyberchat.games.*;
import com.google.gson.*;
import java.sql.Connection;
import java.util.*;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;

/** Positions and clocks belong to the host. Clients submit a revision and a unique action. */
public final class BoardGames {
    private BoardGames(){}
    public static JsonObject handle(Connection c,String uid,JsonObject p)throws Exception{
        String op=require(p,"op",24);long now=System.currentTimeMillis();
        if(op.equals("list"))return obj("items",query(c,"SELECT g.id,g.kind,g.state,g.host,g.guest,g.revision,g.minutes,h.name AS host_name,u.name AS guest_name FROM board_games g JOIN users h ON h.id=g.host JOIN users u ON u.id=g.guest WHERE g.host=? OR g.guest=? ORDER BY CASE WHEN g.state IN ('invited','playing') THEN 0 ELSE 1 END,g.updated DESC LIMIT 100",uid,uid));
        if(op.equals("invite")){
            String guest=require(p,"guest",64),kind=require(p,"kind",12),nonce=require(p,"nonce",80);
            int minutes=(int)l(p,"minutes");if(!Set.of("scacchi","scopa","briscola").contains(kind)||!Set.of(3,5,10,15).contains(minutes))throw new IllegalArgumentException("Gioco o tempo non valido");
            requireAccepted(c,uid,guest);if(uid.equals(guest))throw new IllegalArgumentException("Scegli un amico");
            var old=one(c,"SELECT * FROM board_games WHERE host=? AND nonce=?",uid,nonce);
            if(!old.isEmpty()){if(!s(old,"guest").equals(guest)||!s(old,"kind").equals(kind))throw new IllegalArgumentException("Invito già utilizzato");return visible(old,uid);}
            String id=id();exec(c,"INSERT INTO board_games(id,kind,host,guest,state,position,minutes,updated,nonce) VALUES(?,?,?,?,'invited','{}',?,?,?)",id,kind,uid,guest,minutes,now,nonce);
            return visible(one(c,"SELECT * FROM board_games WHERE id=?",id),uid);
        }
        String game=require(p,"id",64);JsonObject r=one(c,"SELECT * FROM board_games WHERE id=? AND (host=? OR guest=?)",game,uid,uid);
        if(r.isEmpty())throw new IllegalArgumentException("Partita non disponibile");
        String host=s(r,"host"),guest=s(r,"guest"),kind=s(r,"kind");int seat=host.equals(uid)?0:1;
        long previousRevision=l(r,"revision");expire(c,r,now);
        if(op.equals("get")){var view=visible(r,uid);if(l(r,"revision")>previousRevision)view.addProperty("expiredOnRead",true);return view;}
        requireAccepted(c,host,guest);
        String nonce=require(p,"nonce",80);JsonObject normalized=p.deepCopy();normalized.remove("nonce");String payload=normalized.toString();
        JsonObject past=one(c,"SELECT payload FROM board_actions WHERE game_id=? AND actor=? AND nonce=?",game,uid,nonce);
        if(!past.isEmpty()){if(!s(past,"payload").equals(payload))throw new IllegalArgumentException("Azione già usata");return visible(r,uid);}
        if(!p.has("revision")||l(r,"revision")!=l(p,"revision"))throw new IllegalArgumentException("La partita è cambiata. Aggiorna la posizione");
        String state=s(r,"state");JsonObject g=parse(s(r,"position"));
        switch(op){
            case "accept" -> {
                if(seat!=1||!state.equals("invited"))throw new IllegalArgumentException("Invito non disponibile");
                g=kind.equals("scacchi")?Chess.initial():ItalianCards.initial(kind);
                if(kind.equals("scacchi")){for(int i=0;i<2;i++)g.addProperty("clock"+i,l(r,"minutes")*60000);g.addProperty("tick",now);}
                state="playing";
            }
            case "cancel" -> {if(!state.equals("invited"))throw new IllegalArgumentException("Invito già chiuso");state="cancelled";}
            case "resign" -> {if(!state.equals("playing"))throw new IllegalArgumentException("Partita già conclusa");Chess.end(g,1-seat,"Abbandono");state="done";}
            case "move","draw" -> {
                if(!state.equals("playing")||seat!=l(g,"turn"))throw new IllegalArgumentException("Attendi il tuo turno");
                if(kind.equals("scacchi")){
                    g.addProperty("clock"+seat,remaining(g,seat,now));g.addProperty("tick",now);
                    if(op.equals("draw")){if(Chess.repeats(g)<3&&l(g,"half")<100)throw new IllegalArgumentException("Patta non richiedibile");Chess.end(g,-1,"Patta richiesta");}
                    else Chess.play(g,require(p,"move",5));
                }else{
                    if(!op.equals("move")||!p.has("card"))throw new IllegalArgumentException("Scegli una carta");
                    List<Integer> take=new ArrayList<>();for(JsonElement x:a(p,"take"))take.add(x.getAsInt());
                    ItalianCards.play(g,seat,(int)l(p,"card"),take);
                }
                if(!s(g,"result").isEmpty())state="done";
            }
            default -> throw new IllegalArgumentException("Azione partita sconosciuta");
        }
        save(c,r,g,state,now);
        exec(c,"INSERT INTO board_actions(game_id,actor,nonce,payload) VALUES(?,?,?,?)",game,uid,nonce,payload);
        return visible(r,uid);
    }
    private static long remaining(JsonObject g,int side,long now){return Math.max(0,l(g,"clock"+side)-(l(g,"turn")==side?Math.max(0,now-l(g,"tick")):0));}
    private static void save(Connection c,JsonObject r,JsonObject g,String state,long now)throws Exception{
        long revision=l(r,"revision")+1,deadline=state.equals("playing")&&s(r,"kind").equals("scacchi")?l(g,"tick")+l(g,"clock"+l(g,"turn")):0;
        if(exec(c,"UPDATE board_games SET state=?,position=?,revision=?,deadline=?,updated=? WHERE id=? AND revision=?",state,g.toString(),revision,deadline,now,s(r,"id"),revision-1)!=1)throw new IllegalArgumentException("Mossa superata");
        r.addProperty("state",state);r.addProperty("position",g.toString());r.addProperty("revision",revision);r.addProperty("deadline",deadline);
    }
    private static void expire(Connection c,JsonObject r,long now)throws Exception{
        if(!s(r,"state").equals("playing")||l(r,"deadline")==0||l(r,"deadline")>now)return;
        JsonObject g=parse(s(r,"position"));int turn=(int)l(g,"turn");g.addProperty("clock"+turn,0);
        int winner=Chess.noMatingMaterial(s(g,"board"),turn==1)?-1:1-turn;
        Chess.end(g,winner,winner<0?"Tempo scaduto · patta":"Tempo scaduto");save(c,r,g,"done",now);
    }
    static JsonArray expired(Connection c,long now)throws Exception{
        var changed=query(c,"SELECT * FROM board_games WHERE state='playing' AND deadline>0 AND deadline<=?",now);
        for(var x:changed)expire(c,x.getAsJsonObject(),now);return changed;
    }
    static void cancelPair(Connection c,String u,String v)throws Exception{
        exec(c,"UPDATE board_games SET state='cancelled',deadline=0,revision=revision+1 WHERE state IN ('invited','playing') AND ((host=? AND guest=?) OR (host=? AND guest=?))",u,v,v,u);
    }
    private static JsonObject visible(JsonObject row,String uid){
        JsonObject out=row.deepCopy();out.remove("nonce");JsonObject g=parse(s(row,"position"));out.remove("position");
        int seat=s(row,"host").equals(uid)?0:1;out.addProperty("seat",seat);out.addProperty("serverTime",System.currentTimeMillis());
        if(!g.isEmpty())out.add("game",s(row,"kind").equals("scacchi")?Chess.view(g):ItalianCards.view(g,seat));
        return out;
    }
}
