package cyberchat.launcher;

import cyberchat.common.Room;
import cyberchat.client.ui.*;
import java.awt.*;
import java.util.Properties;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Second screen after choosing a profile, available before any account credentials are sent. */
public final class ConnectionChooser {
    private ConnectionChooser(){}
    public static final class Backdrop extends JPanel {
        public Backdrop(){super(new GridBagLayout());}
        protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();
            g.setPaint(new GradientPaint(0,0,new Color(0x66283B),getWidth(),getHeight(),new Color(0x1B1015)));g.fillRect(0,0,getWidth(),getHeight());g.dispose();
        }
    }
    public static Room.Address open(String profile,Properties cfg){
        JDialog dialog=new JDialog((Frame)null,"Charvis · Connessione",true);
        Room.Address[] result={null};JPanel base=form(profile,cfg,address->{result[0]=address;dialog.dispose();});
        dialog.add(new JScrollPane(base));dialog.getRootPane().setDefaultButton((JButton)base.getClientProperty("defaultButton"));dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);dialog.pack();dialog.setMinimumSize(new Dimension(460,430));dialog.setLocationRelativeTo(null);dialog.setVisible(true);return result[0];
    }
    public static JPanel form(String profile,Properties cfg,java.util.function.Consumer<Room.Address> chosen){
        Backdrop base=new Backdrop();JPanel card=new JPanel(new GridBagLayout());card.setBackground(new Color(0x26191F));card.setBorder(new EmptyBorder(25,35,25,35));
        GridBagConstraints x=new GridBagConstraints();x.gridx=0;x.gridy=0;x.weightx=1;x.fill=GridBagConstraints.HORIZONTAL;x.anchor=GridBagConstraints.WEST;x.insets=new Insets(4,0,4,0);
        java.util.function.Consumer<Component> add=j->{card.add(j,x);x.gridy++;};
        add.accept(Ui.row(8,new JLabel(new Icons("logo",32,new Color(0xFF91A1))),Ui.title("Charvis",27)));
        add.accept(Ui.title("Connetti il profilo",23));add.accept(Ui.label(profile.equals("Accedi o registrati")?"Account personale":profile,14,new Color(0xE5BCC3)));
        JRadioButton local=new JRadioButton("Rete locale",true), remote=new JRadioButton("Stanza con PIN");ButtonGroup group=new ButtonGroup();group.add(local);group.add(remote);
        add.accept(Ui.row(12,local,remote));
        JTextField host=Ui.field("Indirizzo del server"),port=Ui.field("Porta"),invite=Ui.field("PIN o invito completo");
        host.setText(cfg.getProperty("host","localhost"));port.setText(cfg.getProperty("port","7443"));
        JLabel hostLabel=new JLabel("Indirizzo dell’host"),portLabel=new JLabel("Porta"),pinLabel=new JLabel("PIN di otto cifre o invito Charvis");hostLabel.setLabelFor(host);portLabel.setLabelFor(port);pinLabel.setLabelFor(invite);
        add.accept(hostLabel);add.accept(host);add.accept(portLabel);add.accept(port);add.accept(pinLabel);add.accept(invite);
        JLabel hint=new JLabel("Sul tuo PC puoi lasciare localhost.");add.accept(hint);
        pinLabel.setVisible(false);invite.setVisible(false);
        Runnable mode=()->{boolean pin=remote.isSelected();pinLabel.setVisible(pin);invite.setVisible(pin);hint.setText(pin?"L’invito completo contiene indirizzo e porta.":"Sul tuo PC puoi lasciare localhost.");base.revalidate();Window w=SwingUtilities.getWindowAncestor(base);if(w!=null)w.pack();(pin?invite:host).requestFocusInWindow();};
        local.addActionListener(e->mode.run());remote.addActionListener(e->mode.run());
        JButton connect=Ui.primary("Connetti",()->{
            try{
                Room.Address r=remote.isSelected()&&invite.getText().strip().startsWith("charvis://")?Room.parse(invite.getText(),"localhost",7443):
                    remote.isSelected()?Room.parse(invite.getText(),host.getText().strip(),Integer.parseInt(port.getText().strip())):new Room.Address(host.getText().strip(),Integer.parseInt(port.getText().strip()),"","");
                if(r.fingerprint().isEmpty()&&!(r.host().equals("localhost")||r.host().equals("127.0.0.1")||r.host().equals("::1"))){
                    final Room.Address target=r;base.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));String hash;
                    try{hash=Room.inspect(target.host(),target.port());}finally{base.setCursor(Cursor.getDefaultCursor());}
                    JTextArea fingerprint=new JTextArea(hash);fingerprint.setEditable(false);fingerprint.setLineWrap(true);fingerprint.setColumns(30);
                    if(JOptionPane.showConfirmDialog(base,Ui.col(new JLabel("Confronta con l’impronta nella finestra Stanza dell’host."),fingerprint),"Identità dell’host",JOptionPane.OK_CANCEL_OPTION)!=0)return;
                    r=new Room.Address(target.host(),target.port(),target.pin(),hash);
                }
                chosen.accept(r);
            }catch(Exception e){Ui.error(base,e);}
        });
        add.accept(connect);base.setBorder(new EmptyBorder(32,62,32,62));base.add(card);base.putClientProperty("defaultButton",connect);return base;
    }
}
