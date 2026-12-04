package cyberchat.client.ui;

import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import cyberchat.games.ItalianCards;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import static cyberchat.common.Json.*;

final class GamePage extends DeskPage {
    private final String opponent;
    private String current="",from="";
    private JsonObject match=obj();
    private final JLabel clocks=Ui.label("",15,Theme.TEXT);
    private long clockOffset;
    private final javax.swing.Timer timer=new javax.swing.Timer(250,e->clock());
    GamePage(ChatController app,String opponent){super(app,"Giochi da tavolo");this.opponent=opponent;
        tools.add(Ui.button("Le mie partite",this::lobby));
        tools.add(Ui.primary("Gioca contro il computer",()->new SoloGamePage(app,"scacchi").open(this)));
    }
    void load(){lobby();}
    public void removeNotify(){timer.stop();super.removeNotify();}
    void live(JsonObject e){if(s(e,"type").equals("SOCIAL_CHANGED")&&s(e,"op").equals("CONTACT")){if(current.isEmpty())lobby();else game(current);return;}if(!s(e,"type").equals("game_updated"))return;if(current.isEmpty())refreshList();else if(current.equals(s(e,"id"))&&l(e,"revision")>l(match,"revision"))game(current);}
    private JPanel games;
    private void lobby(){
        current="";match=obj();from="";timer.stop();clear("Giochi da tavolo");var friend=friends(false,opponent);
        var kind=new JComboBox<>(new String[]{"Scacchi","Scopa","Briscola"});var length=new JComboBox<>(new Integer[]{3,5,10,15});length.setSelectedItem(5);
        var time=field("Minuti per giocatore",length);kind.addActionListener(e->time.setVisible(kind.getSelectedIndex()==0));
        var create=Ui.primary("Invita alla partita",()->{
            var person=(Person)friend.getSelectedItem();if(person==null){status.setText("Aggiungi un amico per invitarlo.");return;}
            rpc("GAME",obj("op","invite","guest",person.id(),"kind",kind.getSelectedItem().toString().toLowerCase(Locale.ROOT),"minutes",length.getSelectedItem(),"nonce",id()),r->game(s(r,"id")));
        });
        addRow(card(Ui.title("Gioca subito, anche senza amici",19),Ui.space(8),
            paragraph("Scacchi, scopa e briscola funzionano anche da soli contro il computer. Nessun invito necessario."),Ui.space(8),
            Ui.row(8,Ui.primary("Scacchi vs PC",()->new SoloGamePage(app,"scacchi").open(this)),
                     Ui.button("Scopa vs PC",()->new SoloGamePage(app,"scopa").open(this)),
                     Ui.button("Briscola vs PC",()->new SoloGamePage(app,"briscola").open(this)))));
        addRow(card(Ui.title("Sfida un amico",20),Ui.space(8),Ui.row(10,field("Amico",friend),field("Gioco",kind),time),Ui.space(10),create));
        if(friend.getItemCount()==0)addRow(paragraph("Non hai ancora amici accettati: puoi giocare subito contro il computer oppure aggiungere uno degli account demo dai contatti."));
        addRow(Ui.title("Inviti e partite",18));games=Ui.col();addRow(games);refreshList();
    }
    private void refreshList(){rpc("GAME",obj("op","list"),r->{games.removeAll();for(var v:a(r,"items")){
        var g=v.getAsJsonObject();boolean host=s(g,"host").equals(app.userId);String label=title(s(g,"kind"))+" con "+s(g,host?"guest_name":"host_name")+" · "+stateName(s(g,"state"));
        games.add(Ui.button(label,()->game(s(g,"id"))));games.add(Ui.space(6));}
        if(a(r,"items").isEmpty())games.add(Ui.label("Gli inviti ricevuti e inviati appariranno qui.",14,Theme.MUTED));games.revalidate();games.repaint();});}
    static String title(String v){return v.isEmpty()?"Partita":Character.toUpperCase(v.charAt(0))+v.substring(1);}
    private void game(String id){current=id;rpc("GAME",obj("op","get","id",id),r->{
        if(!id.equals(current)||s(match,"id").equals(id)&&l(r,"revision")<l(match,"revision"))return;render(r);
    });}
    void render(JsonObject r){
        if(!s(r,"id").equals(current))current=s(r,"id");
        match=r;from="";timer.stop();String type=s(r,"kind"),state=s(r,"state");int seat=(int)l(r,"seat");
        clear(title(type)+" · "+app.name(s(r,seat==0?"guest":"host")));
        if(state.equals("invited")){addRow(card(Ui.title(seat==1?"Hai ricevuto una sfida":"Invito inviato",19),Ui.space(8),Ui.label(seat==1?"Accetta per iniziare la partita.":"La partita inizierà quando il tuo amico accetta.",14,Theme.MUTED),
             Ui.space(12),seat==1?Ui.row(6,Ui.primary("Accetta",()->act("accept",obj())),Ui.button("Rifiuta",()->act("cancel",obj()))):Ui.button("Annulla invito",()->act("cancel",obj()))));return;}
        JsonObject g=o(r,"game");if(state.equals("cancelled")){addRow(Ui.title("Partita annullata",20));return;}
        boolean playing=state.equals("playing"),mine=l(g,"turn")==seat;
        addRow(Ui.title(playing?(mine?"Tocca a te":"Turno dell’avversario"):(l(g,"winner")<0?"Patta":l(g,"winner")==seat?"Hai vinto":"Ha vinto l’avversario"),20));
        if(!playing)addRow(paragraph(s(g,"result")));
        if(type.equals("scacchi")){clockOffset=l(r,"serverTime")-System.currentTimeMillis();clock();addRow(clocks);if(playing)timer.start();chess(g,playing&&mine,seat);}
        else cards(g,playing&&mine,seat,type);
        if(!s(g,"last").isEmpty())addRow(paragraph("Ultima mossa · "+s(g,"last")));
        if(playing){var actions=Ui.row(6,Ui.button("Abbandona",()->{if(JOptionPane.showConfirmDialog(this,"Vuoi concedere la partita?","Abbandona",JOptionPane.YES_NO_OPTION)==0)act("resign",obj());}));if(type.equals("scacchi")&&mine&&b(g,"claim"))actions.add(Ui.button("Richiedi patta",()->act("draw",obj())));addRow(actions);}
    }
    private void act(String op,JsonObject p){p.addProperty("op",op);p.addProperty("id",current);p.addProperty("revision",l(match,"revision"));p.addProperty("nonce",id());rpc("GAME",p,this::render);}
    private void clock(){
        var g=o(match,"game");if(!g.has("clock0"))return;long elapsed=s(match,"state").equals("playing")?Math.max(0,System.currentTimeMillis()+clockOffset-l(g,"tick")):0;
        long w=Math.max(0,l(g,"clock0")-(l(g,"turn")==0?elapsed:0)),b=Math.max(0,l(g,"clock1")-(l(g,"turn")==1?elapsed:0));clocks.setText("Bianco  "+fmt(w)+"      Nero  "+fmt(b)+(b(g,"check")?"      Scacco":""));
    }
    static String fmt(long ms){long sec=(ms+999)/1000;return "%d:%02d".formatted(sec/60,sec%60);}
    private static final String PIECES="KQRBNPkqrbnp",GLYPHS="♔♕♖♗♘♙♚♛♜♝♞♟";
    private static String square(int index){return ""+(char)('a'+(index%8))+(index/8+1);}
    private void chess(JsonObject g,boolean mine,int seat){
        var board=new JPanel(new GridLayout(8,8,1,1));List<String> legal=strings(a(g,"moves"));String position=s(g,"board");JButton[] squares=new JButton[64];
        for(int row=0;row<8;row++)for(int col=0;col<8;col++){
            int index=seat==0?(7-row)*8+col:row*8+7-col;String sq=square(index);char piece=position.charAt(index);int pi=PIECES.indexOf(piece);
            String desc=pi<0?"vuota":new String[]{"re","donna","torre","alfiere","cavallo","pedone"}[pi%6]+(pi<6?" bianco":" nero");
            var b=new JButton(pi<0?"·":String.valueOf(GLYPHS.charAt(pi)));b.setMargin(new Insets(0,0,0,0));b.setFont(new Font(Font.DIALOG,Font.PLAIN,30));b.setPreferredSize(new Dimension(49,46));
            b.putClientProperty("JButton.buttonType","square");b.setBackground((row+col)%2==0?new Color(0xF6D9CE):new Color(0xBE8398));b.setForeground(new Color(0x23121B));b.setOpaque(true);
            b.setToolTipText(sq+" · "+desc);b.getAccessibleContext().setAccessibleName(b.getToolTipText());squares[row*8+col]=b;
            int idx=row*8+col;for(String key:new String[]{"LEFT","RIGHT","UP","DOWN"}){int delta=switch(key){case "LEFT"->-1;case "RIGHT"->1;case "UP"->-8;default->8;};
                b.getInputMap().put(KeyStroke.getKeyStroke(key),key);b.getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){squares[Math.floorMod(idx+delta,64)].requestFocusInWindow();}});}
            b.addActionListener(e->{if(!mine){status.setText("Attendi il tuo turno.");return;}
                List<String> possible=from.isEmpty()?List.of():legal.stream().filter(m->m.startsWith(from+sq)).toList();
                if(!possible.isEmpty()){String move=possible.get(0);if(possible.size()>1){String[] opts={"Donna","Torre","Alfiere","Cavallo"};Object choice=JOptionPane.showInputDialog(this,"Promuovi il pedone a","Promozione",JOptionPane.PLAIN_MESSAGE,null,opts,opts[0]);if(choice==null)return;move=from+sq+"qrbn".charAt(List.of(opts).indexOf(choice));}act("move",obj("move",move));return;}
                var dest=legal.stream().filter(m->m.startsWith(sq)).map(v->v.substring(2,4)).distinct().toList();from=dest.isEmpty()?"":sq;
                for(var cell:squares){boolean mark=dest.contains(cell.getToolTipText().substring(0,2))||cell==b&&!from.isEmpty();cell.setBorder(mark?BorderFactory.createLineBorder(new Color(0x41213A),4):UIManager.getBorder("Button.border"));}
                status.setText(dest.isEmpty()?"Seleziona un pezzo con una mossa disponibile.":sq+" · destinazioni "+String.join(", ",dest));
            });board.add(b);
        }
        var guide=Ui.col(Ui.title(seat==0?"Giochi con il bianco":"Giochi con il nero",17),Ui.space(10),Ui.label("Scegli un pezzo per vedere",14,Theme.MUTED),Ui.label("le destinazioni disponibili.",14,Theme.MUTED),Ui.space(14),Ui.label("Tastiera",14,Theme.CYAN),Ui.label("Frecce per muoverti,",14,Theme.MUTED),Ui.label("spazio per selezionare.",14,Theme.MUTED));addRow(Ui.row(16,board,guide));
    }
    private static String describe(JsonArray cards){return String.join(", ",cards.asList().stream().map(c->ItalianCards.label(c.getAsInt())).toList());}
    private void cards(JsonObject g,boolean mine,int seat,String type){
        addRow(card(Ui.title("Tavolo",18),Ui.space(6),paragraph(a(g,"table").isEmpty()?"Nessuna carta sul tavolo":describe(a(g,"table"))),Ui.space(6),Ui.label("Mazzo "+l(g,"remaining")+" · Avversario "+l(g,"otherCards")+" carte",14,Theme.MUTED)));
        String score="Punti · Tu "+l(g,"score"+seat)+"  /  Avversario "+l(g,"score"+(1-seat));
        addRow(paragraph(score+(type.equals("briscola")?"     Briscola · "+ItalianCards.label((int)l(g,"trump")):"     Mano "+l(g,"round")+" · Scope "+l(g,"sweeps"+seat))));
        if(!s(g,"lastRound").isBlank())addRow(paragraph(s(g,"lastRound")));addRow(Ui.title("La tua mano",17));
        var hand=Ui.row(6);for(var el:a(g,"hand")){int card=el.getAsInt();var button=Ui.button(ItalianCards.label(card),()->{
            var choices=a(o(g,"captures"),""+card);JsonArray selected=new JsonArray();if(choices.size()==1)selected=choices.get(0).getAsJsonArray();
            else if(choices.size()>1){String[] labels=choices.asList().stream().map(v->describe(v.getAsJsonArray())).toArray(String[]::new);
                var pick=JOptionPane.showInputDialog(this,"Quali carte vuoi prendere?","Presa",JOptionPane.PLAIN_MESSAGE,null,labels,labels[0]);if(pick==null)return;selected=choices.get(List.of(labels).indexOf(pick)).getAsJsonArray();}
            act("move",obj("card",card,"take",selected));
        });button.setEnabled(mine);hand.add(button);}addRow(hand);
    }
}
