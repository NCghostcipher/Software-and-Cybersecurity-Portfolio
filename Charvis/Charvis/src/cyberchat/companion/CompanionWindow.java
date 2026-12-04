package cyberchat.companion;
import cyberchat.client.controller.ChatController;
import cyberchat.client.ui.Ui;
import java.awt.*;
import java.net.URI;
import java.util.Properties;
import java.util.function.BooleanSupplier;
import javax.swing.*;
public final class CompanionWindow implements AutoCloseable {
    private final Properties cfg;
    private final ChatController app;
    private final BooleanSupplier busy;
    private MobileGateway gateway;
    private LocalHttps.Identity identity;
    private ReelPlayer player;
    public CompanionWindow(ChatController app, Properties cfg, BooleanSupplier busy) {
        this.app=app;
        this.cfg=cfg;
        this.busy=busy;
    }
    public void show(Component owner, String route) {
        app.execute(()->{
            ensure();
            SwingUtilities.invokeLater(()->dialog(owner, route));
        });
    }
    private synchronized void ensure() throws Exception {
        if(gateway!=null)return;identity=LocalHttps.load(cfg);gateway=new MobileGateway(app,cfg,identity.context(),identity.address(),busy);
    }
    public void desktop(Component owner,String route){
        app.execute(()->{
            URI target;synchronized(this){if(player==null)player=new ReelPlayer(app);target=player.url(route);}Desktop.getDesktop().browse(target);
        });
    }
    private synchronized void dialog(Component owner, String route) {
        if (gateway==null)return;
        String lan="https://"+identity.address()+":"+gateway.port()+"/";
        String local=identity.authority()==null?lan:"https://localhost:"+gateway.port()+"/";
        String code=gateway.newCode();
        JTextArea details=new JTextArea("Sul telefono, collegati allo stesso Wi-Fi.\nIndirizzo: "+lan+"\nPorta aggiornamenti in diretta: "+gateway.eventPort()+"\nCodice monouso (3 minuti): "+code+"\n\nConfigurazione HTTPS\n"+(identity.authority()==null?"HTTPS configurato dal gestore":identity.authority().toAbsolutePath())+"\nIstruzioni in docs/SMARTPHONE.md.");
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setColumns(38);
        details.setRows(8);
        details.getAccessibleContext().setAccessibleName("Indirizzo, codice e certificato per smartphone");
        int choice=JOptionPane.showOptionDialog(owner, details, "Charvis · Collega telefono", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, new String[]{
            "Anteprima telefono", "Copia indirizzo e codice", "Scollega tutti", "Chiudi"
        }, "Copia indirizzo e codice");
        try{
            if (choice==0)Desktop.getDesktop().browse(URI.create(local+"#pair="+code+"&view="+route));
            else if (choice==1)Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(lan+"\n"+code), null);
            else if (choice==2)close();
        } catch (Exception e) {
            Ui.error(owner, e);
        }
    }
    public synchronized void close() {
        if(player!=null){player.close();player=null;}
        if (gateway!=null) {
            gateway.close();
            gateway=null;
        }
    }
}
