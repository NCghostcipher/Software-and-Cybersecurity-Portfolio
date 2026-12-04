package cyberchat.client.ui;
import cyberchat.client.controller.ChatController;
import com.google.gson.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import static cyberchat.common.Json.*;

/** Mercurio's shared drawing surface, transported as encrypted, ordered strokes. */
final class BoardPage extends DeskPage{
    private final String cid;
    private final Paper paper=new Paper();
    private final JComboBox<String> ink=new JComboBox<>(new String[]{"Nero","Rubino","Blu","Gomma"});
    private final Color[] palette={Color.decode("#261723"),Color.decode("#A51D49"),Color.decode("#1856A5"),Color.WHITE};
    private final JSpinner width=new JSpinner(new SpinnerNumberModel(4,1,24,1));
    private long cursor;private boolean loading,dirty;
    BoardPage(ChatController a,String cid){super(a,"Lavagna · "+a.conversationName(a.conversation(cid)));this.cid=cid;}
    void load(){addRow(Ui.row(6,field("Strumento",ink),field("Spessore",width),Ui.button("Salva PNG",this::export),Ui.button("Pulisci",()->{
        if(JOptionPane.showConfirmDialog(this,"Cancellare il disegno della conversazione?","Lavagna",JOptionPane.YES_NO_OPTION)==0)app.send(cid,"ink_clear",obj("clear",true),"",0);
    })));addRow(paper);addRow(paragraph("Disegna con il mouse. Da tastiera, usa le frecce per muovere il cursore e spazio per iniziare o terminare un tratto."));refresh();}
    void live(JsonObject e){if(s(e,"type").equals("ink_changed")&&cid.equals(s(e,"conversationId")))refresh();}
    private void refresh(){if(loading){dirty=true;return;}loading=true;dirty=false;long after=cursor;
        work(()->{try{var page=app.network.call("INK_READ",obj("conversationId",cid,"since",after));for(var v:a(page,"items")){var m=v.getAsJsonObject();m.add("stroke",app.crypto.decrypt(m));}return page;}
            catch(Exception e){SwingUtilities.invokeLater(()->loading=false);throw e;}},r->{
            long clear=l(r,"clear");if(clear>cursor){paper.wipe();cursor=clear;}
            for(var v:a(r,"items")){var m=v.getAsJsonObject();paper.paintStroke(o(m,"stroke"));cursor=l(m,"sequence");}
            paper.repaint();loading=false;if(dirty||a(r,"items").size()==8)refresh();
        });}
    private void export(){var pick=new JFileChooser();pick.setSelectedFile(new java.io.File("Lavagna.png"));if(pick.showSaveDialog(this)!=0)return;
        var file=pick.getSelectedFile();if(file.exists()&&JOptionPane.showConfirmDialog(this,"Sostituire il file?","Salva PNG",JOptionPane.YES_NO_OPTION)!=0)return;
        try{ImageIO.write(paper.image,"png",file);status.setText("Disegno salvato.");}catch(Exception e){Ui.error(this,e);}}
    private final class Paper extends JPanel{
        final BufferedImage image=new BufferedImage(1000,600,BufferedImage.TYPE_INT_RGB);
        final List<Point> points=new ArrayList<>();Point cursorPoint=new Point(500,300);boolean drawing;
        Paper(){setFocusable(true);setPreferredSize(new Dimension(640,380));getAccessibleContext().setAccessibleName("Foglio condiviso. Frecce per spostare il cursore, spazio per disegnare.");wipe();
            var mouse=new MouseAdapter(){Point position(MouseEvent e){return new Point(Math.clamp(Math.round(1000f*e.getX()/Math.max(1,getWidth())),0,999),Math.clamp(Math.round(600f*e.getY()/Math.max(1,getHeight())),0,599));}
                public void mousePressed(MouseEvent e){requestFocusInWindow();cursorPoint=position(e);start();}public void mouseDragged(MouseEvent e){if(drawing)addPoint(position(e));}
                public void mouseReleased(MouseEvent e){if(drawing){addPoint(position(e));finish();}}};addMouseListener(mouse);addMouseMotionListener(mouse);
            for(String key:new String[]{"LEFT","RIGHT","UP","DOWN","SPACE"}){getInputMap().put(KeyStroke.getKeyStroke(key),key);getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){
                if(key.equals("SPACE")){if(drawing)finish();else start();return;}var p=new Point(Math.clamp(cursorPoint.x+(key.equals("LEFT")?-10:key.equals("RIGHT")?10:0),0,999),Math.clamp(cursorPoint.y+(key.equals("UP")?-10:key.equals("DOWN")?10:0),0,599));
                if(drawing)addPoint(p);else{cursorPoint=p;repaint();}}});}}
        void wipe(){var graphics=image.createGraphics();graphics.setColor(Color.WHITE);graphics.fillRect(0,0,1000,600);graphics.dispose();}
        void start(){points.clear();drawing=true;points.add(cursorPoint);repaint();}
        void addPoint(Point p){cursorPoint=p;if(points.size()<1000&&(points.isEmpty()||!points.getLast().equals(p)))points.add(p);repaint();}
        void finish(){if(points.isEmpty())return;var path=new JsonArray();points.forEach(p->{path.add(p.x);path.add(p.y);});app.send(cid,"ink",obj("color",ink.getSelectedIndex(),"width",width.getValue(),"path",path),"",0);drawing=false;points.clear();repaint();}
        void draw(Graphics2D g,List<Point> pts,int color,int width){if(pts.isEmpty())return;g.setColor(palette[Math.clamp(color,0,3)]);g.setStroke(new BasicStroke(Math.clamp(width,1,24),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Point last=pts.getFirst();for(Point p:pts){g.drawLine(last.x,last.y,p.x,p.y);last=p;}}
        void paintStroke(JsonObject s){var path=a(s,"path");List<Point> pts=new ArrayList<>();try{for(int i=0;i+1<Math.min(2000,path.size());i+=2)pts.add(new Point(Math.clamp(path.get(i).getAsInt(),0,999),Math.clamp(path.get(i+1).getAsInt(),0,599)));
            var g=image.createGraphics();draw(g,pts,(int)l(s,"color"),(int)l(s,"width"));g.dispose();}catch(RuntimeException ignored){}}
        protected void paintComponent(Graphics graphics){super.paintComponent(graphics);var g=(Graphics2D)graphics.create();g.scale(getWidth()/1000d,getHeight()/600d);g.drawImage(image,0,0,null);
            if(drawing)draw(g,points,ink.getSelectedIndex(),(Integer)width.getValue());if(isFocusOwner()){g.setStroke(new BasicStroke(3));g.setColor(Color.BLACK);g.drawOval(cursorPoint.x-8,cursorPoint.y-8,16,16);g.drawRect(2,2,995,595);}g.dispose();}
    }
}
