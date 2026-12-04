package cyberchat.games;

import com.google.gson.*;
import java.security.SecureRandom;
import java.util.*;
import static cyberchat.common.Json.*;

public final class ItalianCards {
    private static final SecureRandom RANDOM=new SecureRandom();
    public static final String[] SUITS={"denari","coppe","spade","bastoni"};
    private static final String[] RANKS={"Asso","Due","Tre","Quattro","Cinque","Sei","Sette","Fante","Cavallo","Re"};
    private static final int[] BRISCOLA={11,0,10,0,0,0,0,2,3,4}, PRIMIERA={16,12,13,14,15,18,21,10,10,10};
    private ItalianCards(){}
    public static String label(int id){return RANKS[id%10]+" di "+SUITS[id/10];}
    private static JsonArray arr(JsonObject g,String k){return g.getAsJsonArray(k);}
    private static int pop(JsonArray a){return a.remove(a.size()-1).getAsInt();}
    private static List<Integer> ints(JsonArray a){return a.asList().stream().map(JsonElement::getAsInt).toList();}
    private static void deal(JsonObject g){
        JsonArray deck=new JsonArray();List<Integer> cards=new ArrayList<>();for(int i=0;i<40;i++)cards.add(i);
        boolean scopa=s(g,"game").equals("scopa");
        do{Collections.shuffle(cards,RANDOM);}while(scopa&&cards.subList(36,40).stream().filter(c->c%10==9).count()>=3);
        cards.forEach(deck::add);g.add("deck",deck);
        for(String k:List.of("hand0","hand1","pile0","pile1","table"))g.add(k,new JsonArray());
        g.addProperty("lastTaker",-1);g.addProperty("sweeps0",0);g.addProperty("sweeps1",0);
        if(scopa)for(int i=0;i<4;i++)arr(g,"table").add(pop(deck));else g.addProperty("trump",deck.get(0).getAsInt());
        hands(g);g.addProperty("turn",1-l(g,"dealer"));g.addProperty("round",l(g,"round")+1);
    }
    private static void hands(JsonObject g){
        int first=1-(int)l(g,"dealer");for(int i=0;i<3;i++)for(int p:new int[]{first,1-first})arr(g,"hand"+p).add(pop(arr(g,"deck")));
    }
    public static JsonObject initial(String kind){JsonObject g=obj("game",kind,"dealer",1,"round",0,"score0",0,"score1",0,"result","","last","");deal(g);return g;}
    public static List<List<Integer>> captures(int card,List<Integer> table){
        int rank=card%10+1;List<List<Integer>> out=new ArrayList<>();
        for(int c:table)if(c%10+1==rank)out.add(List.of(c));
        if(out.isEmpty())sums(table,0,rank,new ArrayList<>(),out);return out;
    }
    private static void sums(List<Integer> t,int start,int remaining,List<Integer> used,List<List<Integer>> out){
        if(remaining==0){out.add(List.copyOf(used));return;}
        for(int i=start;i<t.size();i++){int c=t.get(i),rank=c%10+1;if(rank>remaining)continue;used.add(c);sums(t,i+1,remaining-rank,used,out);used.remove(used.size()-1);}
    }
    public static int trick(int lead,int reply,int trump){int a=lead%10,b=reply%10;if(lead/10!=reply/10)return reply/10==trump/10?1:0;return BRISCOLA[b]>BRISCOLA[a]||BRISCOLA[b]==BRISCOLA[a]&&b>a?1:0;}
    public static int[] scopaPoints(List<Integer> a,List<Integer> b,int sweepsA,int sweepsB){
        int[] score={sweepsA,sweepsB};award(score,a.size(),b.size());
        award(score,(int)a.stream().filter(c->c<10).count(),(int)b.stream().filter(c->c<10).count());
        if(a.contains(6))score[0]++;else if(b.contains(6))score[1]++;
        award(score,prime(a),prime(b));return score;
    }
    private static void award(int[] score,int a,int b){if(a!=b)score[a>b?0:1]++;}
    private static int prime(List<Integer> cards){int[] best=new int[4];for(int c:cards)best[c/10]=Math.max(best[c/10],PRIMIERA[c%10]);return Arrays.stream(best).min().orElse(0)==0?0:Arrays.stream(best).sum();}
    public static void play(JsonObject g,int p,int card,List<Integer> take){
        if(!s(g,"result").isEmpty()||p!=l(g,"turn")||card<0||card>=40)throw new IllegalArgumentException("Attendi il tuo turno");
        JsonArray hand=arr(g,"hand"+p),table=arr(g,"table"),deck=arr(g,"deck");
        if(!ints(hand).contains(card))throw new IllegalArgumentException("Scegli una carta della tua mano");
        boolean scopa=s(g,"game").equals("scopa");int next=1-p;
        boolean finalCard=deck.isEmpty()&&hand.size()==1&&arr(g,"hand"+(1-p)).isEmpty();
        String log=label(card);
        if(scopa){
            List<List<Integer>> options=captures(card,ints(table));Set<Integer> selection=new HashSet<>(take);
            if(selection.size()!=take.size()||(options.isEmpty()?!take.isEmpty():options.stream().noneMatch(o->o.size()==selection.size()&&selection.containsAll(o))))throw new IllegalArgumentException("Scegli una delle prese consentite");
            if(take.isEmpty())table.add(card);else{
                JsonArray pile=arr(g,"pile"+p);pile.add(card);
                for(int c:take){table.remove(new JsonPrimitive(c));pile.add(c);}g.addProperty("lastTaker",p);
                log+=" · presa di "+take.size()+" carte";
                if(table.isEmpty()&&!finalCard){g.addProperty("sweeps"+p,l(g,"sweeps"+p)+1);log+=" · Scopa!";}
            }
        }else{
            if(!take.isEmpty())throw new IllegalArgumentException("La presa a Briscola è automatica");
            if(table.isEmpty())table.add(card);else{
                int first=table.remove(0).getAsInt();int winner=trick(first,card,(int)l(g,"trump"))==0?1-p:p;
                arr(g,"pile"+winner).add(first);arr(g,"pile"+winner).add(card);g.addProperty("lastTaker",winner);next=winner;log=label(first)+" + "+label(card)+" · presa al giocatore "+(winner+1);
                if(!deck.isEmpty()){arr(g,"hand"+winner).add(pop(deck));arr(g,"hand"+(1-winner)).add(pop(deck));}
            }
        }
        hand.remove(new JsonPrimitive(card));g.addProperty("last",log);g.addProperty("turn",next);
        if(arr(g,"hand0").size()+arr(g,"hand1").size()!=0)return;
        if(scopa&&!deck.isEmpty()){hands(g);return;}
        if(scopa){
            int owner=(int)l(g,"lastTaker");
            if(owner>=0){arr(g,"pile"+owner).addAll(table);g.add("table",new JsonArray());}
            int[] points=scopaPoints(ints(arr(g,"pile0")),ints(arr(g,"pile1")),(int)l(g,"sweeps0"),(int)l(g,"sweeps1"));
            for(int i=0;i<2;i++)g.addProperty("score"+i,l(g,"score"+i)+points[i]);
            g.addProperty("lastRound","Mano "+l(g,"round")+" · "+points[0]+" a "+points[1]);
            if(Math.max(l(g,"score0"),l(g,"score1"))<11||l(g,"score0")==l(g,"score1")){g.addProperty("dealer",1-l(g,"dealer"));deal(g);return;}
        }else for(int i=0;i<2;i++)g.addProperty("score"+i,ints(arr(g,"pile"+i)).stream().mapToInt(c->BRISCOLA[c%10]).sum());
        long a=l(g,"score0"),b=l(g,"score1");Chess.end(g,a==b?-1:a>b?0:1,"Punteggio finale "+a+" a "+b);
    }
    public static JsonObject view(JsonObject g,int p){
        JsonObject out=g.deepCopy();for(String k:List.of("deck","pile0","pile1","hand0","hand1"))out.remove(k);
        out.add("hand",arr(g,"hand"+p).deepCopy());out.addProperty("otherCards",arr(g,"hand"+(1-p)).size());out.addProperty("remaining",arr(g,"deck").size());
        if(s(g,"game").equals("briscola"))for(int i=0;i<2;i++)out.addProperty("score"+i,ints(arr(g,"pile"+i)).stream().mapToInt(c->BRISCOLA[c%10]).sum());
        if(s(g,"game").equals("scopa")){JsonObject options=obj();for(int card:ints(arr(g,"hand"+p)))options.add(""+card,GSON.toJsonTree(captures(card,ints(arr(g,"table")))));out.add("captures",options);}
        return out;
    }
}
