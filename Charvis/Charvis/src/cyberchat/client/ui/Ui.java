package cyberchat.client.ui;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.geom.*;

public final class Ui {
    private Ui(){}
    public static JPanel panel(LayoutManager l,Color bg){JPanel p=new JPanel(l);p.setBackground(bg);return p;}
    public static JPanel row(int gap,Component... items){JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,gap,0));p.setOpaque(false);for(Component c:items)p.add(c);return p;}
    public static JPanel col(Component... items){JPanel p=new JPanel(){@Override protected void addImpl(Component c,Object constraints,int index){if(c instanceof JComponent jc)jc.setAlignmentX(Component.LEFT_ALIGNMENT);super.addImpl(c,constraints,index);}};p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setOpaque(false);for(Component c:items){if(c instanceof JComponent jc)jc.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(c);}return p;}
    public static JLabel label(String text,int size,Color color){JLabel l=new JLabel(text);l.setFont(Theme.font(size,Font.PLAIN));l.setForeground(color);return l;}
    public static JLabel title(String text,int size){JLabel l=label(text,size,Theme.TEXT);l.setFont(Theme.font(size,Font.BOLD));return l;}
    public static JButton button(String text,Runnable action){JButton b=new JButton(text);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.setFocusPainted(true);b.addActionListener(e->action.run());b.setMargin(new Insets(9,16,9,16));return b;}
    public static JButton primary(String text,Runnable action){JButton b=button(text,action);b.setBackground(Theme.CYAN);b.setForeground(Theme.contrast(Theme.CYAN,Color.BLACK)>4.5?Color.BLACK:Color.WHITE);b.setFont(Theme.font(13,Font.BOLD));b.putClientProperty("JButton.buttonType","roundRect");return b;}
    public static JButton icon(String kind,String tooltip,Runnable action){JButton b=button("",action);b.setIcon(new Icons(kind,21,Theme.MUTED));b.setToolTipText(tooltip);b.getAccessibleContext().setAccessibleName(tooltip);b.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));b.setContentAreaFilled(false);b.setPreferredSize(new Dimension(42,42));return b;}
    public static JTextField field(String placeholder){JTextField f=new JTextField();f.putClientProperty("JTextField.placeholderText",placeholder);f.getAccessibleContext().setAccessibleName(placeholder);f.setMargin(new Insets(10,12,10,12));f.setPreferredSize(new Dimension(220,42));return f;}
    public static JScrollPane scroll(Component c){JScrollPane s=new JScrollPane(c);s.setBorder(BorderFactory.createEmptyBorder());s.getVerticalScrollBar().setUnitIncrement(24);s.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);s.setOpaque(false);s.getViewport().setOpaque(false);return s;}
    public static void pad(JComponent c,int t,int l,int b,int r){c.setBorder(new EmptyBorder(t,l,b,r));}
    public static JPanel heading(String title,String icon){
        SignalPanel band=new SignalPanel(new BorderLayout());pad(band,14,18,14,18);
        band.add(row(10,new JLabel(new Icons(icon,22,Theme.CYAN)),title(title,22)),BorderLayout.WEST);
        band.setMaximumSize(new Dimension(Integer.MAX_VALUE,58));return band;
    }
    public static Component space(int h){return Box.createRigidArea(new Dimension(0,h));}
    public static void keyboardAction(JComponent component,String name,String key,Runnable action){
        component.setFocusable(true);component.getAccessibleContext().setAccessibleName(name);
        var border=component.getBorder();
        component.addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){component.setBorder(new CompoundBorder(new LineBorder(Theme.CYAN,2),border));}
            public void focusLost(FocusEvent e){component.setBorder(border);}
        });
        component.getInputMap().put(KeyStroke.getKeyStroke(key),"activate");component.getActionMap().put("activate",new AbstractAction(){public void actionPerformed(ActionEvent e){action.run();}});
    }
    public static void error(Component parent,Throwable e){Throwable t=e;while(t.getCause()!=null)t=t.getCause();JOptionPane.showMessageDialog(parent,t.getMessage()==null?"Operazione non riuscita":t.getMessage(),"Charvis",JOptionPane.WARNING_MESSAGE);}
    public static final class Avatar extends JComponent {
        public Image photo;
        private final String name;private final Color color;private final int size;public boolean online;
        public Avatar(String name,String hex,int size){this.name=name;this.size=size;Color c;try{c=Color.decode(hex);}catch(Exception e){c=Theme.PURPLE;}color=c;setPreferredSize(new Dimension(size,size));setMinimumSize(getPreferredSize());setMaximumSize(getPreferredSize());getAccessibleContext();setToolTipText(name);}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setPaint(new GradientPaint(0,0,color,size,size,color.darker().darker()));g.fillRoundRect(1,1,size-2,size-2,size,size);if(photo==null){Shape saved=g.getClip();g.clip(new Ellipse2D.Float(1,1,size-2,size-2));g.setColor(new Color(255,255,255,32));int shift=Math.floorMod(name.hashCode(),9);for(int k=0;k<4;k++){int d=size/2+k*size/5;g.drawOval(size/2-shift,size/3-d/2,d,d);}g.setClip(saved);}g.setColor(new Color(255,255,255,25));g.drawRoundRect(1,1,size-3,size-3,size,size);g.setColor(Color.WHITE);g.setFont(Theme.font(size/3,Font.BOLD));String[] words=name.strip().split("\\s+");String initials=name.isEmpty()?"?":words[0].substring(0,1)+(words.length>1?words[words.length-1].substring(0,1):"");initials=initials.toUpperCase();FontMetrics fm=g.getFontMetrics();g.drawString(initials,(size-fm.stringWidth(initials))/2,(size-fm.getHeight())/2+fm.getAscent());if(photo!=null){Shape clip=g.getClip();g.clip(new java.awt.geom.RoundRectangle2D.Float(1,1,size-2,size-2,size,size));int iw=photo.getWidth(null),ih=photo.getHeight(null);if(iw>0&&ih>0){double scale=size/(double)Math.min(iw,ih);int w=(int)(iw*scale),h=(int)(ih*scale);g.drawImage(photo,(size-w)/2,(size-h)/2,w,h,null);}g.setClip(clip);}if(online){g.setColor(Theme.SIDEBAR);g.fillOval(size-13,size-13,13,13);g.setColor(new Color(0x4ADE80));g.fillOval(size-10,size-10,8,8);}g.dispose();}
    }
    public static class Card extends JPanel {
        public int radius=18;public Color fill;
        public Card(LayoutManager l,Color fill){super(l);this.fill=fill;setOpaque(false);}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(fill);g.fillRoundRect(0,0,getWidth(),getHeight(),radius,radius);if(fill.getAlpha()>0){g.setColor(new Color(145,186,210,40));g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);}g.dispose();super.paintComponent(graphics);}
    }
}
