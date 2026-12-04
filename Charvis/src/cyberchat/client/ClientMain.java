package cyberchat.client;

import cyberchat.common.*;
import cyberchat.client.controller.*;
import cyberchat.client.ui.*;
import cyberchat.client.media.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.*;
import static cyberchat.common.Json.*;

public final class ClientMain {
    public static void main(String[] args) throws Exception {
        Setup.ensure();launch(args,Setup.load());
    }
    public static void launch(String[] args,Properties config) throws Exception {
        Theme.install(Theme.defaults());
        for(String key:new String[]{"awt.useSystemAAFontSettings","swing.aatext"})System.setProperty(key,"true");

        SwingUtilities.invokeLater(()->{ChatController app=new ChatController();JFrame frame=new JFrame("Charvis");frame.setIconImage(Icons.logo(128));frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);frame.setSize(1440,900);frame.setMinimumSize(new Dimension(720,600));frame.setLocationRelativeTo(null);
            frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){app.close();}});
            frame.addWindowFocusListener(new WindowAdapter(){public void windowGainedFocus(WindowEvent e){app.visible=true;app.opened(app.activeId);}public void windowLostFocus(WindowEvent e){app.visible=false;}});
            if(SystemTray.isSupported()){try{TrayIcon tray=new TrayIcon(Icons.logo(32),"Charvis");tray.setImageAutoSize(true);SystemTray.getSystemTray().add(tray);tray.addActionListener(e->{frame.setVisible(true);frame.toFront();});app.onNotification=n->tray.displayMessage(s(n,"title"),s(n,"text"),TrayIcon.MessageType.INFO);frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){SystemTray.getSystemTray().remove(tray);}});}catch(Exception ignored){}}
            Runnable show=()->{try{Path fonts=app.vault.folder.resolve("fonts");if(Files.isDirectory(fonts))try(var paths=Files.list(fonts)){paths.forEach(f->{try{GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Font.createFont(Font.TRUETYPE_FONT,f.toFile()));}catch(Exception ignored){}});}}catch(Exception ignored){}Theme.install(app.theme(""));MainView view=new MainView(app);CallManager calls=new CallManager(app,frame,config);view.setCallHandler(calls::start);var companion=new cyberchat.companion.CompanionWindow(app,config,calls::busy);view.setSocial(companion);frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){companion.close();calls.close();}});frame.setContentPane(view);frame.revalidate();frame.repaint();app.opened(app.activeId);};
            frame.setContentPane(new LoginPanel(frame,app,config,show));frame.setVisible(true);
        });
    }
}
