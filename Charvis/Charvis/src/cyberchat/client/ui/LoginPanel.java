package cyberchat.client.ui;

import cyberchat.client.controller.*;
import cyberchat.client.network.*;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.nio.file.*;
import java.util.*;
import static cyberchat.common.Json.*;

public final class LoginPanel extends JPanel {
    private final ChatController app;private final Properties config;private final JFrame frame;private final Runnable done;
    private final JTextField username=Ui.field("Il tuo username"),name=Ui.field("Come ti chiami?"),totp=Ui.field("Codice 2FA, se attivo"),host=Ui.field("localhost"),port=Ui.field("7443");
    private final JPasswordField password=new JPasswordField(),confirm=new JPasswordField();private final JLabel error=Ui.label("",12,new Color(0xF87171));private boolean registering;
    private final JPanel form=Ui.col();
    public LoginPanel(JFrame frame,ChatController app,Properties config,Runnable done){
        super(new BorderLayout());this.frame=frame;this.app=app;this.config=config;app.network.configure(config);this.done=done;
        setBackground(Theme.BG);
        app.onError=e->{Throwable t=e;while(t.getCause()!=null)t=t.getCause();error.setText(t.getMessage()==null?"Operazione non riuscita":t.getMessage());error.revalidate();};
        SignalPanel banner=new SignalPanel(new BorderLayout());
        Ui.pad(banner,22,30,22,30);
        banner.add(Ui.row(12,new JLabel(new Icons("logo",34,Theme.CYAN)),Ui.title("Charvis · Accesso personale",23)),BorderLayout.WEST);
        banner.add(Ui.label("Connessione protetta TLS",12,Theme.TEXT),BorderLayout.EAST);
        add(banner,BorderLayout.NORTH);
        JPanel center=Ui.panel(new GridBagLayout(),Theme.BG);
        form.setBorder(BorderFactory.createEmptyBorder(22,24,26,24));
        center.add(form);add(Ui.scroll(center),BorderLayout.CENTER);
        host.setText(config.getProperty("host","localhost"));port.setText(config.getProperty("port","7443"));
        for(JTextField f:new JTextField[]{username,name,totp,host,port}){
            f.setFont(Theme.font(14,Font.PLAIN));f.setForeground(Theme.TEXT);f.setCaretColor(Theme.CYAN);
            f.setBackground(Theme.PANEL);f.setPreferredSize(new Dimension(350,42));
        }
        for(JPasswordField f:new JPasswordField[]{password,confirm}){
            f.setForeground(Theme.TEXT);f.setCaretColor(Theme.CYAN);f.setBackground(Theme.PANEL);
            f.setPreferredSize(new Dimension(350,42));f.setMargin(new Insets(10,12,10,12));
        }
        render();SwingUtilities.invokeLater(username::requestFocusInWindow);
    }
    private void render(){form.removeAll();form.add(Ui.title(registering?"Crea account":"Accedi a Charvis",25));form.add(Ui.space(10));form.add(Ui.label(registering?"Crea il tuo account Charvis.":"Accedi e riprendi le tue conversazioni.",13,Theme.MUTED));form.add(Ui.space(32));if(registering){field("Nome visibile",name);}field("Username",username);field("Password",password);if(registering){field("Conferma password",confirm);form.add(Ui.label("Almeno 10 caratteri, una maiuscola e un simbolo.",11,Theme.MUTED));form.add(Ui.space(12));}else field("Secondo fattore",totp);
        JCheckBox show=new JCheckBox("Mostra password");show.setOpaque(false);show.addActionListener(e->{password.setEchoChar(show.isSelected()?(char)0:'•');confirm.setEchoChar(show.isSelected()?(char)0:'•');});form.add(show);form.add(Ui.space(12));error.setPreferredSize(new Dimension(370,43));form.add(error);JButton submit=Ui.primary(registering?"Crea account  →":"Accedi  →",this::submit);submit.setAlignmentX(LEFT_ALIGNMENT);submit.setMaximumSize(new Dimension(370,44));form.add(submit);form.add(Ui.space(18));form.add(Ui.button(registering?"Hai già un account? Accedi":"Non hai un account? Registrati",()->{registering=!registering;error.setText("");render();}));form.add(Ui.space(14));if(!registering)form.add(Ui.button("Recupera accesso",this::recover));form.add(Ui.space(12));JButton connection=Ui.button("Connessione: "+host.getText()+":"+port.getText()+"  ↗",()->{JPanel p=Ui.col(Ui.label("Indirizzo server",12,Theme.MUTED),host,Ui.space(10),Ui.label("Porta TLS",12,Theme.MUTED),port);if(JOptionPane.showConfirmDialog(this,p,"Configurazione connessione",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION)render();});connection.setFont(Theme.font(11,Font.PLAIN));form.add(connection);form.revalidate();form.repaint();}
    private void field(String label,JComponent input){JLabel l=Ui.label(label,12,Theme.MUTED);l.setLabelFor(input);form.add(l);form.add(Ui.space(7));input.setMaximumSize(new Dimension(370,42));form.add(input);form.add(Ui.space(16));}
    private void submit(){String user=username.getText().strip().toLowerCase(Locale.ROOT),pass=new String(password.getPassword());error.setText("");if(user.isEmpty()||pass.isEmpty()){error.setText("Inserisci username e password");return;}int p;try{p=Integer.parseInt(port.getText());if(p<1||p>65535)throw new Exception();}catch(Exception e){error.setText("Porta non valida");return;}
        if(registering){if(!pass.equals(new String(confirm.getPassword()))){error.setText("Le password non coincidono");return;}app.execute(()->{try(ConnectionManager c=new ConnectionManager()){c.configure(config);c.connect(host.getText(),p,Path.of(config.getProperty("tls.truststore")),config.getProperty("tls.password"));var r=c.call("REGISTER",obj("username",user,"name",name.getText(),"password",pass));SwingUtilities.invokeLater(()->{JTextArea code=new JTextArea(s(r,"recovery"));code.setEditable(false);code.setLineWrap(true);code.setWrapStyleWord(true);JOptionPane.showMessageDialog(this,Ui.col(Ui.label("Conserva questo codice di recupero in un posto sicuro.",13,Theme.TEXT),Ui.space(12),code),"Account creato",JOptionPane.INFORMATION_MESSAGE);registering=false;render();});}});}
        else app.login(user,pass,totp.getText(),host.getText(),p,Path.of("data/clients",user),config,done);
    }
    private void recover(){JTextField code=Ui.field("Codice di recupero");JPasswordField newPassword=new JPasswordField();if(JOptionPane.showConfirmDialog(this,Ui.col(Ui.label("Username nel campo di accesso: "+username.getText(),12,Theme.MUTED),Ui.space(10),code,Ui.space(10),Ui.label("Nuova password",12,Theme.MUTED),newPassword),"Recupera account",JOptionPane.OK_CANCEL_OPTION)==0)app.execute(()->{try(ConnectionManager c=new ConnectionManager()){c.configure(config);c.connect(host.getText(),Integer.parseInt(port.getText()),Path.of(config.getProperty("tls.truststore")),config.getProperty("tls.password"));var r=c.call("RECOVER",obj("username",username.getText(),"recovery",code.getText(),"password",new String(newPassword.getPassword())));SwingUtilities.invokeLater(()->JOptionPane.showMessageDialog(this,"Nuovo codice di recupero:\n"+s(r,"recovery")+"\nLa vecchia cache richiede la passphrase originale."));}});}
}
