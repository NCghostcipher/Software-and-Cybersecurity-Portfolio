package cyberchat.launcher;

import cyberchat.client.ClientMain;
import cyberchat.client.ui.*;
import cyberchat.common.*;
import cyberchat.server.ServerMain;
import cyberchat.server.DemoAccounts;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** A persistent, explicit LAN host control panel and an independent client connector. */
public final class StartupWindow extends JFrame {
    private final JTextField serverPort=Ui.field("Porta TLS"),remoteHost=Ui.field("Indirizzo IP o invito Charvis"),remotePort=Ui.field("Porta server");
    private final JTextArea details=new JTextArea(7,48);
    private final JLabel state=Ui.label("Nessun server avviato su questo computer",13,Theme.MUTED);
    private final JButton start=Ui.primary("Avvia server",this::startServer),here=Ui.button("Accedi su questo PC",this::loginHere),stop=Ui.button("Arresta server",this::stopServer);
    private ServerMain server;
    private final JButton demos=Ui.button("Crea utenti di prova",this::createDemos);

    public StartupWindow(){super("Charvis · Avvio e connessione");
        setIconImage(Icons.logo(64));setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(590,630));setSize(735,730);setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter(){@Override public void windowClosed(WindowEvent e){stopServer();}});
        try{Properties p=Setup.load();serverPort.setText(p.getProperty("port","7443"));remotePort.setText(p.getProperty("port","7443"));}
        catch(Exception e){serverPort.setText("7443");remotePort.setText("7443");}
        remoteHost.setText("localhost");
        JPanel page=Ui.panel(new BorderLayout(0,16),Theme.BG);Ui.pad(page,24,28,24,28);
        page.add(Ui.col(Ui.row(12,new JLabel(new Icons("logo",35,Theme.CYAN)),Ui.title("Charvis",29)),Ui.space(7),Ui.label("Avvia una stanza locale o connettiti a un server esistente",14,Theme.MUTED)),BorderLayout.NORTH);
        JTabbedPane tabs=new JTabbedPane();tabs.addTab("Avvia il server",serverPanel());tabs.addTab("Connettiti",clientPanel());tabs.setFont(Theme.font(14,Font.BOLD));page.add(tabs,BorderLayout.CENTER);
        setContentPane(page);
    }
    private JPanel serverPanel(){
        JPanel p=Ui.panel(new BorderLayout(),Theme.BG);Ui.pad(p,22,10,10,10);
        JPanel content=Ui.col(Ui.title("Ospita una stanza",23),Ui.space(11),Ui.label("Scegli la porta, quindi premi Avvia server.",14,Theme.TEXT),Ui.space(16));
        serverPort.setMaximumSize(new Dimension(400,44));content.add(Ui.label("Porta del server (1–65534)",13,Theme.TEXT));content.add(Ui.space(5));content.add(serverPort);content.add(Ui.space(15));
        JPanel actions=Ui.row(12,start,here,stop);here.setEnabled(false);stop.setEnabled(false);demos.setEnabled(false);
        content.add(actions);content.add(Ui.space(10));
        content.add(Ui.row(8,demos,Ui.label("Prima registra il tuo account personale.",12,Theme.MUTED)));
        content.add(Ui.space(18));content.add(state);content.add(Ui.space(14));
        details.setEditable(false);details.setFont(new Font(Font.MONOSPACED,Font.PLAIN,13));details.setLineWrap(true);details.setWrapStyleWord(true);details.setText("Qui compariranno IP locale, porta e invito dopo l’avvio.");
        details.setForeground(Theme.TEXT);details.setBackground(Theme.PANEL);details.setMargin(new Insets(12,12,12,12));
        content.add(new JScrollPane(details));content.add(Ui.space(9));
        content.add(Ui.button("Copia informazioni di connessione",()->Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(details.getText()),null)));
        content.add(Ui.space(13));content.add(Ui.label("Mantieni questa finestra aperta mentre gli altri dispositivi si collegano.",12,Theme.MUTED));
        p.add(Ui.scroll(content),BorderLayout.CENTER);return p;
    }
    private JPanel clientPanel(){
        JPanel p=Ui.panel(new BorderLayout(),Theme.BG);Ui.pad(p,24,14,14,14);
        JPanel content=Ui.col(Ui.title("Connettiti a una stanza",23),Ui.space(10),Ui.label("Per entrare inserisci l'IP del PC host oppure l'invito completo.",14,Theme.TEXT),Ui.space(18));
        content.add(Ui.label("IP del server / invito charvis://",13,Theme.TEXT));content.add(Ui.space(6));content.add(remoteHost);content.add(Ui.space(14));
        content.add(Ui.label("Porta TLS",13,Theme.TEXT));content.add(Ui.space(6));content.add(remotePort);content.add(Ui.space(15));
        content.add(Ui.primary("Continua: accedi o registrati",this::loginRemote));content.add(Ui.space(22));
        content.add(Ui.label("Altro PC in LAN: usa l’IP indicato nella finestra dell’host.",12,Theme.MUTED));
        content.add(Ui.space(8));content.add(Ui.label("Sul PC host puoi creare tre account di prova dal pannello server.",12,Theme.MUTED));
        p.add(content,BorderLayout.NORTH);return p;
    }
    private int checkPort(String value){
        try{int p=Integer.parseInt(value.strip());if(p<1||p>65534)throw new NumberFormatException();return p;}
        catch(NumberFormatException e){throw new IllegalArgumentException("Inserisci una porta valida tra 1 e 65534.");}
    }
    private void startServer(){
        if(server!=null)return;
        int port;try{port=checkPort(serverPort.getText());}catch(Exception e){Ui.error(this,e);return;}
        start.setEnabled(false);state.setText("Avvio server in corso…");
        new SwingWorker<ServerMain,Void>(){
            @Override protected ServerMain doInBackground() throws Exception {
                Properties conf=new Properties();try(InputStream in=Files.newInputStream(Path.of("config/server.properties"))){conf.load(in);}
                conf.setProperty("port",String.valueOf(port));conf.setProperty("files.port",String.valueOf(port+1));conf.setProperty("bind","0.0.0.0");
                ServerMain created=new ServerMain(conf);
                try{created.start();return created;}catch(Exception e){created.close();throw e;}
            }
            @Override protected void done(){try{
                server=get();Room.Address addr=server.room();
                String host=Room.lanHost();
                state.setText("● Server in funzione sulla porta "+port);state.setForeground(new Color(0x6CE2A3));
                details.setText("Indirizzo su questo PC: localhost:"+port+"\nIndirizzo per altri PC: "+host+":"+port+"\nPorta trasferimenti: "+(port+1)+"\n\nInvito stanza: \n"+addr.invite()+"\n\nConsenti Java nel firewall Windows per la rete privata.");
                serverPort.setEditable(false);here.setEnabled(true);stop.setEnabled(true);demos.setEnabled(true);start.setEnabled(false);
            }catch(Exception ex){start.setEnabled(true);state.setForeground(new Color(0xFF9191));state.setText("Server non avviato: verifica che porta e porta+1 siano libere.");Ui.error(StartupWindow.this,ex.getCause()==null?ex:ex.getCause());}}
        }.execute();
    }
    private void stopServer(){if(server!=null){server.close();server=null;here.setEnabled(false);stop.setEnabled(false);demos.setEnabled(false);start.setEnabled(true);serverPort.setEditable(true);state.setForeground(Theme.MUTED);state.setText("Server arrestato");details.setText("Server offline. Premi Avvia server per riaprirlo.");}}
    private void createDemos(){
        if(server==null){Ui.error(this,new IllegalStateException("Avvia prima il server"));return;}
        JTextArea preview=new JTextArea(DemoAccounts.CREDENTIALS,13,42);
        preview.setEditable(false);preview.setLineWrap(true);preview.setWrapStyleWord(true);
        if(JOptionPane.showConfirmDialog(this,new JScrollPane(preview),
                "Account di prova: solo per test nella LAN",JOptionPane.OK_CANCEL_OPTION,JOptionPane.WARNING_MESSAGE)!=JOptionPane.OK_OPTION)return;
        demos.setEnabled(false);
        new SwingWorker<Integer,Void>(){
            @Override protected Integer doInBackground() throws Exception{return DemoAccounts.create(server.db);}
            @Override protected void done(){
                demos.setEnabled(server!=null);
                try{int count=get();JTextArea result=new JTextArea("Creati "+count+" nuovi account.\n\n"+DemoAccounts.CREDENTIALS,14,43);
                    result.setEditable(false);result.setLineWrap(true);result.setWrapStyleWord(true);
                    JOptionPane.showMessageDialog(StartupWindow.this,new JScrollPane(result),"Credenziali demo",JOptionPane.INFORMATION_MESSAGE);
                }catch(Exception ex){Ui.error(StartupWindow.this,ex.getCause()==null?ex:ex.getCause());}
            }
        }.execute();
    }
    private void loginHere(){
        if(server==null){Ui.error(this,new IllegalStateException("Avvia prima il server"));return;}
        try{Properties c=Setup.load();c.setProperty("host","localhost");c.setProperty("port",String.valueOf(server.room().port()));c.remove("room.pin");c.remove("room.fingerprint");ClientMain.launch(new String[0],c); // Consente più client contemporanei.
        }
        catch(Exception e){Ui.error(this,e);}
    }
    private void loginRemote(){
        try{
            int port=checkPort(remotePort.getText());String raw=remoteHost.getText().strip();if(raw.isEmpty())throw new IllegalArgumentException("Inserisci l'indirizzo del server.");
            Room.Address target;
            if(raw.startsWith("charvis://"))target=Room.parse(raw,"localhost",port);
            else target=new Room.Address(raw,port,"","");
            Properties c=Setup.load();
            if(target.fingerprint().isEmpty()&&!Set.of("localhost","127.0.0.1","::1").contains(target.host())){
                String hash=Room.inspect(target.host(),target.port());
                JTextArea summary=new JTextArea(hash,3,38);summary.setEditable(false);summary.setLineWrap(true);summary.setWrapStyleWord(true);
                if(JOptionPane.showConfirmDialog(this,Ui.col(Ui.label("Confronta l’impronta TLS con quella dell’host:",13,Theme.TEXT),summary),"Verifica identità server",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
                target=new Room.Address(target.host(),target.port(),target.pin(),hash);
            }
            c.setProperty("host",target.host());c.setProperty("port",""+target.port());
            c.setProperty("room.pin",target.pin());c.setProperty("room.fingerprint",target.fingerprint());
            ClientMain.launch(new String[0],c);
            if(server==null)dispose();
        }catch(Exception e){Ui.error(this,e);}
    }
}
