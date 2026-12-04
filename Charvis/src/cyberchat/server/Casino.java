package cyberchat.server;

import com.google.gson.*;
import java.sql.Connection;
import java.security.SecureRandom;
import java.util.*;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;

/** Single-round blackjack and roulette using only non-redeemable virtual coins.
 * All moves and wallet transfers execute within the server's database transaction. */
final class Casino {
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final Set<String> BETS=Set.of("rosso","nero","pari","dispari","1-18","19-36","zero");
    private static final Set<Integer> RED=Set.of(1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36);
    private Casino(){}
    private static String checkBet(JsonObject p){String bet=require(p,"bet",12);if(!BETS.contains(bet))throw new IllegalArgumentException("Puntata roulette non valida");return bet;}
    private static JsonObject table(Connection c,String table,String uid)throws Exception{
        JsonObject r=one(c,"SELECT * FROM casino_tables WHERE id=? AND (host=? OR guest=?)",table,uid,uid);
        if(r.isEmpty())throw new IllegalArgumentException("Tavolo non disponibile");return r;
    }
    private static void wallet(Connection c,String uid)throws Exception{
        if(exec(c,"INSERT INTO coin_wallets(user_id,balance) VALUES(?,100) ON CONFLICT DO NOTHING",uid)==1)
            exec(c,"INSERT INTO coin_ledger(user_id,reference,action,delta,created) VALUES(?,'welcome','grant',100,?)",uid,System.currentTimeMillis());
    }
    private static void move(Connection c,String uid,String table,String action,int delta)throws Exception{
        if(exec(c,"UPDATE coin_wallets SET balance=balance+? WHERE user_id=? AND balance+?>=0",delta,uid,delta)!=1)
            throw new IllegalArgumentException("Saldo monete insufficiente per iniziare la partita");
        exec(c,"INSERT INTO coin_ledger(user_id,reference,action,delta,created) VALUES(?,?,?,?,?)",uid,table,action,delta,System.currentTimeMillis());
    }
    private static ArrayList<String> deck(){
        ArrayList<String> result=new ArrayList<>();for(String suit:List.of("♠","♥","♦","♣"))for(String rank:List.of("A","2","3","4","5","6","7","8","9","10","J","Q","K"))result.add(rank+suit);
        Collections.shuffle(result,RANDOM);return result;
    }
    private static ArrayList<String> decode(String json){
        ArrayList<String> a=new ArrayList<>();for(JsonElement e:JsonParser.parseString(json).getAsJsonArray())a.add(e.getAsString());return a;
    }
    private static int score(List<String> hand){int n=0,aces=0;for(String card:hand){String rank=card.substring(0,card.length()-1);if(rank.equals("A")){aces++;n+=11;}else if(Set.of("J","Q","K").contains(rank))n+=10;else n+=Integer.parseInt(rank);}while(n>21&&aces>0){n-=10;aces--;}return n;}
    private static String next(List<String> deck){if(deck.isEmpty())throw new IllegalStateException("Mazzo terminato");return deck.remove(deck.size()-1);}
    private static JsonObject begin(Connection c,JsonObject row)throws Exception{
        String id=s(row,"id"),host=s(row,"host"),guest=s(row,"guest");int stake=(int)l(row,"stake");
        wallet(c,host);move(c,host,id,"stake",-stake);
        if(!guest.isEmpty()){wallet(c,guest);move(c,guest,id,"stake",-stake);}
        var deck=deck();var h=new ArrayList<String>();var g=new ArrayList<String>();var dealer=new ArrayList<String>();
        h.add(next(deck));dealer.add(next(deck));h.add(next(deck));dealer.add(next(deck));
        if(!guest.isEmpty()){g.add(next(deck));g.add(next(deck));}
        exec(c,"UPDATE casino_tables SET state='playing',host_cards=?,guest_cards=?,dealer_cards=?,deck=?,host_done=?,guest_done=? WHERE id=?",GSON.toJson(h),GSON.toJson(g),GSON.toJson(dealer),GSON.toJson(deck),score(h)==21?1:0,guest.isEmpty()||score(g)==21?1:0,id);
        JsonObject updated=one(c,"SELECT * FROM casino_tables WHERE id=?",id);
        if(l(updated,"host_done")==1&&l(updated,"guest_done")==1)finishBlackjack(c,updated);
        return one(c,"SELECT * FROM casino_tables WHERE id=?",id);
    }
    private static void finishBlackjack(Connection c,JsonObject row)throws Exception{
        String id=s(row,"id"),guest=s(row,"guest");int stake=(int)l(row,"stake");
        var dealer=decode(s(row,"dealer_cards"));var deck=decode(s(row,"deck"));
        while(score(dealer)<17)dealer.add(next(deck));
        int dealerValue=score(dealer);boolean dealerNatural=dealer.size()==2&&dealerValue==21;
        var hostCards=decode(s(row,"host_cards"));String host=s(row,"host");
        String hostState=settle(c,host,id,stake,hostCards,dealerValue,dealerNatural);
        String guestState="";
        if(!guest.isEmpty())guestState=settle(c,guest,id,stake,decode(s(row,"guest_cards")),dealerValue,dealerNatural);
        exec(c,"UPDATE casino_tables SET state='done',dealer_cards=?,deck=?,result_note=? WHERE id=?",GSON.toJson(dealer),GSON.toJson(deck),"Host: "+hostState+(guest.isEmpty()?"":" | Ospite: "+guestState),id);
    }
    private static String settle(Connection c,String uid,String id,int stake,List<String> hand,int dealer,boolean dealerNatural)throws Exception{
        int points=score(hand),payout=0;String result;
        if(points>21)result="sballato";
        else if(hand.size()==2&&points==21&&!dealerNatural){payout=stake*5/2;result="blackjack naturale";}
        else if(dealer>21||points>dealer){payout=stake*2;result="vittoria";}
        else if(points==dealer){payout=stake;result="pareggio";}
        else result="sconfitta";
        if(payout>0)move(c,uid,id,"win",payout);
        return result+" ("+points+" punti, +"+payout+" monete)";
    }
    private static boolean wins(int number,String bet){
        return switch(bet){case "rosso"->RED.contains(number);case "nero"->number!=0&&!RED.contains(number);case "pari"->number>0&&number%2==0;case "dispari"->number%2==1;case "1-18"->number>=1&&number<=18;case "19-36"->number>=19&&number<=36;case "zero"->number==0;default->false;};
    }
    private static String roulettePayout(Connection c,String uid,String id,String bet,int stake,int number)throws Exception{
        boolean won=wins(number,bet);int gain=won?stake*(bet.equals("zero")?36:2):0;
        if(gain>0)move(c,uid,id,"win",gain);
        return (won?"vittoria":"sconfitta")+" ("+bet+", +"+gain+" monete)";
    }
    static JsonObject handle(Connection c,String uid,String op,JsonObject p)throws Exception {
        if(op.equals("CASINO_HOME")){
            wallet(c,uid);
            return obj("balance",l(one(c,"SELECT balance FROM coin_wallets WHERE user_id=?",uid),"balance"),"tables",query(c,"SELECT id,kind,state,stake,host,guest,created FROM casino_tables WHERE host=? OR guest=? ORDER BY created DESC LIMIT 30",uid,uid));
        }
        if(op.equals("CASINO_CREATE")){
            String kind=require(p,"kind",12),guest=s(p,"guest"),nonce=require(p,"nonce",64);
            if(!Set.of("blackjack","roulette").contains(kind))throw new IllegalArgumentException("Gioco sconosciuto");
            JsonObject existing=one(c,"SELECT * FROM casino_tables WHERE host=? AND nonce=?",uid,nonce);
            if(!existing.isEmpty())return existing;
            int stake=Math.toIntExact(l(p,"stake"));if(stake<1||stake>25)throw new IllegalArgumentException("Punta tra 1 e 25 monete virtuali");
            wallet(c,uid);if(l(one(c,"SELECT balance FROM coin_wallets WHERE user_id=?",uid),"balance")<stake)throw new IllegalArgumentException("Saldo insufficiente");
            if(!guest.isEmpty()){if(uid.equals(guest))throw new IllegalArgumentException("Non puoi invitare te stesso");requireAccepted(c,uid,guest);wallet(c,guest);}
            String bet=kind.equals("roulette")?checkBet(p):"";String id=id();
            exec(c,"INSERT INTO casino_tables(id,kind,host,guest,stake,state,host_bet,created,nonce) VALUES(?,?,?,?,?,?,?,?,?)",id,kind,uid,guest,stake,guest.isEmpty()?(kind.equals("blackjack")?"playing":"ready"):"invited",bet,System.currentTimeMillis(),nonce);
            JsonObject row=one(c,"SELECT * FROM casino_tables WHERE id=?",id);
            return kind.equals("blackjack")&&guest.isEmpty()?begin(c,row):row;
        }
        String id=require(p,"table",64);
        JsonObject row=table(c,id,uid);String host=s(row,"host"),guest=s(row,"guest"),state=s(row,"state"),kind=s(row,"kind");
        if(op.equals("CASINO_INFO")){
            JsonObject visible=row.deepCopy();
            // Do not reveal the dealer's hidden card or undealt deck during a blackjack round.
            visible.remove("deck");
            if(kind.equals("blackjack")&&!state.equals("done")){
                var cards=decode(s(row,"dealer_cards"));if(cards.size()>1)visible.addProperty("dealer_cards",GSON.toJson(List.of(cards.get(0),"?")));
                if(!uid.equals(host))visible.addProperty("host_cards","[]");
                if(!uid.equals(guest))visible.addProperty("guest_cards","[]");
            }
            return visible;
        }
        if(op.equals("CASINO_CANCEL")){
            if(!Set.of("invited","ready").contains(state))throw new IllegalArgumentException("Questa partita è già iniziata");
            exec(c,"UPDATE casino_tables SET state='cancelled' WHERE id=?",id);
        }else if(op.equals("CASINO_ACCEPT")){
            if(!uid.equals(guest)||!state.equals("invited"))throw new IllegalArgumentException("Invito non disponibile");
            int stake=(int)l(row,"stake");wallet(c,uid);
            if(l(one(c,"SELECT balance FROM coin_wallets WHERE user_id=?",uid),"balance")<stake)throw new IllegalArgumentException("Saldo insufficiente");
            if(kind.equals("roulette")){exec(c,"UPDATE casino_tables SET state='ready',guest_bet=? WHERE id=?",checkBet(p),id);}
            else begin(c,row);
        }else if(op.equals("CASINO_SPIN")){
            if(!uid.equals(host)||!kind.equals("roulette")||!state.equals("ready"))throw new IllegalArgumentException("Ruota non disponibile");
            int stake=(int)l(row,"stake");wallet(c,host);move(c,host,id,"stake",-stake);
            if(!guest.isEmpty()){wallet(c,guest);move(c,guest,id,"stake",-stake);}
            int number=RANDOM.nextInt(37);
            String h=roulettePayout(c,host,id,s(row,"host_bet"),stake,number);
            String g=guest.isEmpty()?"":roulettePayout(c,guest,id,s(row,"guest_bet"),stake,number);
            exec(c,"UPDATE casino_tables SET state='done',result=?,result_note=? WHERE id=?",number,"Host: "+h+(guest.isEmpty()?"":" | Ospite: "+g),id);
        }else if(Set.of("CASINO_HIT","CASINO_STAND").contains(op)){
            if(!kind.equals("blackjack")||!state.equals("playing"))throw new IllegalArgumentException("Partita di blackjack non attiva");
            boolean mine=uid.equals(host);String field=mine?"host_cards":"guest_cards",done=mine?"host_done":"guest_done";
            if(l(row,done)!=0)throw new IllegalArgumentException("Hai già terminato la tua mano");
            var cards=decode(s(row,field));var deck=decode(s(row,"deck"));
            if(op.equals("CASINO_HIT"))cards.add(next(deck));
            boolean over=score(cards)>=21||op.equals("CASINO_STAND");
            exec(c,"UPDATE casino_tables SET "+field+"=?,deck=?,"+done+"=? WHERE id=?",GSON.toJson(cards),GSON.toJson(deck),over?1:0,id);
            JsonObject fresh=one(c,"SELECT * FROM casino_tables WHERE id=?",id);
            if(l(fresh,"host_done")==1&&l(fresh,"guest_done")==1)finishBlackjack(c,fresh);
        }else throw new IllegalArgumentException("Comando del gioco sconosciuto");
        return one(c,"SELECT * FROM casino_tables WHERE id=?",id);
    }
}
