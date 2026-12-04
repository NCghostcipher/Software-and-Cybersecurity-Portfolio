package cyberchat.tests;
import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import cyberchat.client.network.ConnectionManager;
import cyberchat.common.*;
import cyberchat.games.*;
import cyberchat.server.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static cyberchat.common.Json.*;

public final class GamesTest{
    static int total;
    static void ok(boolean yes,String label){if(!yes)throw new AssertionError(label);System.out.println("PASS "+(++total)+" "+label);}
    static void reject(SocialTest.Job job,String label)throws Exception{try{job.run();}catch(Exception expected){ok(true,label);return;}throw new AssertionError(label);}
    static JsonObject diagram(String... pieces){var g=Chess.initial();char[] board=".".repeat(64).toCharArray();for(String x:pieces)board[Chess.square(x.substring(1))]=x.charAt(0);g.addProperty("board",new String(board));g.addProperty("castle","");return g;}
    static void ruleChecks()throws Exception{
        var g=Chess.initial();ok(Chess.moves(g).size()==20,"Venti mosse iniziali");int nodes=0;for(String move:Chess.moves(g)){var reply=g.deepCopy();Chess.play(reply,move);nodes+=Chess.moves(reply).size();}ok(nodes==400,"Albero scacchistico a due semimosse: 400 posizioni");
        var castle=diagram("Ke1","Ra1","Rh1","ke8");castle.addProperty("castle","KQ");ok(Chess.moves(castle).containsAll(List.of("e1g1","e1c1")),"Entrambi gli arrocchi legali");Chess.play(castle,"e1g1");ok(s(castle,"board").charAt(5)=='R'&&s(castle,"board").charAt(6)=='K',"Arrocco sposta anche la torre");
        var attack=diagram("Ke1","Rh1","ke8","rf8");attack.addProperty("castle","K");ok(!Chess.moves(attack).contains("e1g1"),"Vietato arrocco attraverso lo scacco");
        for(String m:List.of("e2e4","a7a6","e4e5","d7d5","e5d6"))Chess.play(g,m);ok(s(g,"board").charAt(Chess.square("d5"))=='.'&&s(g,"board").charAt(Chess.square("d6"))=='P',"En passant rimuove il pedone corretto");
        var pin=diagram("Ke1","Re2","re8","ka8");ok(!Chess.moves(pin).contains("e2d2"),"Inchiodatura al re");var promote=diagram("Ke1","ka8","Pg7");ok(Chess.moves(promote).containsAll(List.of("g7g8q","g7g8n","g7g8b","g7g8r")),"Tutte le promozioni");Chess.play(promote,"g7g8n");ok(s(promote,"board").charAt(Chess.square("g8"))=='N',"Sottopromozione a cavallo");
        g=Chess.initial();for(int i=0;i<4;i++)for(String m:List.of("g1f3","g8f6","f3g1","f6g8"))Chess.play(g,m);ok(s(g,"result").equals("Patta automatica"),"Quinta ripetizione conclude la partita");
        ok(ItalianCards.captures(6,List.of(16,2,3)).equals(List.of(List.of(16))),"Scopa dà precedenza alla carta di pari valore");
        ok(ItalianCards.captures(6,List.of(0,5,2,3)).size()==2,"Scopa consente due prese equivalenti");
    }
    static JsonObject game(ChatController c,String op,Object... pairs)throws Exception{var p=obj(pairs);p.addProperty("op",op);return c.network.call("GAME",p);}
    static JsonObject action(ChatController c,String op,JsonObject g,Object... pairs)throws Exception{var p=obj(pairs);p.addProperty("op",op);p.addProperty("id",s(g,"id"));p.addProperty("revision",l(g,"revision"));p.addProperty("nonce",id());return c.network.call("GAME",p);}
    static JsonObject invite(ChatController a,ChatController b,String kind)throws Exception{return game(a,"invite","guest",b.userId,"kind",kind,"minutes",3,"nonce",id());}
    static void cards(ChatController a,ChatController b,String kind)throws Exception{
        var r=action(b,"accept",invite(a,b,kind));String id=s(r,"id");int moves=0;boolean hidden=true;
        while(s(r,"state").equals("playing")&&moves++<900){int turn=(int)l(o(r,"game"),"turn");var c=turn==0?a:b;r=game(c,"get","id",id);var position=o(r,"game");
            hidden&=!position.has("deck")&&!position.has("hand"+(1-turn))&&!position.has("pile1");int card=a(position,"hand").get(0).getAsInt();var captures=a(o(position,"captures"),""+card);
            r=action(c,"move",r,"card",card,"take",captures.isEmpty()?new JsonArray():captures.get(0));}
        ok(hidden,kind+" mostra soltanto la propria mano");var g=o(r,"game");ok(s(r,"state").equals("done")&&moves>=36,kind+" partita completata su WebSocket ("+moves+" mosse)");
        ok(kind.equals("briscola")?l(g,"score0")+l(g,"score1")==120:Math.max(l(g,"score0"),l(g,"score1"))>=11&&l(g,"score0")!=l(g,"score1"),kind+" punteggio finale coerente");
        ok(s(game(a,"get","id",id),"state").equals(s(game(b,"get","id",id),"state")),kind+" esito concorde sui due client");
    }
    public static void main(String[] args)throws Exception{
        ruleChecks();Setup.ensure();Path tmp=Files.createTempDirectory("charvis-games");var cfg=Setup.load();var sc=SocialTest.settings("config/server.properties");sc.setProperty("port","21443");sc.setProperty("files.port","21444");cfg.setProperty("port","21443");sc.setProperty("database.url","jdbc:sqlite:"+tmp.resolve("games.db"));
        try(var server=new ServerMain(sc);var a=new ChatController();var b=new ChatController();var c=new ChatController()){
            server.start();SocialTest.login(a,"alice",tmp,cfg);SocialTest.login(b,"bruno",tmp,cfg);SocialTest.login(c,"carla",tmp,cfg);SocialTest.friends(a,b);
            String cid=s(a.network.call("CONVERSATION_CREATE",obj("kind","direct","members",List.of(b.userId))),"id");a.syncBlocking();b.syncBlocking();var info=a.network.call("ROOM_INFO",obj());var room=Room.parse(s(info,"invite"),"",0);
            ok(room.pin().length()==8&&room.fingerprint().length()==64,"Invito portatile con PIN e impronta TLS");var remote=new Properties();remote.putAll(cfg);remote.setProperty("room.pin",room.pin());remote.setProperty("room.fingerprint",room.fingerprint());
            b.loginBlocking("bruno",cyberchat.tests.TestSecrets.PRIMARY,"","localhost",21443,tmp.resolve("bruno"),remote);
            ok(a.network.isOpen()&&b.network.isOpen()&&b.network.call("PING",obj())!=null,"Sessione LAN e sessione PIN simultanee");
            try(var wrong=new ConnectionManager()){var props=new Properties();props.putAll(remote);props.setProperty("room.pin",room.pin().equals("00000000")?"11111111":"00000000");wrong.configure(props);
                reject(()->wrong.connect("localhost",21443,Path.of(cfg.getProperty("tls.truststore")),cfg.getProperty("tls.password")),"PIN errato rifiutato prima del login");
                props.setProperty("room.fingerprint","00".repeat(32));wrong.configure(props);reject(()->wrong.connect("localhost",21443,Path.of("x"),""),"Impronta host diversa rifiutata");}
            var events=new LinkedBlockingQueue<String>();b.liveListeners.add(e->{if(s(e,"type").startsWith("typing_"))events.offer(s(e,"type"));});a.typing(cid,true);
            ok("typing_start".equals(events.poll(3,TimeUnit.SECONDS))&&b.typingLabel(cid).contains("alice"),"typing_start visibile sul peer PIN");a.typing(cid,false);
            ok("typing_stop".equals(events.poll(3,TimeUnit.SECONDS))&&b.typingLabel(cid).isEmpty(),"typing_stop rimuove l’indicatore");reject(()->c.network.call("typing_start",obj("conversationId",cid)),"Estraneo escluso dalla digitazione");
            var available=SocialTest.soc(a,"COIN_HOME");ok(l(available,"balance")>0,"Tavolo locale accessibile senza verifica aggiuntiva");
            var gameEvents=new LinkedBlockingQueue<JsonObject>();b.liveListeners.add(e->{if(s(e,"type").equals("game_updated"))gameEvents.offer(e);});
            reject(()->invite(a,c,"scopa"),"Sfida riservata agli amici");var start=invite(a,b,"scacchi");var emitted=gameEvents.poll(3,TimeUnit.SECONDS);ok(emitted!=null&&s(emitted,"id").equals(s(start,"id")),"Invito 1v1 notificato all’amico via WSS");
            reject(()->game(c,"get","id",s(start,"id")),"Terzo account escluso dalla partita");reject(()->action(a,"accept",start),"Il mittente non accetta al posto dell’amico");var ready=action(b,"accept",start);reject(()->action(b,"move",ready,"move","e7e5"),"Turno avversario protetto");
            var req=obj("op","move","id",s(ready,"id"),"revision",l(ready,"revision"),"nonce",id(),"move","f2f3");var one=a.network.call("GAME",req);var replay=a.network.call("GAME",req);ok(l(one,"revision")==l(replay,"revision"),"Ritrasmissione della mossa idempotente");
            reject(()->action(a,"move",ready,"move","a2a3"),"Revisione obsoleta rifiutata");var r=action(b,"move",one,"move","e7e5");r=action(a,"move",r,"move","g2g4");r=action(b,"move",r,"move","d8h4");ok(s(r,"state").equals("done")&&s(o(r,"game"),"result").equals("Scacco matto"),"Scacco matto sincronizzato ai due client");
            var timed=action(b,"accept",invite(a,b,"scacchi"));try(var db=server.db.connection()){Database.exec(db,"UPDATE board_games SET deadline=? WHERE id=?",System.currentTimeMillis()-100,s(timed,"id"));}
            Thread.sleep(1300);ok(s(o(game(a,"get","id",s(timed,"id")),"game"),"result").startsWith("Tempo scaduto"),"Scadenza orologio calcolata dall’host");
            cards(a,b,"briscola");cards(a,b,"scopa");
            var stroke=obj("color",0,"width",4,"path",List.of(20,10,130,150));a.sendBlocking(cid,"ink",stroke,"",0);
            var ink=b.network.call("INK_READ",obj("conversationId",cid,"since",0));ok(a(ink,"items").size()==1&&b.crypto.decrypt(a(ink,"items").get(0).getAsJsonObject()).equals(stroke),"Tratto della lavagna decifrato dal secondo client");
            b.syncBlocking();ok(a(b.conversation(cid),"items").asList().stream().noneMatch(v->s(v.getAsJsonObject(),"kind").startsWith("ink")),"Lavagna separata dalla cronologia della chat");
            reject(()->c.network.call("INK_READ",obj("conversationId",cid,"since",0)),"Lavagna privata riservata ai membri");
            b.sendBlocking(cid,"ink_clear",obj("clear",true),"",0);ink=a.network.call("INK_READ",obj("conversationId",cid,"since",0));ok(l(ink,"clear")>0&&a(ink,"items").isEmpty(),"Cancellazione sincronizzata della lavagna");
            a.sendWithExpiry(cid,"text",obj("text","Messaggio a tempo"),"",0,System.currentTimeMillis()+1800);b.syncBlocking();ok(a(b.conversation(cid),"items").asList().stream().anyMatch(v->s(o(v.getAsJsonObject(),"content"),"text").equals("Messaggio a tempo")),"Messaggio a tempo visibile prima della scadenza");
            Thread.sleep(1900);b.syncBlocking();ok(a(b.conversation(cid),"items").asList().stream().noneMatch(v->s(o(v.getAsJsonObject(),"content"),"text").equals("Messaggio a tempo")),"Messaggio rimosso dalla conversazione alla scadenza");

        }System.out.println("COLLAUDO GIOCHI E STANZA "+total);
    }
}
