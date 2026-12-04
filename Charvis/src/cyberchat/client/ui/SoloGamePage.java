package cyberchat.client.ui;

import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import cyberchat.games.Chess;
import cyberchat.games.ItalianCards;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import static cyberchat.common.Json.*;

/** Real offline practice against the computer. Uses the same rules as online multiplayer. */
final class SoloGamePage extends DeskPage {
    private String kind="scacchi",selected="";
    private JsonObject state=obj();
    private boolean thinking;
    private javax.swing.Timer computer;
    private final Random random=new Random();
    SoloGamePage(ChatController app,String kind){super(app,"Partita contro il computer");this.kind=kind;tools.add(Ui.button("Nuova partita",this::newGame));}
    @Override void load(){newGame();}
    @Override public void removeNotify(){if(computer!=null)computer.stop();super.removeNotify();}
    private void newGame(){if(computer!=null)computer.stop();thinking=false;selected="";
        state=kind.equals("scacchi")?Chess.initial():ItalianCards.initial(kind);render();}
    private boolean finished(){return !s(state,"result").isEmpty();}
    private void afterMove(){render();if(!finished()&&l(state,"turn")==1&&!thinking){
        thinking=true;computer=new javax.swing.Timer(550,e->{computer.stop();thinking=false;
            try{computerMove();}catch(Exception ex){status.setText("Il computer non riesce a giocare: "+ex.getMessage());}
            render();if(!finished()&&l(state,"turn")==1)afterMove();
        });computer.setRepeats(false);computer.start();
    }}
    private void computerMove(){
        if(kind.equals("scacchi")){
            List<String> options=Chess.moves(state);if(options.isEmpty())return;
            String board=s(state,"board");List<String> captures=options.stream().filter(m->board.charAt(Chess.square(m.substring(2,4)))!='.').toList();
            List<String> chosen=captures.isEmpty()?options:random.nextInt(3)==0?options:captures;
            Chess.play(state,chosen.get(random.nextInt(chosen.size())));
        }else{
            JsonArray hand=a(state,"hand1");if(hand.isEmpty())return;
            List<Integer> cards=new ArrayList<>();for(JsonElement e:hand)cards.add(e.getAsInt());
            int selectedCard=cards.get(random.nextInt(cards.size()));List<Integer> take=List.of();
            if(kind.equals("scopa")){
                List<Integer> table=new ArrayList<>();for(JsonElement e:a(state,"table"))table.add(e.getAsInt());
                int best=-1;for(int card:cards){var choices=ItalianCards.captures(card,table);
                    for(List<Integer> option:choices)if(option.size()>best){best=option.size();selectedCard=card;take=option;}
                }
            }
            ItalianCards.play(state,1,selectedCard,take);
        }
    }
    private void render(){
        selected="";clear(""+GamePage.title(kind)+" contro il computer");
        addRow(Ui.row(10,Ui.title("Tu vs Computer",21),Ui.button("Cambia gioco",()->{Object choice=JOptionPane.showInputDialog(this,
            "Seleziona il gioco","Gioca subito",JOptionPane.QUESTION_MESSAGE,null,
            new String[]{"Scacchi","Scopa","Briscola"},GamePage.title(kind));
            if(choice!=null){kind=choice.toString().toLowerCase(Locale.ROOT);newGame();}})));
        if(finished()){
            long winner=l(state,"winner");addRow(Ui.title(winner<0?"Pareggio":winner==0?"Hai vinto!":"Vince il computer",22));
            addRow(paragraph(s(state,"result")));
            addRow(Ui.primary("Rigioca",this::newGame));
        }else addRow(Ui.title(l(state,"turn")==0?"È il tuo turno": "Il computer sta giocando…",18));
        if(kind.equals("scacchi"))chess();else cards();
        if(!s(state,"last").isBlank())addRow(paragraph("Ultima mossa: "+s(state,"last")));
    }
    private static String[] pieceNames={"Re","Donna","Torre","Alfiere","Cavallo","Pedone"};
    private void chess(){
        JPanel board=new JPanel(new GridLayout(8,8,1,1));String position=s(state,"board");String pieces="KQRBNPkqrbnp",glyph="♔♕♖♗♘♙♚♛♜♝♞♟";
        List<String> legal=!finished()&&l(state,"turn")==0?Chess.moves(state):List.of();
        JButton[] squares=new JButton[64];
        for(int row=0;row<8;row++)for(int col=0;col<8;col++){
            int idx=(7-row)*8+col;String sq=Chess.name(idx);int pi=pieces.indexOf(position.charAt(idx));
            JButton button=new JButton(pi<0?"·":""+glyph.charAt(pi));
            button.setFont(new Font(Font.DIALOG,Font.PLAIN,30));button.setMargin(new Insets(0,0,0,0));
            button.setPreferredSize(new Dimension(48,47));button.setOpaque(true);
            button.setBackground((row+col)%2==0?new Color(0xF6D9CE):new Color(0xBE8398));button.setForeground(new Color(0x23121B));
            button.setToolTipText(sq+" · "+(pi<0?"vuota":pieceNames[pi%6]+(pi<6?" bianco":" nero")));
            button.getAccessibleContext().setAccessibleName(button.getToolTipText());squares[row*8+col]=button;
            button.addActionListener(e->{if(finished()||thinking||l(state,"turn")!=0)return;
                List<String> choices=selected.isEmpty()?List.of():legal.stream().filter(v->v.startsWith(selected+sq)).toList();
                if(!choices.isEmpty()){
                    String move=choices.get(0);
                    if(choices.size()>1){Object choice=JOptionPane.showInputDialog(this,"Promuovi a:","Promozione",JOptionPane.QUESTION_MESSAGE,null,
                        new String[]{"Donna","Torre","Alfiere","Cavallo"},"Donna");if(choice==null)return;
                        move=selected+sq+"qrbn".charAt(Arrays.asList("Donna","Torre","Alfiere","Cavallo").indexOf(choice));}
                    try{Chess.play(state,move);afterMove();}catch(IllegalArgumentException ex){status.setText(ex.getMessage());}
                    return;
                }
                List<String> target=legal.stream().filter(v->v.startsWith(sq)).map(v->v.substring(2,4)).distinct().toList();
                selected=target.isEmpty()?"":sq;
                for(JButton cell:squares){String targetSq=cell.getToolTipText().substring(0,2);
                    cell.setBorder(!selected.isEmpty()&&(target.contains(targetSq)||cell==button)?BorderFactory.createLineBorder(Theme.CYAN,3):UIManager.getBorder("Button.border"));}
                status.setText(selected.isEmpty()?"Seleziona uno dei tuoi pezzi":"Mosse possibili: "+String.join(", ",target));
            });board.add(button);
        }
        addRow(Ui.row(18,board,Ui.col(Ui.title("Scacchi",17),Ui.space(8),
            paragraph("Giochi con i pezzi bianchi. Seleziona un pezzo, poi una casella evidenziata."))));
    }
    private void cards(){
        boolean scopa=kind.equals("scopa");
        String table=String.join(" · ",a(state,"table").asList().stream().map(e->ItalianCards.label(e.getAsInt())).toList());
        addRow(card(Ui.title("Sul tavolo",18),paragraph(table.isEmpty()?"Nessuna carta":table)));
        String extra=scopa?"Scope: "+l(state,"sweeps0")+" – "+l(state,"sweeps1"):"Briscola: "+ItalianCards.label((int)l(state,"trump"));
        JsonObject view=ItalianCards.view(state,0);
        addRow(paragraph("Tu "+l(view,"score0")+" punti · Computer "+l(view,"score1")+" punti · "+extra+" · Mazzo: "+a(state,"deck").size()+" carte"));
        if(!s(state,"lastRound").isEmpty())addRow(paragraph(s(state,"lastRound")));
        addRow(Ui.title("Le tue carte",17));
        JPanel hand=Ui.row(7);
        for(JsonElement el:a(state,"hand0")){
            int card=el.getAsInt();JButton choose=Ui.button(ItalianCards.label(card),()->{
                if(thinking||finished()||l(state,"turn")!=0)return;
                List<Integer> pick=List.of();
                if(scopa){
                    var tableCards=a(state,"table").asList().stream().map(JsonElement::getAsInt).toList();
                    var options=ItalianCards.captures(card,tableCards);
                    if(options.size()==1)pick=options.get(0);
                    else if(options.size()>1&&GraphicsEnvironment.isHeadless())pick=options.get(0);
                    else if(options.size()>1){String[] labels=options.stream().map(v->String.join(", ",v.stream().map(ItalianCards::label).toList())).toArray(String[]::new);
                        Object decision=JOptionPane.showInputDialog(this,"Quali carte vuoi prendere?","Scopa",JOptionPane.QUESTION_MESSAGE,null,labels,labels[0]);
                        if(decision==null)return;pick=options.get(Arrays.asList(labels).indexOf(decision));}
                }
                try{ItalianCards.play(state,0,card,pick);afterMove();}catch(IllegalArgumentException ex){status.setText(ex.getMessage());}
            });choose.setEnabled(!thinking&&!finished()&&l(state,"turn")==0);hand.add(choose);
        }
        addRow(hand);
        addRow(paragraph(scopa?"Scopa: scegli una carta dalla mano; le prese possibili vengono mostrate automaticamente.":
            "Briscola: scegli una carta; chi vince la presa inizia il turno successivo."));
    }
}
