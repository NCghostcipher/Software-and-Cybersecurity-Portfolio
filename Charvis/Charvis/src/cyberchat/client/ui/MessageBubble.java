package cyberchat.client.ui;

import cyberchat.client.controller.*;
import com.google.gson.*;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.time.*;
import java.time.format.*;
import static cyberchat.common.Json.*;

public final class MessageBubble extends Ui.Card {
    private final JsonObject theme;private final boolean mine;
    public MessageBubble(JsonObject m,JsonObject theme,ChatController app,int maxWidth,java.util.function.Consumer<JsonObject> menu,java.util.function.Consumer<JsonObject> download){
        super(new BorderLayout(0,4),Theme.color(theme,s(m,"sender").equals(app.userId)?"sent":"received"));this.theme=theme;mine=s(m,"sender").equals(app.userId);radius=(int)l(theme,"radius")*2;int padding=(int)l(theme,"padding");Ui.pad(this,padding,padding,10,padding);
        JsonObject content=o(m,"content");Color text=Theme.color(theme,mine?"sentText":"receivedText");
        JPanel header=Ui.col();
        if(!mine){JLabel sender=Ui.label(app.name(s(m,"sender")),12,Theme.color(theme,"accent"));sender.setFont(Theme.font(12,Font.BOLD));header.add(sender);}
        if(!s(content,"replyText").isEmpty()){Ui.Card quote=new Ui.Card(new BorderLayout(),new Color(0,0,0,28));Ui.pad(quote,7,10,7,10);quote.add(Ui.label("↳  "+clip(s(content,"replyText"),56),12,text));header.add(Ui.space(5));header.add(quote);}
        if(b(content,"forwarded"))header.add(Ui.label("↗  Inoltrato",11,text));if(header.getComponentCount()>0)add(header,BorderLayout.NORTH);
        JPanel body=Ui.col();String message=s(content,"text");
        if(b(content,"deleted"))message="Messaggio eliminato";
        int fs=(int)l(theme,"fontSize");int width=Math.max(140,Math.min(maxWidth,new Font(s(theme,"font"),Font.PLAIN,fs).getStringBounds(message,new java.awt.font.FontRenderContext(null,true,true)).getBounds().width+6));
        if(s(m,"kind").equals("file")&&!b(content,"deleted")){width=Math.min(maxWidth,325);JPanel f=Ui.row(10,new JLabel(new Icons("file",32,text)),Ui.col(Ui.label(clip(s(content,"name"),29),14,text),Ui.space(5),Ui.label(formatSize(l(content,"size"))+"  ·  Allegato cifrato",11,text)));body.add(f);ChatMedia.controls(body,m,app);JButton save=Ui.button("Scarica allegato",()->download.accept(m));save.setForeground(Theme.TEXT);save.setOpaque(false);body.add(Ui.space(8));body.add(save);}
        else{
            JEditorPane textPane=new JEditorPane("text/html",html(message,text,s(theme,"font"),fs,b(theme,"bold")));textPane.setEditable(false);textPane.setOpaque(false);textPane.setBorder(null);textPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);textPane.setFont(new Font(s(theme,"font"),b(theme,"bold")?Font.BOLD:Font.PLAIN,fs));textPane.setForeground(text);textPane.setSize(new Dimension(Math.max(170,width),10000));int height=textPane.getPreferredSize().height;textPane.setPreferredSize(new Dimension(Math.max(170,width),height));textPane.setMaximumSize(new Dimension(Math.max(170,width),height));
            textPane.addHyperlinkListener(e->{if(e.getEventType()==javax.swing.event.HyperlinkEvent.EventType.ACTIVATED&&e.getURL()!=null){if(JOptionPane.showConfirmDialog(this,"Aprire "+e.getURL().getHost()+" nel browser?","Apri collegamento",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION)try{Desktop.getDesktop().browse(e.getURL().toURI());}catch(Exception ex){Ui.error(this,ex);}}});body.add(textPane);
        }
        if(s(m,"kind").equals("poll")){
            body.add(Ui.space(8));width=Math.min(maxWidth,340);JsonArray options=a(content,"options");JsonObject votes=o(m,"votes");for(int i=0;i<options.size();i++){final int index=i;int count=0;for(JsonElement v:votes.asMap().values())if(v.getAsInt()==i)count++;boolean selected=votes.has(app.userId)&&votes.get(app.userId).getAsInt()==i;JButton b=Ui.button((selected?"✓  ":"")+options.get(i).getAsString()+"     "+count,()->app.send(s(m,"conversation_id"),"vote",obj("option",index),s(m,"id"),0));b.setForeground(Theme.TEXT);b.setBackground(Theme.PANEL);b.setAlignmentX(LEFT_ALIGNMENT);body.add(Ui.space(7));body.add(b);JProgressBar bar=new JProgressBar(0,Math.max(1,votes.size()));bar.setValue(count);bar.setForeground(mine?text:Theme.color(theme,"accent"));bar.setMaximumSize(new Dimension(260,4));body.add(bar);}body.add(Ui.space(5));body.add(Ui.label(votes.size()+" voti · voto visibile ai membri",11,text));
        }
        if(s(m,"kind").equals("event")){body.add(Ui.space(5));body.add(Ui.label(s(content,"date")+"  ·  "+s(content,"place"),12,text));for(String answer:new String[]{"Partecipo","Forse","Non partecipo"}){JButton b=Ui.button(answer,()->app.send(s(m,"conversation_id"),"rsvp",obj("answer",answer),s(m,"id"),0));b.setForeground(Theme.TEXT);body.add(Ui.space(4));body.add(b);}if(o(m,"rsvp").size()>0)body.add(Ui.label(o(m,"rsvp").size()+" risposte",11,text));}
        add(body,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout());footer.setOpaque(false);String reactions=String.join("  ",o(m,"reactions").asMap().values().stream().map(JsonElement::getAsString).distinct().toList());footer.add(Ui.label(reactions,13,text),BorderLayout.WEST);
        String time=DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(l(m,"created")));String receipt="";
        if(mine){int readers=0,delivered=0,others=0;for(JsonElement e:a(app.conversation(s(m,"conversation_id")),"members")){JsonObject member=e.getAsJsonObject();if(s(member,"id").equals(app.userId))continue;others++;if(l(member,"read_seq")>=l(m,"sequence"))readers++;if(l(member,"delivered_seq")>=l(m,"sequence"))delivered++;}receipt=others>0&&readers==others?"  ✓✓ Letto":others>0&&delivered==others?"  ✓✓":"  ✓";}
        JLabel meta=Ui.label((b(m,"edited")?"modificato · ":"")+time+receipt,10,new Color(text.getRed(),text.getGreen(),text.getBlue(),190));footer.add(meta,BorderLayout.EAST);add(footer,BorderLayout.SOUTH);
        Ui.keyboardAction(this,app.name(s(m,"sender"))+" · "+s(content,"text"),"shift F10",()->menu.accept(m));final java.util.function.Consumer<JsonObject> action=menu;MouseAdapter listener=new MouseAdapter(){private void show(MouseEvent e){if(e.isPopupTrigger())action.accept(m);}@Override public void mousePressed(MouseEvent e){show(e);}@Override public void mouseReleased(MouseEvent e){show(e);}};attach(this,listener);
        setMaximumSize(new Dimension(Math.max(width,200)+padding*2,10000));
    }
    private void attach(Component c,MouseAdapter a){c.addMouseListener(a);if(c instanceof Container co)for(Component child:co.getComponents())attach(child,a);}
    @Override protected void paintComponent(Graphics graphics){if(mine&&b(theme,"gradient")){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setPaint(new GradientPaint(0,0,Theme.color(theme,"sent"),getWidth(),getHeight(),Theme.color(theme,"sent2")));g.fillRoundRect(0,0,getWidth(),getHeight(),radius,radius);g.dispose();Color old=fill;fill=new Color(0,0,0,0);super.paintComponent(graphics);fill=old;}else super.paintComponent(graphics);}
    public static String formatSize(long n){return n>=1048576?String.format("%.1f MiB",n/1048576d):n>=1024?String.format("%.0f KiB",n/1024d):n+" B";}
    public static String clip(String s,int n){return s.length()>n?s.substring(0,n-1)+"…":s;}
    public static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    public static String html(String message,Color color,String font,int size,boolean bold){String t=escape(message);t=t.replaceAll("`([^`\\n]+)`","<code>$1</code>").replaceAll("\\*\\*([^*\\n]+)\\*\\*","<b>$1</b>").replaceAll("\\*([^*\\n]+)\\*","<i>$1</i>").replaceAll("~~([^~\\n]+)~~","<s>$1</s>");t=t.replaceAll("(https?://[a-zA-Z0-9./_?=&amp;%#:+~-]+)","<a href=\"$1\" style=\"color:#67E8F9\">$1</a>");return "<html><body style='margin:0;color:"+String.format("#%06x",color.getRGB()&0xFFFFFF)+";font-family:"+escape(font)+";font-size:"+size+"pt;"+(bold?"font-weight:bold;":"")+"'>"+t.replace("\n","<br>")+"</body></html>";}
}
