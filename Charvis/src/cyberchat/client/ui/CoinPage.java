package cyberchat.client.ui;

import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import javax.swing.*;
import static cyberchat.common.Json.*;
final class CoinPage extends DeskPage {
    private String table="";private JTextField draft;private boolean refreshing;
    CoinPage(ChatController app){super(app,"Sala +18");tools.add(Ui.button("I miei tavoli",this::load));}
    void load(){table="";draft=null;clear("Sala +18 · Testa o croce");social("COIN_HOME",obj(),r->{
        addRow(card(Ui.title(l(r,"balance")+" monete",26),Ui.space(4),paragraph("Monete di gioco locali, senza acquisti o conversione in denaro.")));
        var person=friends(true,"");var side=new JComboBox<>(new String[]{"testa","croce"});var stake=new JSpinner(new SpinnerNumberModel(5,1,25,1));
        addRow(card(Ui.title("Apri un tavolo",18),Ui.space(8),Ui.row(8,field("Avversario",person),field("La tua scelta",side),field("Puntata",stake)),Ui.space(9),Ui.primary("Crea tavolo",()->social("COIN_CREATE",obj("side",side.getSelectedItem(),"guest",((Person)person.getSelectedItem()).id(),"stake",stake.getValue(),"nonce",id()),v->openTable(s(v,"id"))))));
        addRow(Ui.title("I tuoi tavoli",18));for(var v:a(r,"tables")){var t=v.getAsJsonObject();String other=s(t,s(t,"host").equals(app.userId)?"guest":"host");addRow(Ui.button((other.isEmpty()?"Solitaria":app.name(other))+" · "+l(t,"stake")+" monete · "+stateName(s(t,"state")),()->openTable(s(t,"id"))));}
        addRow(Ui.title("Movimenti recenti",17));for(var v:a(r,"ledger")){var t=v.getAsJsonObject();addRow(Ui.label(switch(s(t,"action")){case "win"->"Vincita";case "stake"->"Puntata";default->"Accredito";}+"   "+(l(t,"delta")>0?"+":"")+l(t,"delta"),13,Theme.MUTED));}
    });}
    void live(JsonObject e){if(!s(e,"type").equals("SOCIAL_CHANGED")||!s(e,"op").startsWith("COIN_"))return;if(!table.isEmpty())refreshTable();else if(isShowing()&&!refreshing){refreshing=true;var t=new Timer(350,v->{refreshing=false;load();});t.setRepeats(false);t.start();}}
    private void openTable(String id){table=id;draft=null;refreshTable();}
    private void refreshTable(){String selected=table;social("COIN_INFO",obj("table",selected),r->{if(!table.equals(selected))return;String text=draft==null?"":draft.getText();boolean focus=draft!=null&&draft.hasFocus();
        clear("Testa o croce · "+l(r,"stake")+" monete");String state=s(r,"state"),host=s(r,"host");boolean mine=host.equals(app.userId);var buttons=Ui.row(5);
        addRow(Ui.title(stateName(state),20));addRow(paragraph((mine?"Hai scelto ":app.name(host)+" ha scelto ")+s(r,"side")));
        if(state.equals("invited")&&!mine)buttons.add(Ui.primary("Accetta invito",()->action("COIN_ACCEPT",obj())));
        if(state.equals("ready")&&mine)buttons.add(Ui.primary("Lancia la moneta",()->action("COIN_FLIP",obj())));
        if(state.equals("ready")||state.equals("invited"))buttons.add(Ui.button("Annulla tavolo",()->action("COIN_CANCEL",obj())));
        if(state.equals("done"))addRow(Ui.title("È uscita "+s(r,"result")+" · "+(s(r,"winner").equals(app.userId)?"hai vinto":"hai perso"),19));addRow(buttons);
        if(!s(r,"guest").isEmpty()&&(state.equals("ready")||state.equals("done"))){
            addRow(Ui.title("Chat del tavolo",18));for(var v:a(r,"chat")){var m=v.getAsJsonObject();addRow(paragraph(s(m,"name")+" · "+s(m,"body")));}
            draft=Ui.field("Messaggio al tavolo");draft.setText(text);var send=Ui.primary("Invia",()->{String message=draft.getText();if(message.isBlank())return;social("COIN_CHAT",obj("table",table,"nonce",id(),"text",message),v->{if(draft.getText().equals(message))draft.setText("");refreshTable();});});draft.addActionListener(e->send.doClick());
            addRow(Ui.row(6,field("Messaggio al tavolo",draft),send));if(focus)draft.requestFocusInWindow();
        }
    });}
    private void action(String op,JsonObject p){p.addProperty("table",table);social(op,p,r->refreshTable());}
}
