package cyberchat.client.ui;

import cyberchat.client.controller.ChatController;
import com.google.gson.*;
import java.awt.*;
import java.awt.event.*;
import java.util.function.*;
import javax.swing.*;
import static cyberchat.common.Json.*;

/** Shared native window with keyboard navigation, scrollable content and asynchronous requests. */
abstract class DeskPage extends JPanel {
    final ChatController app;
    final JPanel body=Ui.col(), tools=Ui.row(6);
    final JLabel heading=Ui.title("",25), status=Ui.label("",14,Theme.CYAN);
    final JScrollPane scroll=Ui.scroll(body);
    private final Consumer<JsonObject> listener=e->SwingUtilities.invokeLater(()->live(e));
    private long page;
    DeskPage(ChatController app,String title){
        super(new BorderLayout(0,8));this.app=app;heading.setText(title);
        var banner=new SignalPanel(new BorderLayout());Ui.pad(banner,14,18,14,18);banner.add(heading);
        var top=Ui.col(banner,Ui.space(8),tools);add(top,BorderLayout.NORTH);
        Ui.pad(body,8,18,18,18);add(scroll);Ui.pad(status,4,18,10,18);add(status,BorderLayout.SOUTH);
        status.getAccessibleContext().setAccessibleName("Esito operazione");scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    }
    void open(Component owner){
        var dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),"Charvis · "+heading.getText(),Dialog.ModalityType.MODELESS);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialog.setContentPane(this);
        Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        dialog.setSize(Math.min(900,bounds.width),Math.min(760,bounds.height));dialog.setLocationRelativeTo(owner);
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setVisible(true);load();
    }
    abstract void load();
    void live(JsonObject e){}
    @Override public void addNotify(){super.addNotify();app.liveListeners.addIfAbsent(listener);}
    @Override public void removeNotify(){app.liveListeners.remove(listener);page++;super.removeNotify();}
    void clear(String title){page++;heading.setText(title);body.removeAll();status.setText("");body.revalidate();body.repaint();scroll.getVerticalScrollBar().setValue(0);SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(0));}
    void addRow(Component c){body.add(c);body.add(Ui.space(10));body.revalidate();body.repaint();}
    static JPanel card(Component... contents){var p=new Ui.Card(new BorderLayout(),Theme.PANEL);Ui.pad(p,14,16,14,16);p.add(Ui.col(contents));p.setMaximumSize(new Dimension(Integer.MAX_VALUE,p.getPreferredSize().height));return p;}
    static JPanel field(String label,JComponent control){var name=Ui.label(label,13,Theme.MUTED);name.setLabelFor(control);control.getAccessibleContext().setAccessibleName(label);return Ui.col(name,Ui.space(3),control);}
    static JTextArea paragraph(String text){var t=new JTextArea(text);t.setLineWrap(true);t.setWrapStyleWord(true);t.setEditable(false);t.setOpaque(false);t.setFont(Theme.font(15,Font.PLAIN));t.setForeground(Theme.TEXT);t.setColumns(43);return t;}
    interface Work<T>{T run() throws Exception;}
    <T> void work(Work<T> op,Consumer<T> done){long stamp=page;app.execute(()->{try{T result=op.run();SwingUtilities.invokeLater(()->{if(page==stamp)done.accept(result);});}catch(Exception ex){SwingUtilities.invokeLater(()->{if(page==stamp)status.setText(ex.getMessage());});}});}
    void rpc(String type,JsonObject p,Consumer<JsonObject> done){work(()->app.network.call(type,p),done);}
    void social(String op,JsonObject p,Consumer<JsonObject> done){p.addProperty("op",op);rpc("SOCIAL",p,done);}
    record Person(String id,String name){@Override public String toString(){return name;}}
    JComboBox<Person> friends(boolean solo,String chosen){
        var box=new JComboBox<Person>();if(solo)box.addItem(new Person("","Gioca in solitaria"));
        for(var v:a(app.snapshot,"relations")){var r=v.getAsJsonObject();if(s(r,"state").equals("accepted")){var p=new Person(s(r,"other"),s(r,"name"));box.addItem(p);if(p.id().equals(chosen))box.setSelectedItem(p);}}
        return box;
    }
    static String stateName(String state){return switch(state){case "invited"->"Invito";case "ready"->"Pronto";case "playing"->"In gioco";case "done"->"Conclusa";case "cancelled"->"Annullata";default->state;};}
}
