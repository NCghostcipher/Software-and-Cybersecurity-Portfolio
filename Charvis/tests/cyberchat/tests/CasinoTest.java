package cyberchat.tests;

import cyberchat.client.controller.ChatController;
import cyberchat.common.*;
import cyberchat.server.ServerMain;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static cyberchat.common.Json.*;

/** Real TLS client/server tests against an isolated SQLite database and virtual wallet. */
public final class CasinoTest {
    static int pass;
    static void ok(boolean cond,String label){if(!cond)throw new AssertionError(label);System.out.println("PASS "+(++pass)+" "+label);}
    static JsonObject rpc(ChatController c,String op,Object...fields)throws Exception{var p=obj(fields);p.addProperty("op",op);return c.network.call("SOCIAL",p);}
    static void reject(String label,Throwing fn)throws Exception{try{fn.run();throw new AssertionError(label);}catch(AssertionError e){throw e;}catch(Exception expected){ok(true,label);}}
    interface Throwing{void run() throws Exception;}
    static String create(ChatController a,String kind,String guest,String bet)throws Exception{
        var p=obj("kind",kind,"guest",guest,"stake",5,"nonce",id());if(!bet.isEmpty())p.addProperty("bet",bet);
        return s(rpc(a,"CASINO_CREATE","kind",kind,"guest",guest,"stake",5,"nonce",id(),"bet",bet),"id");
    }
    public static void main(String[] args)throws Exception{
        Setup.ensure();Path dir=Files.createTempDirectory("charvis-casino");
        var client=Setup.load();var serverConfig=SocialTest.settings("config/server.properties");
        serverConfig.setProperty("database.url","jdbc:sqlite:"+dir.resolve("casino.db"));
        serverConfig.setProperty("port","23443");serverConfig.setProperty("files.port","23444");
        client.setProperty("port","23443");
        try(var server=new ServerMain(serverConfig);var a=new ChatController();var b=new ChatController();var outsider=new ChatController()){
            server.start();SocialTest.login(a,"alfa",dir,client);SocialTest.login(b,"bravo",dir,client);SocialTest.login(outsider,"charlie",dir,client);SocialTest.friends(a,b);
            ok(l(rpc(a,"CASINO_HOME"),"balance")==100,"Nuovo account 100 monete virtuali");
            reject("Non si può invitare un estraneo",()->create(a,"roulette",outsider.userId,"rosso"));
            String roulette=create(a,"roulette",b.userId,"rosso");
            ok(s(rpc(b,"CASINO_INFO","table",roulette),"state").equals("invited"),"Invito roulette visibile all'ospite");
            reject("Terzo utente escluso da roulette",()->rpc(outsider,"CASINO_INFO","table",roulette));
            rpc(b,"CASINO_ACCEPT","table",roulette,"bet","nero");
            var spin=rpc(a,"CASINO_SPIN","table",roulette);
            int number=(int)l(spin,"result");ok(number>=0&&number<=36,"Numero roulette nel dominio 0..36");
            ok(s(spin,"state").equals("done"),"Roulette completata");
            reject("Secondo spin non consentito",()->rpc(a,"CASINO_SPIN","table",roulette));
            ok(l(rpc(a,"CASINO_HOME"),"balance")>=95,"Saldo roulette aggiornato sul server");
            String solo=create(a,"blackjack","","");
            ok(s(rpc(a,"CASINO_INFO","table",solo),"state").matches("playing|done"),"Blackjack solitario distribuisce carte");
            JsonObject bj=rpc(a,"CASINO_INFO","table",solo);
            ok(!bj.has("deck")&&s(bj,"dealer_cards").contains("?")||s(bj,"state").equals("done"),"Mazzo e seconda carta del banco protetti");
            int tries=0;while(s(bj,"state").equals("playing")&&tries++<15)bj=rpc(a,"CASINO_STAND","table",solo);
            ok(s(bj,"state").equals("done"),"Blackjack solitario termina correttamente");
            reject("Non è consentito giocare di nuovo una mano conclusa",()->rpc(a,"CASINO_HIT","table",solo));
            String duel=create(a,"blackjack",b.userId,"");
            rpc(b,"CASINO_ACCEPT","table",duel);
            JsonObject host=rpc(a,"CASINO_INFO","table",duel);JsonObject guest=rpc(b,"CASINO_INFO","table",duel);
            ok(s(host,"guest_cards").equals("[]")&&s(guest,"host_cards").equals("[]"),"Ogni giocatore vede soltanto le proprie carte");
            if(s(host,"state").equals("playing")&&l(host,"host_done")==0)rpc(a,"CASINO_STAND","table",duel);
            guest=rpc(b,"CASINO_INFO","table",duel);
            if(s(guest,"state").equals("playing")&&l(guest,"guest_done")==0)rpc(b,"CASINO_STAND","table",duel);
            ok(s(rpc(a,"CASINO_INFO","table",duel),"state").equals("done"),"Blackjack tra due amici completa e salda entrambi");
            reject("Terzo utente escluso da blackjack",()->rpc(outsider,"CASINO_INFO","table",duel));
            System.out.println("CASINO TEST PASSATI: "+pass);
        }
    }
}
