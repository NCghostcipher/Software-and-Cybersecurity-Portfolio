package cyberchat.games;

import com.google.gson.*;
import java.util.*;
import static cyberchat.common.Json.*;

/** a1 is square zero. A move is UCI, e.g. e2e4 or a7a8n. */
public final class Chess {
    private static final String START="RNBQKBNRPPPPPPPP"+".".repeat(32)+"pppppppprnbqkbnr";
    private Chess(){}
    public static int square(String id){if(id==null||!id.matches("[a-h][1-8]"))return -1;return id.charAt(0)-'a'+8*(id.charAt(1)-'1');}
    public static String name(int n){return ""+(char)('a'+n%8)+(char)('1'+n/8);}
    public static JsonObject initial(){JsonObject g=obj("board",START,"turn",0,"castle","KQkq","ep",-1,"half",0,"result","","last","");g.add("history",new JsonArray());a(g,"history").add(key(g));return g;}
    private static boolean white(char c){return c>='A'&&c<='Z';}
    private static int sign(int x){return Integer.signum(x);}
    private static boolean attacks(String b,int from,int to){
        if(from==to)return false;int dx=to%8-from%8,dy=to/8-from/8,ax=Math.abs(dx),ay=Math.abs(dy);char ch=b.charAt(from);
        switch(Character.toLowerCase(ch)){
            case 'p':return ax==1&&dy==(white(ch)?1:-1);
            case 'n':return ax*ay==2;
            case 'k':return ax<=1&&ay<=1;
            case 'b':if(ax!=ay)return false;break;
            case 'r':if(dx!=0&&dy!=0)return false;break;
            case 'q':if(dx!=0&&dy!=0&&ax!=ay)return false;break;
            default:return false;
        }
        int step=sign(dx)+8*sign(dy);
        for(int s=from+step;s!=to;s+=step)if(b.charAt(s)!='.')return false;
        return true;
    }
    private static boolean threatened(String b,int square,boolean byWhite){for(int i=0;i<64;i++)if(b.charAt(i)!='.'&&white(b.charAt(i))==byWhite&&attacks(b,i,square))return true;return false;}
    public static boolean check(JsonObject g){String b=s(g,"board");boolean w=l(g,"turn")==0;return threatened(b,b.indexOf(w?'K':'k'),!w);}
    private static String moved(JsonObject g,int f,int t,char promotion){
        String board=s(g,"board");char[] b=board.toCharArray();char ch=b[f], dest=b[t];boolean w=white(ch);
        if(Character.toLowerCase(ch)=='p'&&f%8!=t%8&&dest=='.')b[t+(w?-8:8)]='.';
        if(Character.toLowerCase(ch)=='k'&&Math.abs(t-f)==2){boolean ks=t>f;b[f+(ks?1:-1)]=w?'R':'r';b[f+(ks?3:-4)]='.';}
        b[f]='.';b[t]=promotion==0?ch:w?Character.toUpperCase(promotion):promotion;return new String(b);
    }
    private static boolean legal(JsonObject g,int f,int t){
        if(f==t)return false;String b=s(g,"board");char ch=b.charAt(f),d=b.charAt(t);boolean w=l(g,"turn")==0;
        if(ch=='.'||white(ch)!=w||d!='.'&&(white(d)==w||Character.toLowerCase(d)=='k'))return false;
        int dx=t%8-f%8,dy=t/8-f/8,step=w?1:-1;char p=Character.toLowerCase(ch);
        if(p=='p'){
            if(dx==0){if(d!='.'||!(dy==step||dy==step*2&&f/8==(w?1:6)&&b.charAt(f+step*8)=='.'))return false;}
            else if(!(Math.abs(dx)==1&&dy==step&&(d!='.'||t==l(g,"ep")&&b.charAt(t-8*step)==(w?'p':'P'))))return false;
        }else if(p=='k'&&dy==0&&Math.abs(dx)==2){
            if(f!=(w?4:60))return false;boolean ks=dx>0;char right=w?(ks?'K':'Q'):(ks?'k':'q');int dir=ks?1:-1;
            if(s(g,"castle").indexOf(right)<0||b.charAt(f+(ks?3:-4))!=(w?'R':'r')||b.charAt(f+dir)!='.'||d!='.'||!ks&&b.charAt(f-3)!='.')return false;
            if(threatened(b,f,!w)||threatened(moved(g,f,f+dir,(char)0),f+dir,!w))return false;
        }else if(!attacks(b,f,t))return false;
        String next=moved(g,f,t,(char)0);return !threatened(next,next.indexOf(w?'K':'k'),!w);
    }
    public static List<String> moves(JsonObject g){
        List<String> result=new ArrayList<>();String b=s(g,"board");boolean w=l(g,"turn")==0;
        for(int f=0;f<64;f++)if(b.charAt(f)!='.'&&white(b.charAt(f))==w)for(int t=0;t<64;t++)if(legal(g,f,t)){
            String m=name(f)+name(t);if(Character.toLowerCase(b.charAt(f))=='p'&&(t/8==0||t/8==7))for(char p:"qrbn".toCharArray())result.add(m+p);else result.add(m);
        }return result;
    }
    private static String key(JsonObject g){
        int ep=(int)l(g,"ep");if(ep>=0){
            int step=l(g,"turn")==0?8:-8;char pawn=step==8?'P':'p';boolean usable=false;
            for(int side:new int[]{-1,1}){int f=ep-step+side;if(f>=0&&f<64&&Math.abs(f%8-ep%8)==1&&s(g,"board").charAt(f)==pawn&&legal(g,f,ep))usable=true;}
            if(!usable)ep=-1;
        }return s(g,"board")+"/"+l(g,"turn")+"/"+s(g,"castle")+"/"+ep;
    }
    public static boolean noMatingMaterial(String board,boolean side){
        int own=0;char last=0;boolean bishopsOnly=true;int color=-1;boolean oppositeResources=false;
        for(int i=0;i<64;i++){
            char c=board.charAt(i),p=Character.toLowerCase(c);if(c=='.'||p=='k')continue;
            if(white(c)==side){own++;last=p;}else oppositeResources=true;
            if(p!='b')bishopsOnly=false;else{int square=(i%8+i/8)%2;if(color!=-1&&color!=square)bishopsOnly=false;color=square;}
        }return own==0||bishopsOnly||own==1&&(last=='b'||last=='n')&&!oppositeResources;
    }
    public static int repeats(JsonObject g){String key=key(g);int n=0;for(var item:a(g,"history"))if(item.getAsString().equals(key))n++;return n;}
    public static void play(JsonObject g,String move){
        if(!s(g,"result").isEmpty())throw new IllegalArgumentException("Partita conclusa");
        if(!move.matches("[a-h][1-8][a-h][1-8][qrbn]?"))throw new IllegalArgumentException("Mossa non valida");
        int f=square(move.substring(0,2)),t=square(move.substring(2,4));String b=s(g,"board");char p=b.charAt(f);boolean promotion=Character.toLowerCase(p)=='p'&&(t/8==0||t/8==7);
        if((move.length()==5)!=promotion||!legal(g,f,t))throw new IllegalArgumentException("Mossa illegale");
        String rights=s(g,"castle");
        if(p=='K')rights=rights.replace("K","").replace("Q","");if(p=='k')rights=rights.replace("k","").replace("q","");
        int[] corner={0,7,56,63};String[] keys={"Q","K","q","k"};
        for(int i=0;i<4;i++)if(f==corner[i]||t==corner[i])rights=rights.replace(keys[i],"");
        int turn=(int)l(g,"turn");boolean reset=Character.toLowerCase(p)=='p'||b.charAt(t)!='.';
        if(reset||!rights.equals(s(g,"castle")))g.add("history",new JsonArray());
        g.addProperty("half",reset?0:l(g,"half")+1);g.addProperty("castle",rights);g.addProperty("last",move);
        g.addProperty("ep",Character.toLowerCase(p)=='p'&&Math.abs(t-f)==16?(f+t)/2:-1);
        String next=moved(g,f,t,promotion?move.charAt(4):0);g.addProperty("board",next);g.addProperty("turn",1-turn);a(g,"history").add(key(g));
        if(moves(g).isEmpty())end(g,check(g)?turn:-1,check(g)?"Scacco matto":"Stallo");
        else if(noMatingMaterial(next,true)&&noMatingMaterial(next,false))end(g,-1,"Materiale insufficiente");
        else if(repeats(g)>=5||l(g,"half")>=150)end(g,-1,"Patta automatica");
    }
    public static void end(JsonObject g,int winner,String reason){g.addProperty("winner",winner);g.addProperty("result",reason);}
    public static JsonObject view(JsonObject g){var v=g.deepCopy();v.remove("history");v.addProperty("check",check(g));v.addProperty("claim",repeats(g)>=3||l(g,"half")>=100);v.add("moves",GSON.toJsonTree(s(g,"result").isEmpty()?moves(g):List.of()));return v;}
}
