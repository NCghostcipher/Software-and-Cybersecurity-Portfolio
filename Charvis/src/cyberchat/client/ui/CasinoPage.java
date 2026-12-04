package cyberchat.client.ui;

import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import java.awt.*;
import java.awt.geom.*;
import javax.swing.*;
import static cyberchat.common.Json.*;

/** Blackjack and European roulette. Shared virtual wallets, solo or invited friend. */
final class CasinoPage extends DeskPage {
    private static final String[] BETS={"rosso","nero","pari","dispari","1-18","19-36","zero"};
    private String mode="blackjack",table="";
    private boolean reloading;
    CasinoPage(ChatController app){super(app,"Sala monete");
        tools.add(Ui.button("Blackjack",()->selectMode("blackjack")));
        tools.add(Ui.button("Roulette",()->selectMode("roulette")));
        tools.add(Ui.button("Testa o croce",()->new CoinPage(app).open(this)));
        tools.add(Ui.button("Aggiorna tavoli / inviti",this::load));
    }
    private void selectMode(String newMode){mode=newMode;table="";load();}
    private String gameName(String k){return k.equals("blackjack")?"Blackjack":"Roulette europea";}
    private void quickSolo(){
        JsonObject data=obj("kind",mode,"stake",5,"guest","","nonce",id());
        if(mode.equals("roulette"))data.addProperty("bet","rosso");
        social("CASINO_CREATE",data,r->openTable(s(r,"id")));
    }
    @Override void load(){table="";clear("Sala monete · "+gameName(mode));
        social("CASINO_HOME",obj(),r->{
            addRow(card(Ui.title(l(r,"balance")+" monete virtuali",24),Ui.space(5),
                paragraph("Solo gioco locale: nessun deposito, prelievo o premio in denaro. Le partite vengono calcolate dal server.")));
            addRow(card(Ui.title("Inizia a giocare",18),Ui.space(8),
                paragraph("Premi il pulsante per una partita immediata da 5 monete, senza amici. Oppure personalizza la puntata più sotto."),Ui.space(10),
                Ui.primary(mode.equals("blackjack")?"Gioca subito a Blackjack":"Gira subito la Roulette",this::quickSolo)));
            var friend=friends(true,"");var stake=new JSpinner(new SpinnerNumberModel(5,1,25,1));
            var bet=new JComboBox<>(BETS);
            JPanel inputs=Ui.col(field("Con chi giochi?",friend),Ui.space(12),field("Puntata in monete (1–25)",stake));
            if(mode.equals("roulette")){inputs.add(Ui.space(12));inputs.add(field("La tua puntata",bet));}
            addRow(card(Ui.title("Nuova partita · "+gameName(mode),17),Ui.space(12),inputs,Ui.space(15),
                Ui.primary("Avvia partita personalizzata",()->{
                    Person selected=(Person)friend.getSelectedItem();String guest=selected==null?"":selected.id();
                    JsonObject data=obj("kind",mode,"stake",stake.getValue(),"guest",guest,"nonce",id());
                    if(mode.equals("roulette"))data.addProperty("bet",(String)bet.getSelectedItem());
                    social("CASINO_CREATE",data,answer->openTable(s(answer,"id")));
                })));
            addRow(Ui.title("Le tue partite",19));
            for(JsonElement e:a(r,"tables")){var t=e.getAsJsonObject();String id=s(t,"id"),other=s(t,"host").equals(app.userId)?s(t,"guest"):s(t,"host");
                addRow(Ui.button(gameName(s(t,"kind"))+" · "+(other.isEmpty()?"Solitaria":app.name(other))+" · "+stateName(s(t,"state"))+" · "+l(t,"stake")+" monete",()->openTable(id)));
            }
            if(a(r,"tables").isEmpty())addRow(paragraph("Nessuna partita creata. Puoi iniziare da solo o invitare un amico già aggiunto ai contatti."));
        });
    }
    private void openTable(String id){table=id;refreshTable();}
    private String cards(String json){
        try{StringBuilder out=new StringBuilder();for(JsonElement e:JsonParser.parseString(json).getAsJsonArray()){
            if(out.length()>0)out.append("    ");out.append(e.getAsString());
        }return out.length()==0?"Carte nascoste":out.toString();}catch(Exception ignored){return "Carte non disponibili";}
    }
    private void play(String action,JsonObject args){String selected=table;args.addProperty("table",selected);social(action,args,r->{if(table.equals(selected))refreshTable();});}
    private void refreshTable(){String id=table;social("CASINO_INFO",obj("table",id),r->{if(!table.equals(id))return;
        String kind=s(r,"kind"),state=s(r,"state"),host=s(r,"host"),guest=s(r,"guest");
        boolean mine=app.userId.equals(host);mode=kind;
        clear(gameName(kind)+" · "+l(r,"stake")+" monete");
        addRow(Ui.button("← Torna alla sala",this::load));
        addRow(Ui.title(gameName(kind)+" · "+stateName(state),21));
        addRow(paragraph("Tavolo: "+(guest.isEmpty()?"Solitaria":app.name(host)+" e "+app.name(guest))+
            ". Puntata individuale: "+l(r,"stake")+" monete virtuali."));
        if(state.equals("cancelled")){addRow(paragraph("Partita annullata; non sono state addebitate monete."));return;}
        if(kind.equals("roulette"))renderRoulette(r,mine,kind,state);
        else renderBlackjack(r,mine,state);
        if(state.equals("done")){
            addRow(card(Ui.title("Risultato",19),Ui.space(8),paragraph(s(r,"result_note"))));
            addRow(Ui.primary("Gioca ancora a "+gameName(kind),()->selectMode(kind)));
        }
    });}
    private void renderRoulette(JsonObject r,boolean mine,String kind,String state){
        addRow(card(Ui.title("Puntate",17),Ui.space(7),paragraph("Host: "+s(r,"host_bet")+
            (s(r,"guest").isEmpty()?"":" · Ospite: "+(s(r,"guest_bet").isEmpty()?"da scegliere":s(r,"guest_bet"))))));
        addRow(new RouletteWheel(state.equals("done")?(int)l(r,"result"):-1));
        if(state.equals("invited")){
            if(mine){addRow(paragraph("Invito inviato: attendi che l'amico scelga la sua puntata."));addRow(Ui.button("Annulla invito",()->play("CASINO_CANCEL",obj())));}
            else{var bet=new JComboBox<>(BETS);addRow(card(Ui.title("Accetta l'invito",17),Ui.space(8),field("Scegli la tua puntata",bet),Ui.space(8),
                Ui.primary("Accetta e partecipa",()->play("CASINO_ACCEPT",obj("bet",bet.getSelectedItem()))),Ui.space(6),Ui.button("Rifiuta",()->play("CASINO_CANCEL",obj()))));}
        }else if(state.equals("ready")){
            if(mine)addRow(Ui.primary("Gira la roulette",()->play("CASINO_SPIN",obj())));
            else addRow(paragraph("Puntata confermata. Aspetta che l'host giri la roulette."));
            addRow(paragraph("Rosso/nero, pari/dispari o metà tavolo pagano 2×. Zero paga 36×. Il numero 0 non è né pari, né rosso/nero."));
        }else if(state.equals("done")){
            int number=(int)l(r,"result");String color=number==0?"verde":java.util.Set.of(1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36).contains(number)?"rosso":"nero";
            addRow(card(Ui.title("È uscito il numero "+number,27),Ui.space(7),paragraph("Colore: "+color)));
        }
    }
    private void renderBlackjack(JsonObject r,boolean mine,String state){
        if(state.equals("invited")){
            addRow(paragraph(mine?"Invito inviato. La partita inizia quando l'amico accetta.":"Se accetti, entrambi riceverete le carte dal server."));
            if(!mine)addRow(Ui.primary("Accetta partita",()->play("CASINO_ACCEPT",obj())));
            addRow(Ui.button(mine?"Annulla invito":"Rifiuta invito",()->play("CASINO_CANCEL",obj())));
            return;
        }
        addRow(card(Ui.title("Banco",17),Ui.space(7),new CardsView(s(r,"dealer_cards"))));
        addRow(card(Ui.title("Le tue carte",17),Ui.space(7),new CardsView(s(r,mine?"host_cards":"guest_cards"))));
        if(!s(r,"guest").isEmpty()){
            addRow(paragraph("Altro giocatore: "+app.name(s(r,mine?"guest":"host"))+
                (state.equals("done")?" · "+cards(s(r,mine?"guest_cards":"host_cards")):" · carte coperte")));
        }
        if(state.equals("playing")){
            boolean finished=l(r,mine?"host_done":"guest_done")==1;
            if(!finished)addRow(Ui.row(12,Ui.primary("Carta",()->play("CASINO_HIT",obj())),Ui.button("Stai",()->play("CASINO_STAND",obj()))));
            else addRow(paragraph("Hai terminato la mano. In attesa dell'altro giocatore o del banco."));
        }
        addRow(paragraph("Regole: il banco pesca fino a 17; oltre 21 si sballa. Vittoria 2× la puntata, parità 1×, blackjack naturale 2,5× (arrotondato per difetto)."));
    }
    /** Painted cards are actual game state, not an image/mockup. */
    private static final class CardsView extends JPanel {
        private final java.util.List<String> cards=new java.util.ArrayList<>();
        CardsView(String encoded){
            setOpaque(false);
            try{for(JsonElement e:JsonParser.parseString(encoded).getAsJsonArray())cards.add(e.getAsString());}catch(Exception ignored){}
            setPreferredSize(new Dimension(Math.max(170,cards.size()*79+8),109));
            getAccessibleContext().setAccessibleName("Carte: "+String.join(", ",cards));
        }
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int x=4;for(String card:cards){
                boolean hidden=card.equals("?");
                g.setColor(hidden?new Color(0x6E465D):new Color(0xFAF8F3));g.fillRoundRect(x,5,68,94,12,12);
                g.setStroke(new BasicStroke(2));g.setColor(hidden?new Color(0xE0A8BA):new Color(0xC6C0B7));g.drawRoundRect(x,5,68,94,12,12);
                if(hidden){g.setColor(new Color(0xEAD3DD));g.setFont(new Font("SansSerif",Font.BOLD,30));g.drawString("?",x+24,63);}
                else{String suit=card.substring(card.length()-1),rank=card.substring(0,card.length()-1);
                    boolean red=suit.equals("♥")||suit.equals("♦");g.setColor(red?new Color(0xBF253A):new Color(0x23313D));
                    g.setFont(new Font("SansSerif",Font.BOLD,19));g.drawString(rank,x+8,29);
                    g.setFont(new Font("SansSerif",Font.PLAIN,28));g.drawString(suit,x+23,71);
                }
                x+=79;
            }g.dispose();
        }
    }
    /** European wheel with zero and alternating red/black/green slots. */
    private static final class RouletteWheel extends JPanel {
        private static final int[] ORDER={0,32,15,19,4,21,2,25,17,34,6,27,13,36,11,30,8,23,10,5,24,16,33,1,20,14,31,9,22,18,29,7,28,12,35,3,26};
        private static final java.util.Set<Integer> RED=java.util.Set.of(1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36);
        private final int picked;
        RouletteWheel(int picked){this.picked=picked;setOpaque(false);setPreferredSize(new Dimension(260,260));setMinimumSize(getPreferredSize());setMaximumSize(getPreferredSize());getAccessibleContext().setAccessibleName(picked<0?"Roulette europea pronta":"Roulette: numero "+picked);}
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int d=220,left=20,top=13;
            g.setColor(new Color(0xDCC9AB));g.fillOval(left-8,top-8,d+16,d+16);
            for(int i=0;i<ORDER.length;i++){
                int n=ORDER[i];double angle=90-i*360d/ORDER.length;
                g.setColor(n==0?new Color(0x208C65):RED.contains(n)?new Color(0xB93C51):new Color(0x242631));
                g.fill(new Arc2D.Double(left,top,d,d,angle,-360d/ORDER.length,Arc2D.PIE));
                if(n==picked){g.setColor(Color.WHITE);g.setStroke(new BasicStroke(2.4f));g.draw(new Arc2D.Double(left+2,top+2,d-4,d-4,angle,-360d/ORDER.length,Arc2D.PIE));}
            }
            g.setColor(new Color(0xEBD9B8));g.fillOval(left+51,top+51,d-102,d-102);
            g.setColor(new Color(0x24252A));g.fillOval(left+58,top+58,d-116,d-116);
            String text=picked<0?"GIRA":""+picked;g.setFont(new Font("SansSerif",Font.BOLD,picked<0?23:44));g.setColor(Color.WHITE);
            FontMetrics fm=g.getFontMetrics();g.drawString(text,left+d/2-fm.stringWidth(text)/2,top+d/2+fm.getAscent()/3);
            g.dispose();
        }
    }
    @Override void live(JsonObject e){
        if(!s(e,"type").equals("SOCIAL_CHANGED")||!s(e,"op").startsWith("CASINO_"))return;
        if(reloading||!isShowing())return;
        reloading=true;
        Timer t=new Timer(230,x->{reloading=false;if(table.isEmpty())load();else refreshTable();});t.setRepeats(false);t.start();
    }
}
