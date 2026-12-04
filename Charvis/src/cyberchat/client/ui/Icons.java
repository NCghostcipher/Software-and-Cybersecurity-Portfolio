package cyberchat.client.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** Original, code-native vector icon set and open-C chat identity. */
public final class Icons implements Icon {
    private final String kind;private final int size;private final Color color;
    public Icons(String kind,int size,Color color){this.kind=kind;this.size=size;this.color=color;}
    public Icons tinted(Color tint){return new Icons(kind,size,tint);}
    public int getIconWidth(){return size;}public int getIconHeight(){return size;}
    public void paintIcon(Component c,Graphics graphics,int x,int y){Graphics2D g=(Graphics2D)graphics.create();g.translate(x,y);g.scale(size/24d,size/24d);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(color);g.setStroke(new BasicStroke(1.65f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(kind){
            case "logo":g.setPaint(new GradientPaint(2,0,Theme.CYAN,23,24,Theme.PURPLE));Path2D p=new Path2D.Double();p.moveTo(19,6);p.lineTo(14,2);p.lineTo(5,4);p.lineTo(2,12);p.lineTo(6,20);p.lineTo(10,19);p.lineTo(9,23);p.lineTo(18,19);p.lineTo(21,14);g.setStroke(new BasicStroke(2.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(p);g.fill(new Ellipse2D.Double(17,4,4,4));g.fill(new Ellipse2D.Double(19,11,4,4));break;
            case "chat":g.drawRoundRect(3,3,18,15,5,5);g.drawLine(7,18,5,22);g.drawLine(5,22,12,18);g.drawLine(7,8,17,8);g.drawLine(7,12,14,12);break;
            case "group":g.drawOval(7,3,8,8);g.drawArc(3,13,16,12,0,180);g.drawArc(14,5,7,7,250,240);g.drawArc(15,15,8,8,0,90);break;
            case "channel":g.draw(new Line2D.Double(3,10,18,4));g.draw(new Line2D.Double(18,4,18,18));g.drawLine(18,18,3,12);g.drawLine(3,10,3,12);g.drawLine(6,14,8,21);g.drawLine(8,21,11,21);g.drawArc(18,6,5,9,270,180);break;
            case "status":g.setStroke(new BasicStroke(2f));for(int a=0;a<360;a+=90)g.drawArc(3,3,18,18,a+12,65);g.fillOval(8,8,8,8);break;
            case "phone":Path2D ph=new Path2D.Double();ph.moveTo(7,3);ph.lineTo(3,5);ph.curveTo(2,12,12,22,19,21);ph.lineTo(21,17);ph.lineTo(16,14);ph.lineTo(14,17);ph.curveTo(10,15,8,12,7,9);ph.lineTo(10,7);ph.closePath();g.draw(ph);break;
            case "video":g.drawRoundRect(2,5,14,14,3,3);g.drawPolygon(new int[]{16,22,22,16},new int[]{9,5,19,15},4);break;
            case "search":g.drawOval(3,3,13,13);g.drawLine(14,14,21,21);break;
            case "settings":g.drawOval(8,8,8,8);for(int a=0;a<360;a+=45){double r=Math.toRadians(a);g.drawLine((int)(12+8*Math.cos(r)),(int)(12+8*Math.sin(r)),(int)(12+10*Math.cos(r)),(int)(12+10*Math.sin(r)));}g.drawOval(3,3,18,18);break;
            case "plus":g.drawLine(12,5,12,19);g.drawLine(5,12,19,12);break;
            case "send":g.drawPolygon(new int[]{3,22,3,7},new int[]{3,12,21,12},4);g.drawLine(7,12,17,12);break;
            case "clip":g.rotate(-.6,12,12);g.drawRoundRect(5,2,13,20,7,7);g.drawRoundRect(9,5,5,14,3,3);break;
            case "mic":g.drawRoundRect(8,2,8,13,7,7);g.drawArc(5,7,14,11,180,180);g.drawLine(12,18,12,22);g.drawLine(8,22,16,22);break;
            case "emoji":g.drawOval(3,3,18,18);g.fillOval(7,8,2,2);g.fillOval(15,8,2,2);g.drawArc(7,10,10,7,180,180);break;
            case "info":g.drawOval(3,3,18,18);g.drawLine(12,11,12,17);g.fillOval(11,6,2,2);break;
            case "check":g.drawLine(4,12,9,17);g.drawLine(9,17,20,6);break;
            case "bookmark":g.drawPolygon(new int[]{6,18,18,12,6},new int[]{3,3,22,17,22},5);break;
            case "lock":g.drawRoundRect(4,10,16,11,3,3);g.drawArc(8,2,8,15,0,180);g.drawLine(12,14,12,17);break;
            case "file":g.drawRoundRect(4,2,16,20,2,2);g.drawLine(8,9,16,9);g.drawLine(8,13,16,13);g.drawLine(8,17,13,17);break;
            case "back":g.drawLine(15,5,8,12);g.drawLine(8,12,15,19);break;
            case "close":g.drawLine(6,6,18,18);g.drawLine(18,6,6,18);break;
            case "more":g.fillOval(4,10,3,3);g.fillOval(11,10,3,3);g.fillOval(18,10,3,3);break;
            case "palette":g.drawOval(3,3,18,18);g.fillOval(7,6,3,3);g.fillOval(13,5,3,3);g.fillOval(16,11,3,3);g.fillOval(6,12,3,3);break;
            case "logout":g.drawLine(13,3,4,3);g.drawLine(4,3,4,21);g.drawLine(4,21,13,21);g.drawLine(10,12,22,12);g.drawLine(18,8,22,12);g.drawLine(18,16,22,12);break;
            default:g.drawRoundRect(4,4,16,16,4,4);g.drawLine(8,12,16,12);
        }g.dispose();
    }
    public static java.awt.image.BufferedImage logo(int n){java.awt.image.BufferedImage im=new java.awt.image.BufferedImage(n,n,java.awt.image.BufferedImage.TYPE_INT_ARGB);new Icons("logo",n,Theme.CYAN).paintIcon(null,im.getGraphics(),0,0);return im;}
}
