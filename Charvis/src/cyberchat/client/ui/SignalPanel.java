package cyberchat.client.ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import javax.swing.JPanel;

/** Scalable cover artwork, shared by the workspace and account screens. */
public class SignalPanel extends JPanel {
    public SignalPanel(LayoutManager layout){super(layout);setOpaque(false);}
    @Override protected void paintComponent(Graphics graphics){
        Graphics2D g=(Graphics2D)graphics.create();int w=getWidth(),h=getHeight();
        boolean light=Theme.BG.getRed()>150;
        Color base=Theme.BG;
        boolean contrast=base.equals(Color.BLACK);
        g.setPaint(new GradientPaint(0,0,base,w,h,contrast?Color.BLACK:light?new Color(0xF3D5DA):new Color(0x642D43)));
        g.fillRect(0,0,w,h);
        if(!contrast){
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int x=w*9/10,y=h*2/3;
            for(int i=0;i<8;i++){int r=60+i*20;g.setColor(new Color(255,163,172,35-i*3));g.drawOval(x-r,y-r,r*2,r*2);}
            g.setColor(new Color(255,188,194,23));for(int j=9;j<h;j+=13)for(int i=w/2;i<w;i+=13)g.fillRect(i,j,1,1);
        }
        g.dispose();
    }
}
