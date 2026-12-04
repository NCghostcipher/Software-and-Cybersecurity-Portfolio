package cyberchat.client.ui;

import javax.swing.*;
import java.awt.*;
public final class Welcome extends SignalPanel {
    public Welcome(String name){
        super(new GridBagLayout());setBackground(Theme.BG);
        JPanel card=Ui.col(new SignalLogo(),Ui.space(22),
            Ui.title("Ciao, "+(name.isEmpty()?"":Character.toUpperCase(name.charAt(0))+name.substring(1)),32),
            Ui.space(10),Ui.label("Sto aprendo le tue conversazioni…",15,Theme.MUTED),Ui.space(20));
        JProgressBar progress=new JProgressBar();progress.setIndeterminate(!Theme.reduceMotion);progress.getAccessibleContext().setAccessibleName("Caricamento del profilo");progress.setForeground(Theme.CYAN);
        card.add(progress);add(card);
    }
    private static final class SignalLogo extends JComponent {
        private final Image logo=Icons.logo(70);
        private final Timer animation=new Timer(40,e->repaint());
        SignalLogo(){setPreferredSize(new Dimension(96,96));setMaximumSize(getPreferredSize());}
        public void addNotify(){super.addNotify();if(!Theme.reduceMotion)animation.start();}
        public void removeNotify(){animation.stop();super.removeNotify();}
        protected void paintComponent(Graphics graphics){
            var g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int angle=Theme.reduceMotion?0:(int)((System.nanoTime()/8000000L)%360);
            g.setColor(Theme.PURPLE);g.setStroke(new BasicStroke(2.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.drawArc(4,4,84,84,angle,100);
            g.setColor(Theme.CYAN);g.drawArc(4,4,84,84,angle+162,48);g.drawImage(logo,11,11,null);g.dispose();
        }
    }
}
