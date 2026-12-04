package cyberchat.client.ui;

import cyberchat.client.controller.*;
import com.google.gson.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import static cyberchat.common.Json.*;

public final class NewConversationDialog extends JDialog {
    private final ChatController app;private final JTextField query=Ui.field("Cerca per username"),name=Ui.field("Nome del gruppo o canale");
    private final DefaultListModel<JsonObject> model=new DefaultListModel<>();private final JList<JsonObject> users=new JList<>(model);private final JComboBox<String> kind=new JComboBox<>(new String[]{"Chat privata","Gruppo","Canale","Community"});
    public NewConversationDialog(Window owner,ChatController app,java.util.function.Consumer<String> done){super(owner,"Nuova conversazione",ModalityType.APPLICATION_MODAL);this.app=app;setSize(560,620);setLocationRelativeTo(owner);JPanel root=Ui.panel(new BorderLayout(0,18),Theme.BG);Ui.pad(root,28,28,28,28);root.add(Ui.col(Ui.heading("Nuova conversazione","chat"),Ui.space(10),Ui.label("Trova un contatto e crea il tuo spazio.",13,Theme.MUTED),Ui.space(22),kind,Ui.space(14),name,Ui.space(14),Ui.row(10,query,Ui.button("Cerca",this::search))),BorderLayout.NORTH);
        name.setVisible(false);
        kind.addActionListener(e->{boolean group=kind.getSelectedIndex()!=0;name.setVisible(group);users.setSelectionMode(group?ListSelectionModel.MULTIPLE_INTERVAL_SELECTION:ListSelectionModel.SINGLE_SELECTION);root.revalidate();});
        users.setBackground(Theme.PANEL);users.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);users.setCellRenderer((list,u,index,selected,focus)->{JPanel row=Ui.panel(new BorderLayout(12,0),selected?new Color(0x3F2D71):Theme.PANEL);Ui.pad(row,13,14,13,14);row.add(new Ui.Avatar(s(u,"name"),s(u,"color"),38),BorderLayout.WEST);row.add(Ui.col(Ui.title(s(u,"name"),14),Ui.space(5),Ui.label("@"+s(u,"username"),12,Theme.MUTED)));return row;});root.add(Ui.scroll(users));
        JButton create=Ui.primary("Scegli un contatto",()->{});
        for(var listener:create.getActionListeners())create.removeActionListener(listener);
        Runnable update=()->{JsonObject user=users.getSelectedValue();String state=user==null?"":app.relation(s(user,"id"));
            boolean direct=kind.getSelectedIndex()==0;
            create.setText(!direct?"Crea conversazione":user==null?"Scegli un contatto":switch(state){case "accepted"->"Apri chat";case "incoming"->"Accetta e apri chat";case "outgoing"->"Richiesta inviata";case "blocked"->"Contatto bloccato";default->"Invia richiesta";});
            create.setEnabled(user!=null&&(!direct||!Set.of("outgoing","blocked").contains(state)));};
        create.setEnabled(false);users.addListSelectionListener(e->update.run());kind.addActionListener(e->update.run());
        create.addActionListener(e->{var ids=users.getSelectedValuesList().stream().map(u->s(u,"id")).toList();if(ids.isEmpty())return;
            String k=new String[]{"direct","group","channel","community"}[kind.getSelectedIndex()],title=name.getText();
            if(k.equals("direct")&&app.relation(ids.get(0)).isEmpty()){app.command("CONTACT",obj("other",ids.get(0),"action","request"),update);return;}
            app.execute(()->{if(k.equals("direct")&&app.relation(ids.get(0)).equals("incoming"))app.network.call("CONTACT",obj("other",ids.get(0),"action","accept"));
                var r=app.network.call("CONVERSATION_CREATE",obj("kind",k,"name",title,"members",ids));app.syncBlocking();SwingUtilities.invokeLater(()->{done.accept(s(r,"id"));dispose();});});});
        JPanel footer=Ui.col(Ui.label("La chat privata si apre dopo l’accettazione.",12,Theme.MUTED),Ui.space(12),Ui.row(10,Ui.button("Annulla",this::dispose),create));root.add(footer,BorderLayout.SOUTH);setContentPane(root);query.addActionListener(e->search());
        for(JsonElement e:a(app.snapshot,"relations")){JsonObject r=e.getAsJsonObject();if(Set.of("accepted","incoming").contains(s(r,"state")))model.addElement(obj("id",s(r,"other"),"name",s(r,"name")+(s(r,"state").equals("incoming")?" · richiesta in arrivo":""),"username",s(r,"username"),"color","#8B5CF6"));}
    }
    private void search(){if(query.getText().isBlank())return;app.execute(()->{JsonObject result=app.network.call("SEARCH_USERS",obj("query",query.getText()));SwingUtilities.invokeLater(()->{model.clear();for(JsonElement e:a(result,"users"))model.addElement(e.getAsJsonObject());if(model.isEmpty())JOptionPane.showMessageDialog(this,"Nessun utente trovato");});});}
}
