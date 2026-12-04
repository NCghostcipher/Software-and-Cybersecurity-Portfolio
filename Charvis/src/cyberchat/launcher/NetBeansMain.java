package cyberchat.launcher;

import cyberchat.client.ui.Theme;
import cyberchat.common.Setup;
import javax.swing.*;

/** Real start screen: no demo accounts, no implicit server startup. */
public final class NetBeansMain {
    public static void main(String[] args) throws Exception {
        if(args.length>0&&args[0].equals("--mobile")){cyberchat.companion.MobileMain.main(java.util.Arrays.copyOfRange(args,1,args.length));return;}
        if(args.length>0&&args[0].equals("--age")){cyberchat.server.AgeManager.main(java.util.Arrays.copyOfRange(args,1,args.length));return;}
        try {
            Setup.ensure();
            SwingUtilities.invokeLater(()->{Theme.install(Theme.defaults());new StartupWindow().setVisible(true);});
        }catch(Exception e){
            JOptionPane.showMessageDialog(null,e.getMessage(),"Errore di avvio Charvis",JOptionPane.ERROR_MESSAGE);
            throw e;
        }
    }
}
