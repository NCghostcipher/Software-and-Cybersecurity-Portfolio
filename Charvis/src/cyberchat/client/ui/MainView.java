package cyberchat.client.ui;

import cyberchat.client.controller.*;
import cyberchat.client.service.*;
import com.google.gson.*;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.datatransfer.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;
import static cyberchat.common.Json.*;

/** Adaptive Swing workspace: rail, conversation list, timeline and optional information pane. */
public final class MainView extends WorkspaceForm {
    public final ChatController app;
    private final JPanel list=Ui.col(),center=Ui.panel(new BorderLayout(),Theme.BG),info=Ui.panel(new BorderLayout(),Theme.SIDEBAR);
    private final JPanel sidebar=Ui.panel(new BorderLayout(),Theme.SIDEBAR),header=new SignalPanel(new BorderLayout());
    private final JTextField search=Ui.field("Cerca una conversazione…");
    public final JTextArea composer=new JTextArea(2,25){
        protected void paintComponent(Graphics graphics){super.paintComponent(graphics);if(getText().isEmpty()){graphics.setColor(Theme.MUTED);graphics.setFont(getFont());graphics.drawString("Scrivi un messaggio…",getInsets().left,getInsets().top+getFontMetrics(getFont()).getAscent());}}
    };
    private final JLabel connection=Ui.label("",11,Theme.MUTED),typing=Ui.label("",11,Theme.CYAN),reply=Ui.label("",12,Theme.CYAN);
    private final JPanel replyRow=Ui.row(6,reply);
    private final JButton send;
    private final CardLayout pages=new CardLayout();
    private JPanel timeline;private JScrollPane history;
    private String active="",section="chat",filter="Tutte",replyId="",replyText="",messageQuery="",renderToken="";
    private java.util.function.Consumer<String> callHandler=k->{};
    private JSplitPane split;
    private cyberchat.companion.CompanionWindow companion;
    public void setSocial(cyberchat.companion.CompanionWindow value){companion=value;}
    private void social(String route){if(companion!=null)companion.show(this,route);}
    private final javax.swing.Timer typingStop=new javax.swing.Timer(1700,e->stopTyping());
    private String writingCid="";private long lastTyping;
    private void stopTyping(){typingStop.stop();if(!writingCid.isEmpty())app.typing(writingCid,false);writingCid="";}
    private void draftChanged(){if(active.isEmpty()||!composer.isFocusOwner())return;
        app.draft(active,composer.getText());if(composer.getText().isBlank()||!b(app.theme(active),"typing")){stopTyping();return;}
        if(!writingCid.equals(active))stopTyping();long now=System.currentTimeMillis();
        if(writingCid.isEmpty()||now-lastTyping>1400){writingCid=active;lastTyping=now;app.typing(active,true);}
        typingStop.restart();
    }
    private void openSocial(String post){SocialPage page=new SocialPage(app,route->{if(companion!=null)companion.desktop(this,route);});page.initialPost(post);page.open(this);}
    private void room(){app.execute(()->{var r=app.network.call("ROOM_INFO",obj());SwingUtilities.invokeLater(()->{
        var code=new JTextArea("PIN  "+s(r,"pin")+"\n\n"+s(r,"invite")+"\n\nImpronta TLS\n"+s(r,"fingerprint"),7,38);code.setLineWrap(true);code.setWrapStyleWord(true);code.setEditable(false);code.getAccessibleContext().setAccessibleName("PIN, indirizzo stanza e impronta TLS");
        if(JOptionPane.showOptionDialog(this,code,"Invita nella stanza",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,new String[]{"Copia invito","Chiudi"},"Copia invito")==0)Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s(r,"invite")),null);
    });});}
    private void applyGlobal(){if(SwingUtilities.getWindowAncestor(this) instanceof JFrame frame){String chosen=active;MainView updated=new MainView(app);updated.setCallHandler(callHandler);updated.setSocial(companion);frame.setContentPane(updated);updated.select(chosen);frame.revalidate();frame.repaint();}}
    private void accessibility(){
        var t=app.theme("");var scale=new JComboBox<>(new Integer[]{100,125,150,175,200});scale.setSelectedItem((int)l(t,"uiScale"));var high=new JCheckBox("Alto contrasto",s(t,"mode").equals("Alto contrasto"));var motion=new JCheckBox("Riduci animazioni",b(t,"reduceMotion"));
        var form=Ui.col(DeskPage.field("Dimensione di testo e controlli (%)",scale),high,motion,Ui.space(10),DeskPage.paragraph("Tab e Maiusc+Tab spostano il focus. Alt+1 apre i messaggi, Alt+2 il social e Alt+3 i giochi."));
        if(JOptionPane.showConfirmDialog(this,form,"Accessibilità",JOptionPane.OK_CANCEL_OPTION)!=0)return;
        boolean was=s(t,"mode").equals("Alto contrasto");if(high.isSelected()&&!was){app.local().add("primaContrasto",t.deepCopy());t=Theme.merge(t,Theme.preset("Accessibile"));}else if(!high.isSelected()&&was)t=Theme.merge(Theme.defaults(),o(app.local(),"primaContrasto"));
        t.addProperty("reduceMotion",motion.isSelected());t.addProperty("uiScale",(Integer)scale.getSelectedItem());app.setTheme("",t);Theme.persistDisplay(t);Theme.install(t);applyGlobal();
    }
    private boolean detailsOpen;
    private String listSignature="";
    private JPanel composePanel, emojiPanel;
    private final Map<String,JButton> navButtons=new HashMap<>(), filterButtons=new HashMap<>();
    private final Map<String,ImageIcon> portraits=new HashMap<>();
    private Ui.Avatar portrait(String uid,String name,String color,int size){
        Ui.Avatar avatar=new Ui.Avatar(name,color,size);
        for(JsonElement entry:a(app.snapshot,"portraits")){
            JsonObject item=entry.getAsJsonObject();
            if(uid.equals(s(item,"user_id"))){String photo=s(item,"photo");if(!photo.isEmpty()){ImageIcon icon=portraits.computeIfAbsent(photo,ChatMedia::icon);if(icon!=null)avatar.photo=icon.getImage();}break;}
        }
        return avatar;
    }
    private String directUser(JsonObject cv){if(s(cv,"kind").equals("self"))return app.userId;if(s(cv,"kind").equals("direct"))for(JsonElement e:a(cv,"members")){String id=s(e.getAsJsonObject(),"id");if(!id.equals(app.userId))return id;}return "";}
    private void navigate(String next){stopTyping();
        section=next;
        if(Set.of("group","channel","saved").contains(next)){
            String matched="";
            for(JsonElement entry:a(app.snapshot,"conversations")){JsonObject cv=entry.getAsJsonObject();String kind=s(cv,"kind");
                if(next.equals("group")&&kind.equals("group")||next.equals("channel")&&Set.of("channel","community").contains(kind)||next.equals("saved")&&a(cv,"items").asList().stream().anyMatch(e->b(o(app.local(),"saved"),s(e.getAsJsonObject(),"id")))){
                    matched=s(cv,"id");if(matched.equals(active))break;
                }}
            active=matched;app.activeId=matched;composer.setText(matched.isEmpty()?"":app.draft(matched));replyId="";replyRow.setVisible(false);
        }
        if(!active.isEmpty()&&!Set.of("status","calls").contains(next))app.opened(active);filter="Tutte";messageQuery="";search.setText("");renderToken="";refresh();
    }
    private void mark(Map<String,JButton> buttons,String key){
        buttons.forEach((id,button)->{boolean on=id.equals(key);button.setContentAreaFilled(on);if(button.getIcon() instanceof Icons i)button.setIcon(i.tinted(on?new Color(0x202719):Theme.MUTED));button.setBackground(on?Theme.CYAN:Theme.PANEL);button.setForeground(on?new Color(0x202719):Theme.MUTED);});
    }
    public MainView(ChatController app){
        super(new BorderLayout());this.app=app;setBackground(Theme.BG);
        composer.getAccessibleContext().setAccessibleName("Scrivi un messaggio");app.onChange=this::refresh;app.onError=e->Ui.error(this,e);app.onTyping=t->{typing.setText(t.isEmpty()?" ":t);typing.revalidate();typing.repaint();};
        add(buildRail(),BorderLayout.NORTH);JPanel workspace=Ui.panel(new BorderLayout(),Theme.BG);sidebar.setPreferredSize(new Dimension(340,600));sidebar.setMinimumSize(new Dimension(240,400));buildSidebar();
        center.setMinimumSize(new Dimension(340,300));center.add(header,BorderLayout.NORTH);timeline=Ui.col();history=Ui.scroll(timeline);center.add(history,BorderLayout.CENTER);
        send=Ui.primary("",this::sendText);send.setIcon(new Icons("send",20,new Color(0x202719)));send.setToolTipText("Invia messaggio");send.setPreferredSize(new Dimension(50,42));send.getAccessibleContext().setAccessibleName("Invia messaggio");
        composePanel=buildComposer();center.add(composePanel,BorderLayout.SOUTH);
        info.setPreferredSize(new Dimension(260,600));info.setMinimumSize(new Dimension(220,300));
        JPanel right=Ui.panel(new BorderLayout(),Theme.BG);right.setMinimumSize(new Dimension(320,400));right.add(center,BorderLayout.CENTER);right.add(info,BorderLayout.EAST);
        split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,sidebar,right);split.setDividerSize(1);split.setBorder(null);split.setResizeWeight(0);split.setDividerLocation(340);workspace.add(split,BorderLayout.CENTER);
        JPanel status=Ui.panel(new BorderLayout(),Theme.SIDEBAR);Ui.pad(status,8,18,8,14);status.add(connection,BorderLayout.WEST);JButton retry=Ui.button("Connessione / coda",()->{JPopupMenu menu=new JPopupMenu();item(menu,"Riconnetti al server",app::reconnect);item(menu,"Riprova gli invii in sospeso",app::retry);item(menu,"Elimina dalla coda gli invii rifiutati",()->{if(JOptionPane.showConfirmDialog(this,"Eliminare i messaggi rifiutati dalla coda locale?","Conferma",JOptionPane.YES_NO_OPTION)==0)app.discardFailed();});menu.show(status,status.getWidth()-220,0);});retry.setFont(Theme.font(10,Font.PLAIN));retry.setMargin(new Insets(0,8,0,8));retry.setContentAreaFilled(false);status.add(retry,BorderLayout.EAST);workspace.add(status,BorderLayout.SOUTH);add(workspace,BorderLayout.CENTER);
        search.getDocument().addDocumentListener(change(this::renderList));composer.getDocument().addDocumentListener(change(this::draftChanged));typingStop.setRepeats(false);
        composer.addFocusListener(new FocusAdapter(){public void focusLost(FocusEvent e){stopTyping();}});
        typing.getAccessibleContext().setAccessibleName("Stato di digitazione");typing.setText(" ");typing.setPreferredSize(new Dimension(280,20));typing.setMinimumSize(new Dimension(100,20));

        composer.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,0),"cyberSend");composer.getActionMap().put("cyberSend",new AbstractAction(){public void actionPerformed(ActionEvent e){if(b(app.theme(active),"enterSend"))sendText();else composer.append("\n");}});
        composer.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,InputEvent.SHIFT_DOWN_MASK),"insert-break");composer.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,InputEvent.CTRL_DOWN_MASK),"cyberCtrlSend");composer.getActionMap().put("cyberCtrlSend",new AbstractAction(){public void actionPerformed(ActionEvent e){sendText();}});
        bind("control N",this::newConversation);bind("control F",()->search.requestFocusInWindow());bind("control shift F",this::searchMessages);bind("control comma",()->settings(false));bind("ESCAPE",()->{replyId="";replyText="";replyRow.setVisible(false);});
        setTransferHandler(new TransferHandler(){public boolean canImport(TransferSupport s){return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor);}public boolean importData(TransferSupport s){try{for(Object f:(List<?>)s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor))upload(((java.io.File)f).toPath());return true;}catch(Exception e){Ui.error(MainView.this,e);return false;}}});
        addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){boolean special=section.equals("status")||section.equals("calls");info.setVisible(!special&&detailsOpen&&getWidth()>920);boolean showList=!special;if(showList!=sidebar.isVisible()){sidebar.setVisible(showList);split.setDividerLocation(showList?340:0);}split.setDividerSize(showList?1:0);renderToken="";if(!section.equals("status")&&!section.equals("calls"))renderConversation();}});
        refresh();
    }
    private void bind(String keys,Runnable action){getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(keys),keys);getActionMap().put(keys,new AbstractAction(){public void actionPerformed(ActionEvent e){action.run();}});}
    public void setCallHandler(java.util.function.Consumer<String> handler){callHandler=handler;}
    private DocumentListener change(Runnable r){return new DocumentListener(){public void insertUpdate(DocumentEvent e){r.run();}public void removeUpdate(DocumentEvent e){r.run();}public void changedUpdate(DocumentEvent e){r.run();}};}
    private JPanel buildRail(){
        JPanel rail=Ui.panel(new BorderLayout(10,0),Theme.SIDEBAR);
        rail.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,Theme.BORDER),new EmptyBorder(10,16,10,16)));
        JPanel brand=Ui.row(8,new JLabel(new Icons("logo",28,Theme.CYAN)),Ui.title("Charvis",20));
        rail.add(brand,BorderLayout.WEST);
        JPanel nav=Ui.row(5);rail.add(nav);
        JButton chat=Ui.button("Messaggi",()->navigate("chat"));navButtons.put("chat",chat);nav.add(chat);
        nav.add(Ui.button("Social",()->openSocial("")));var games=Ui.button("Giochi",()->new GamePage(app,"").open(this));nav.add(games);
        nav.add(Ui.button("Sala +18",()->new CasinoPage(app).open(this)));
        JButton more=new JButton("Menu ▾");nav.add(more);more.addActionListener(e->{var popup=new JPopupMenu();
            String[][] rest={{"Gruppi","group"},{"Canali e community","channel"},{"Stati","status"},{"Registro chiamate","calls"},{"Messaggi salvati","saved"}};
            for(var opt:rest)item(popup,opt[0],()->navigate(opt[1]));popup.addSeparator();
            item(popup,"Collega telefono",()->social("chat"));item(popup,"Invita nella stanza · Locale / PIN",this::room);item(popup,"Accessibilità",this::accessibility);
            item(popup,"Aspetto e impostazioni",()->settings(false));item(popup,"Blocca app",this::lock);popup.show(more,0,more.getHeight());});
        JPanel actions=Ui.row(5,Ui.button("Telefono",()->social("chat")),Ui.button("Stanza",this::room),Ui.button("Accessibilità",this::accessibility));rail.add(actions,BorderLayout.EAST);
        rail.addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){actions.setVisible(rail.getWidth()>=960);}});
        for(int i=1;i<=3;i++){int num=i;registerKeyboardAction(e->{if(num==1)navigate("chat");else if(num==2)openSocial("");else games.doClick();},KeyStroke.getKeyStroke("alt "+i),WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);}
        java.util.function.Consumer<JsonObject> events=e->{if(s(e,"type").equals("game_updated")&&s(e,"state").equals("invited")&&s(e,"guest").equals(app.userId))SwingUtilities.invokeLater(()->{games.setText("Giochi · invito");games.getAccessibleContext().setAccessibleDescription("Hai ricevuto un invito da "+app.name(s(e,"host")));});};games.addActionListener(e->games.setText("Giochi"));
        rail.addHierarchyListener(e->{if((e.getChangeFlags()&HierarchyEvent.DISPLAYABILITY_CHANGED)!=0){if(rail.isDisplayable())app.liveListeners.addIfAbsent(events);else app.liveListeners.remove(events);}});
        return rail;
    }
    private void buildSidebar(){JPanel top=Ui.panel(new BorderLayout(),Theme.SIDEBAR);Ui.pad(top,28,23,12,21);JLabel wordmark=Ui.title("Conversazioni",26);wordmark.setFont(Theme.font(27,Font.BOLD));JPanel brand=Ui.col(wordmark);top.add(brand,BorderLayout.CENTER);top.add(Ui.icon("plus","Nuova conversazione",this::newConversation),BorderLayout.EAST);JPanel controls=Ui.col();controls.add(top);Ui.pad(search,10,12,10,12);JPanel searchWrap=Ui.panel(new BorderLayout(),Theme.SIDEBAR);Ui.pad(searchWrap,15,20,16,20);search.putClientProperty("JTextField.leadingIcon",new Icons("search",15,Theme.MUTED));searchWrap.add(search);controls.add(searchWrap);
        JPanel filters=Ui.row(4);Ui.pad(filters,0,17,17,0);for(String label:new String[]{"Tutte","Non lette","Gruppi","Archivio"}){JButton b=Ui.button(label,()->{filter=label;mark(filterButtons,filter);renderList();});b.setFont(Theme.font(11,Font.PLAIN));b.setMargin(new Insets(6,9,6,9));if(label.equals("Tutte")){b.setBackground(new Color(0x3F2D71));b.setForeground(new Color(0xCAB5FA));}else b.setContentAreaFilled(false);filterButtons.put(label,b);filters.add(b);}controls.add(filters);sidebar.add(controls,BorderLayout.NORTH);JScrollPane sc=Ui.scroll(list);sidebar.add(sc,BorderLayout.CENTER);
        JPanel foot=Ui.panel(new BorderLayout(),Theme.SIDEBAR);Ui.pad(foot,16,22,18,20);JButton personal=Ui.button("Messaggi personali    ↗",()->{for(JsonElement e:a(app.snapshot,"conversations"))if(s(e.getAsJsonObject(),"kind").equals("self")){navigate("chat");select(s(e.getAsJsonObject(),"id"));}});personal.setHorizontalAlignment(SwingConstants.LEFT);personal.setContentAreaFilled(false);personal.setFont(Theme.font(12,Font.PLAIN));var statusShortcut=Ui.button("Stati",()->navigate("status"));statusShortcut.setToolTipText("Aggiornamenti");var callShortcut=Ui.button("Chiamate",()->navigate("calls"));
        foot.add(Ui.col(Ui.row(5,statusShortcut,callShortcut),personal));sidebar.add(foot,BorderLayout.SOUTH);
    }
    public void refresh(){
        connection.setText("●  "+app.connectionState+(app.pending()>0?"   ·   "+app.pending()+" messaggi in attesa":""));
        if(active.isEmpty()&&section.equals("chat")&&!a(app.snapshot,"conversations").isEmpty()){JsonObject first=null;for(JsonElement e:a(app.snapshot,"conversations")){if(s(e.getAsJsonObject(),"kind").equals("group")){first=e.getAsJsonObject();break;}}if(first==null)first=a(app.snapshot,"conversations").get(0).getAsJsonObject();active=s(first,"id");app.activeId=active;composer.setText(app.draft(active));}
        boolean special=section.equals("status")||section.equals("calls");
        composePanel.setVisible(!special&&!section.equals("saved"));info.setVisible(!special&&detailsOpen&&getWidth()>920);sidebar.setVisible(!special);if(special)split.setDividerLocation(0);else if(split.getDividerLocation()<50)split.setDividerLocation(340);
        mark(navButtons,section);mark(filterButtons,filter);renderList();if(section.equals("status"))showStatuses();else if(section.equals("calls"))showCalls();else renderConversation();
    }
    private void renderList(){
        String signature=active+section+filter+search.getText()+"|"+app.snapshotVersion+"|"+app.local().hashCode();
        if(signature.equals(listSignature))return;listSignature=signature;list.removeAll();String q=search.getText().strip().toLowerCase(Locale.ROOT);List<JsonObject> cvs=new ArrayList<>();for(JsonElement e:a(app.snapshot,"conversations"))cvs.add(e.getAsJsonObject());cvs.sort(Comparator.<JsonObject>comparingInt(c->b(app.chat(s(c,"id")),"pinned")?0:1).thenComparingLong(c->-latest(c)));
        int n=0;boolean pinnedHeading=false,otherHeading=false;
        for(JsonObject cv:cvs){String cid=s(cv,"id"),kind=s(cv,"kind"),name=app.conversationName(cv);JsonObject pref=app.chat(cid);boolean archived=b(pref,"archived");long unread=unread(cv);
            if(section.equals("saved")&&a(cv,"items").asList().stream().noneMatch(x->b(o(app.local(),"saved"),s(x.getAsJsonObject(),"id"))))continue;
            if(!name.toLowerCase(Locale.ROOT).contains(q)||filter.equals("Archivio")!=archived||filter.equals("Non lette")&&unread==0||filter.equals("Gruppi")&&!kind.equals("group")||section.equals("group")&&!kind.equals("group")||section.equals("channel")&&!Set.of("channel","community").contains(kind))continue;
            if(b(pref,"pinned")&&!pinnedHeading){list.add(listHeading("FISSATE",String.valueOf(cvs.stream().filter(c->b(app.chat(s(c,"id")),"pinned")).count())));pinnedHeading=true;}else if(!b(pref,"pinned")&&!otherHeading){list.add(listHeading("CONVERSAZIONI",String.valueOf(cvs.size())));otherHeading=true;}
            Ui.Card item=new Ui.Card(new BorderLayout(12,0),cid.equals(active)?Theme.PANEL:Theme.SIDEBAR);Ui.pad(item,11,12,11,10);item.setMaximumSize(new Dimension(Integer.MAX_VALUE,74));item.setPreferredSize(new Dimension(270,72));
            Ui.Avatar avatar=portrait(directUser(cv),name,kind.equals("group")?"#7C3AED":avatarColor(cv),44);avatar.online=kind.equals("direct")&&anyOnline(cv);item.add(avatar,BorderLayout.WEST);
            JsonArray messages=a(cv,"items");String preview="Inizia la conversazione";String time="";if(!messages.isEmpty()){JsonObject last=messages.get(messages.size()-1).getAsJsonObject();preview=(s(last,"sender").equals(app.userId)?"Tu: ":kind.equals("group")?app.name(s(last,"sender")).split(" ")[0]+": ":"")+s(o(last,"content"),"text").replace('\n',' ');time=DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(l(last,"created")));}
            if(!app.draft(cid).isBlank())preview="Bozza: "+app.draft(cid);JPanel text=Ui.col();JPanel title=Ui.panel(new BorderLayout(),new Color(0,0,0,0));title.setOpaque(false);title.add(Ui.title(MessageBubble.clip(name,22),15));title.add(Ui.label(time,10,Theme.MUTED),BorderLayout.EAST);text.add(title);text.add(Ui.space(8));text.add(Ui.label(MessageBubble.clip(preview,30),12,Theme.MUTED));item.add(text);
            if(unread>0){JLabel count=Ui.label(String.valueOf(unread),10,Theme.CYAN);count.setHorizontalAlignment(SwingConstants.CENTER);count.setPreferredSize(new Dimension(20,20));JPanel badge=Ui.panel(new BorderLayout(),new Color(0,0,0,0));badge.setOpaque(false);badge.add(count,BorderLayout.NORTH);item.add(badge,BorderLayout.EAST);}
            JPopupMenu menu=chatMenu(cv);Ui.keyboardAction(item,name+" · "+preview,"ENTER",()->select(cid));item.setComponentPopupMenu(menu);item.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){if(SwingUtilities.isLeftMouseButton(e))select(cid);}public void mouseEntered(MouseEvent e){if(!cid.equals(active)){item.fill=Theme.PANEL;item.repaint();}}public void mouseExited(MouseEvent e){item.fill=cid.equals(active)?Theme.PANEL:Theme.SIDEBAR;item.repaint();}});
            JPanel wrap=Ui.panel(new BorderLayout(),Theme.SIDEBAR);Ui.pad(wrap,3,12,3,12);wrap.add(item);wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE,79));list.add(wrap);n++;
        }
        if(n==0){JLabel empty=Ui.label("Nessuna conversazione trovata",12,Theme.MUTED);Ui.pad(empty,30,24,20,12);list.add(empty);}list.add(Box.createVerticalGlue());list.revalidate();list.repaint();
    }
    private Component listHeading(String text,String count){JPanel p=Ui.panel(new BorderLayout(),Theme.SIDEBAR);Ui.pad(p,14,24,9,24);p.add(Ui.label(text,9,Theme.MUTED));p.add(Ui.label(count,10,Theme.MUTED),BorderLayout.EAST);p.setMaximumSize(new Dimension(Integer.MAX_VALUE,40));return p;}
    private long latest(JsonObject c){JsonArray m=a(c,"items");return m.isEmpty()?0:l(m.get(m.size()-1).getAsJsonObject(),"created");}
    private long unread(JsonObject c){long read=l(c,"read_seq");return a(c,"items").asList().stream().map(JsonElement::getAsJsonObject).filter(m->l(m,"sequence")>read&&!s(m,"sender").equals(app.userId)).count();}
    private String avatarColor(JsonObject cv){for(JsonElement e:a(cv,"members"))if(!s(e.getAsJsonObject(),"id").equals(app.userId))return s(e.getAsJsonObject(),"color");return "#327987";}
    private boolean anyOnline(JsonObject cv){for(JsonElement e:a(cv,"members"))if(!s(e.getAsJsonObject(),"id").equals(app.userId)&&app.online(s(e.getAsJsonObject(),"id")))return true;return false;}
    public void select(String id){if(id.equals(active)&&section.equals("chat"))return;stopTyping();active=id;replyId="";replyText="";replyRow.setVisible(false);messageQuery="";renderToken="";composer.setText(app.draft(id));if(!Set.of("group","channel","saved").contains(section))section="chat";app.opened(id);refresh();composer.requestFocusInWindow();}
    private JPanel buildComposer(){JPanel bottom=Ui.panel(new BorderLayout(0,6),Theme.BG);Ui.pad(bottom,10,26,15,26);JPanel stack=Ui.col();replyRow.add(Ui.icon("close","Annulla risposta",()->{replyRow.setVisible(false);replyId="";replyText="";}));replyRow.setVisible(false);stack.add(replyRow);emojiPanel=new JPanel(new GridLayout(2,9,2,2));emojiPanel.setOpaque(false);
        for(String symbol:new String[]{"😀","😊","😂","😍","😎","🤔","👍","🔥","♥","🎉","🚀","💻","👀","✨","✅","🙌","🤝","💜"}){
            JButton emoji=Ui.button(symbol,()->{composer.replaceSelection(symbol);composer.requestFocusInWindow();});emoji.getAccessibleContext().setAccessibleName("Aggiungi "+symbol);emoji.setMargin(new Insets(3,2,3,2));emojiPanel.add(emoji);
        }emojiPanel.setVisible(false);stack.add(emojiPanel);bottom.add(stack,BorderLayout.NORTH);
        Ui.Card box=new Ui.Card(new BorderLayout(8,0),Theme.PANEL);Ui.pad(box,8,8,8,8);JPanel tools=Ui.row(0,Ui.icon("plus","Allega o crea contenuti",this::attachmentMenu),Ui.icon("emoji","Emoji",this::emoji));box.add(tools,BorderLayout.WEST);
        composer.setLineWrap(true);composer.setWrapStyleWord(true);composer.setFont(Theme.font(14,Font.PLAIN));composer.setBorder(new EmptyBorder(10,6,6,6));composer.setBackground(Theme.PANEL);composer.setForeground(Theme.TEXT);composer.setCaretColor(Theme.CYAN);composer.getAccessibleContext().setAccessibleName("Scrivi un messaggio");JScrollPane cs=Ui.scroll(composer);cs.setPreferredSize(new Dimension(300,50));box.add(cs,BorderLayout.CENTER);box.add(Ui.row(4,Ui.icon("mic","Registra messaggio vocale",this::recordVoice),send),BorderLayout.EAST);bottom.add(box,BorderLayout.CENTER);JPanel hint=Ui.panel(new BorderLayout(),Theme.BG);hint.add(Ui.label("Invio per inviare · Maiusc+Invio per andare a capo",10,Theme.MUTED));hint.add(new JLabel(""),BorderLayout.EAST);bottom.add(hint,BorderLayout.SOUTH);return bottom;
    }
    private void renderConversation(){JsonObject cv=app.conversation(active);if(cv.isEmpty()){header.removeAll();info.removeAll();JPanel empty=Ui.col(Ui.title("Nessuna conversazione in questa sezione",18));Ui.pad(empty,28,28,28,28);history.setViewportView(empty);composePanel.setVisible(false);revalidate();repaint();return;}
        boolean approved=!s(cv,"kind").equals("direct")||app.relation(directUser(cv)).equals("accepted");composePanel.setVisible(approved&&!section.equals("saved"));String token=approved+GSON.toJson(a(app.snapshot,"portraits"))+GSON.toJson(cv)+GSON.toJson(app.theme(active))+section+messageQuery;if(token.equals(renderToken))return;renderToken=token;
        header.removeAll();Ui.pad(header,22,26,20,22);header.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,Theme.BORDER),new EmptyBorder(31,28,31,20)));String name=app.conversationName(cv);JPanel title=Ui.row(13,portrait(directUser(cv),name,s(cv,"kind").equals("group")?"#7C3AED":avatarColor(cv),44),Ui.col(Ui.title(name,26),Ui.space(6),Ui.label(s(cv,"kind").equals("self")?"Appunti, file e idee. Solo per te.":a(cv,"members").size()+" membri · "+a(cv,"members").asList().stream().filter(x->app.online(s(x.getAsJsonObject(),"id"))).count()+" online",12,Theme.MUTED),typing));typing.setText(app.typingLabel(active).isEmpty()?" ":app.typingLabel(active));header.add(title);
        JPanel actions=Ui.row(2,Ui.icon("search","Cerca nella chat",this::searchMessages),Ui.icon("phone","Chiamata audio",()->callHandler.accept("audio")),Ui.icon("video","Videochiamata",()->callHandler.accept("video")),Ui.icon("info","Informazioni conversazione",()->{detailsOpen=!info.isVisible();info.setVisible(detailsOpen);revalidate();}),Ui.icon("more","Azioni sulla chat",()->chatMenu(cv).show(header,header.getWidth()-180,60)));if(approved&&s(cv,"kind").equals("direct")){
            JsonObject egg=o(cv,"streak");String invite=s(egg,"status");JPanel bar=Ui.row(8);
            String text=invite.equals("active")?"Streak · "+l(egg,"days")+(l(egg,"days")==1?" giorno":" giorni"):invite.equals("pending")?(s(egg,"inviter").equals(app.userId)?"Uovo inviato · in attesa":"Hai ricevuto un uovo"):"Uovo della chat";
            bar.add(Ui.button("Sfida 1v1",()->new GamePage(app,directUser(cv)).open(this)));bar.add(Ui.label(text,13,Theme.CYAN));
            if(invite.equals("pending")&&!s(egg,"inviter").equals(app.userId)){
                String eggCid=s(cv,"id");bar.add(Ui.button("Accetta",()->app.command("SOCIAL",obj("op","STREAK","conversationId",eggCid,"action","accept"),null)));
                bar.add(Ui.button("Rifiuta",()->app.command("SOCIAL",obj("op","STREAK","conversationId",eggCid,"action","decline"),null)));
            }else bar.add(Ui.button(invite.isEmpty()?"Invita":"Uovo e sfondi",()->streakDialog(cv)));
            header.add(bar,BorderLayout.SOUTH);
        }
        if(approved)header.add(actions,BorderLayout.EAST);else header.add(Ui.label("Richiesta da accettare",12,Theme.CYAN),BorderLayout.EAST);
        JsonObject theme=app.theme(active);int wall=(int)l(o(cv,"streak"),"wallpaper");
        if(wall>0){theme.addProperty("background",switch(wall){case 10->"#152923";case 50->"#132744";case 100->"#292041";case 200->"#392426";default->"#37311C";});theme.addProperty("image","");theme.addProperty("pattern",wall>=100?"Circuito":"Griglia");}ChatBackground bg=new ChatBackground(theme);bg.setLayout(new BoxLayout(bg,BoxLayout.Y_AXIS));int gutter=Math.max(18,Math.min(118,(center.getWidth()-760)/2));Ui.pad(bg,20,gutter,24,gutter);timeline=bg;
        LocalDate day=null;JPanel secure=Ui.row(5,new JLabel(new Icons("lock",12,Theme.MUTED)),Ui.label("Messaggi cifrati sui dispositivi · progetto sperimentale",10,Theme.MUTED));secure.setAlignmentX(CENTER_ALIGNMENT);secure.setMaximumSize(new Dimension(500,25));bg.add(secure);bg.add(Ui.space(24));
        int maxWidth=Math.max(210,Math.min(430,(center.getWidth()>0?center.getWidth():700)*(int)l(theme,"width")/100-110));int shown=0;for(JsonElement e:a(cv,"items")){JsonObject m=e.getAsJsonObject();if(section.equals("saved")&&!b(o(app.local(),"saved"),s(m,"id")))continue;if(!messageQuery.isEmpty()&&!s(o(m,"content"),"text").toLowerCase(Locale.ROOT).contains(messageQuery))continue;
            LocalDate current=Instant.ofEpochMilli(l(m,"created")).atZone(ZoneId.systemDefault()).toLocalDate();if(!current.equals(day)){day=current;JLabel label=Ui.label(current.equals(LocalDate.now())?"Oggi":current.format(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale.ITALIAN)),11,Theme.MUTED);label.setAlignmentX(CENTER_ALIGNMENT);bg.add(label);bg.add(Ui.space(10));}
            boolean mine=s(m,"sender").equals(app.userId);MessageBubble bubble=new MessageBubble(m,theme,app,maxWidth,this::messageMenu,this::download);JPanel row=new JPanel(new FlowLayout(mine?FlowLayout.RIGHT:FlowLayout.LEFT,9,0));row.setOpaque(false);if(!mine)row.add(portrait(s(m,"sender"),app.name(s(m,"sender")),"#6351A6",29));row.add(bubble);if(!s(o(m,"content"),"postId").isEmpty())row.add(Ui.button("Apri post",()->openSocial(s(o(m,"content"),"postId"))));row.setAlignmentX(CENTER_ALIGNMENT);row.setPreferredSize(new Dimension(400,bubble.getPreferredSize().height+4));row.setMaximumSize(new Dimension(Integer.MAX_VALUE,bubble.getPreferredSize().height+4));bg.add(row);bg.add(Ui.space((int)l(theme,"gap")));shown++;
        }
        if(shown==0){JLabel empty=Ui.label(section.equals("saved")?"Salva un messaggio dal suo menu contestuale.":"Inizia qualcosa di bello. Scrivi il primo messaggio.",14,Theme.MUTED);empty.setAlignmentX(CENTER_ALIGNMENT);bg.add(Ui.space(80));bg.add(empty);}bg.add(Box.createVerticalGlue());int old=history.getVerticalScrollBar().getValue(),max=history.getVerticalScrollBar().getMaximum();boolean atEnd=old+history.getVerticalScrollBar().getVisibleAmount()>=max-80;history.setViewportView(bg);renderInfo(cv);header.revalidate();header.repaint();bg.revalidate();bg.repaint();if(atEnd||old==0)SwingUtilities.invokeLater(()->history.getVerticalScrollBar().setValue(history.getVerticalScrollBar().getMaximum()));else history.getVerticalScrollBar().setValue(old);
    }
    private void renderInfo(JsonObject cv){info.removeAll();info.setBorder(new CompoundBorder(new MatteBorder(0,1,0,0,Theme.BORDER),new EmptyBorder(22,16,16,16)));JPanel stack=Ui.col();stack.add(Ui.title("Dettagli",21));stack.add(Ui.space(16));
        SignalPanel identity=new SignalPanel(new BorderLayout());
        Ui.pad(identity,16,14,14,12);identity.setMaximumSize(new Dimension(Integer.MAX_VALUE,158));
        identity.add(Ui.col(portrait(directUser(cv),app.conversationName(cv),s(cv,"kind").equals("group")?"#594E9B":avatarColor(cv),46),Ui.space(12),Ui.title(MessageBubble.clip(app.conversationName(cv),22),18),Ui.space(5),Ui.label(s(cv,"kind").equals("group")?"Gruppo":s(cv,"kind").equals("direct")?"Chat privata":"Conversazione",12,Theme.MUTED)),BorderLayout.WEST);stack.add(identity);stack.add(Ui.space(16));
        JTextArea desc=new JTextArea(s(cv,"description").isBlank()?"Uno spazio per condividere idee,\nprogetti e nuove connessioni.":s(cv,"description"));desc.setFont(Theme.font(12,Font.PLAIN));desc.setForeground(Theme.MUTED);desc.setOpaque(false);desc.setEditable(false);desc.setLineWrap(true);desc.setWrapStyleWord(true);desc.setMaximumSize(new Dimension(220,55));stack.add(desc);stack.add(Ui.space(18));stack.add(Ui.row(8,Ui.icon("palette","Personalizza questa chat",()->settings(true)),Ui.icon("file","Allegati condivisi",this::gallery),Ui.icon("bookmark","Salvati",()->{navigate("saved");})));stack.add(Ui.space(23));stack.add(Ui.label("MEMBRI   "+a(cv,"members").size(),10,Theme.MUTED));stack.add(Ui.space(14));
        for(JsonElement e:a(cv,"members")){JsonObject u=e.getAsJsonObject();Ui.Avatar a=portrait(s(u,"id"),s(u,"name"),s(u,"color"),33);a.online=app.online(s(u,"id"));JPanel member=Ui.row(9,a,Ui.col(Ui.label(s(u,"name")+(s(u,"id").equals(app.userId)?" (tu)":""),11,Theme.TEXT),Ui.space(4),Ui.label(s(u,"role").equals("owner")?"Proprietario":s(u,"role").equals("admin")?"Amministratore":app.online(s(u,"id"))?"Online":"Membro",10,Theme.MUTED)));member.setMaximumSize(new Dimension(220,44));Ui.keyboardAction(member,s(u,"name")+" · azioni membro","ENTER",()->memberMenu(cv,u).show(member,15,25));member.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent evt){memberMenu(cv,u).show(member,15,25);}});stack.add(member);stack.add(Ui.space(10));}
        stack.add(Ui.space(25));Ui.Card card=new Ui.Card(new BorderLayout(),new Color(0x1D2E40));Ui.pad(card,14,12,14,12);card.add(Ui.col(Ui.button("Personalizza chat  ↗",()->settings(true))));card.setMaximumSize(new Dimension(220,132));stack.add(card);stack.add(Box.createVerticalGlue());info.add(Ui.scroll(stack));info.revalidate();info.repaint();
    }
    private void sendText(){String text=composer.getText().strip();if(text.isEmpty()||active.isEmpty())return;if(text.codePointCount(0,text.length())>12000){Ui.error(this,new Exception("Massimo 12.000 caratteri Unicode"));return;}stopTyping();String cid=active;JsonObject content=obj("text",text,"replyId",replyId,"replyText",replyText);send.setEnabled(false);app.execute(()->{try{app.sendBlocking(cid,"text",content,"",0);SwingUtilities.invokeLater(()->{if(active.equals(cid)&&composer.getText().strip().equals(text)){composer.setText("");replyId="";replyText="";replyRow.setVisible(false);}send.setEnabled(true);});}catch(Exception e){SwingUtilities.invokeLater(()->send.setEnabled(true));throw e;}});}
    private void messageMenu(JsonObject m){JPopupMenu menu=new JPopupMenu();JsonObject content=o(m,"content");if(!s(content,"postId").isBlank())item(menu,"Apri pubblicazione",()->openSocial(s(content,"postId")));item(menu,"Rispondi",()->{replyId=s(m,"id");replyText=s(content,"text");reply.setText("↳ "+MessageBubble.clip(replyText,60));replyRow.setVisible(true);composer.requestFocusInWindow();});item(menu,"Copia testo",()->Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s(content,"text")),null));item(menu,"Inoltra…",()->forward(m));item(menu,"Salva / rimuovi dai salvati",()->{JsonObject saved=o(app.local(),"saved");saved.addProperty(s(m,"id"),!b(saved,s(m,"id")));app.local().add("saved",saved);app.saveLocal();renderToken="";refresh();});item(menu,b(m,"pinned")?"Rimuovi fissaggio":"Fissa messaggio",()->app.send(active,"pin",obj("pinned",!b(m,"pinned")),s(m,"id"),0));
        JMenu reactions=new JMenu("Reagisci");for(String emoji:new String[]{"♥","👍","🔥","🎉","👀",""})item(reactions,emoji.isEmpty()?"Rimuovi reazione":emoji,()->app.send(active,"reaction",obj("emoji",emoji),s(m,"id"),0));menu.add(reactions);
        if(s(m,"sender").equals(app.userId)&&!b(content,"deleted")){if(System.currentTimeMillis()-l(m,"created")<900000)item(menu,"Modifica",()->{String t=JOptionPane.showInputDialog(this,"Modifica messaggio",s(content,"text"));if(t!=null&&!t.isBlank())app.send(active,"edit",obj("text",t),s(m,"id"),0);});if(System.currentTimeMillis()-l(m,"created")<86400000)item(menu,"Elimina per tutti",()->{if(JOptionPane.showConfirmDialog(this,"Eliminare il messaggio per tutti?","Conferma",JOptionPane.YES_NO_OPTION)==0)app.send(active,"delete",obj("deleted",true),s(m,"id"),0);});}
        item(menu,"Nascondi per me",()->{app.chat(active).addProperty("hide:"+s(m,"id"),true);app.saveLocal();app.sync();});item(menu,"Dettagli di consegna",()->{StringBuilder r=new StringBuilder();for(JsonElement e:a(app.conversation(active),"members")){JsonObject u=e.getAsJsonObject();r.append(s(u,"name")).append(": ").append(l(u,"read_seq")>=l(m,"sequence")?"Letto":l(u,"delivered_seq")>=l(m,"sequence")?"Consegnato":"In attesa").append('\n');}JOptionPane.showMessageDialog(this,r.toString(),"Ricevute per partecipante",JOptionPane.INFORMATION_MESSAGE);});Point p=getMousePosition();if(p==null)p=new Point(Math.max(12,getWidth()/2),Math.max(12,getHeight()/2));menu.show(this,p.x,p.y);
    }
    private void item(JComponent menu,String label,Runnable action){JMenuItem i=new JMenuItem(label);i.addActionListener(e->action.run());menu.add(i);}
    private JPopupMenu chatMenu(JsonObject cv){JPopupMenu menu=new JPopupMenu();String cid=s(cv,"id");for(String[] opt:new String[][]{{"pinned","Fissa / togli fissaggio"},{"archived","Archivia / ripristina"},{"muted","Silenzia / riattiva"}})item(menu,opt[1],()->{JsonObject pref=app.chat(cid);pref.addProperty(opt[0],!b(pref,opt[0]));app.saveLocal();renderList();});if(s(cv,"kind").equals("direct"))item(menu,"Uovo, streak e sfondi…",()->streakDialog(cv));item(menu,"Lavagna condivisa",()->new BoardPage(app,cid).open(this));item(menu,"Inoltra più messaggi…",()->forward(null));item(menu,"Personalizza chat",()->settings(true));item(menu,"Esporta conversazione",()->{JFileChooser f=new JFileChooser();f.setSelectedFile(new java.io.File("chat.txt"));if(f.showSaveDialog(this)==0&&JOptionPane.showConfirmDialog(this,"Il file esportato sarà leggibile in chiaro. Continuare?","Esporta",JOptionPane.YES_NO_OPTION)==0)app.execute(()->app.exportChat(cid,f.getSelectedFile().toPath()));});if(!s(cv,"kind").equals("direct")&&!s(cv,"kind").equals("self"))item(menu,"Abbandona",()->{if(JOptionPane.showConfirmDialog(this,"Abbandonare questa conversazione?","Conferma",JOptionPane.YES_NO_OPTION)==0)app.command("GROUP",obj("conversationId",cid,"action","leave"),null);});return menu;}
    private JPopupMenu memberMenu(JsonObject cv,JsonObject u){JPopupMenu menu=new JPopupMenu();if(!s(u,"id").equals(app.userId))item(menu,"Apri chat privata",()->app.command("CONVERSATION_CREATE",obj("kind","direct","members",List.of(s(u,"id"))),()->{app.sync();}));if(Set.of("owner","admin").contains(s(cv,"role"))&&!s(u,"id").equals(app.userId))for(String[] action:new String[][]{{"promote","Promuovi amministratore"},{"demote","Rendi membro"},{"transfer","Trasferisci proprietà"},{"remove","Rimuovi dal gruppo"}})item(menu,action[1],()->{if(JOptionPane.showConfirmDialog(this,action[1]+": "+s(u,"name")+"?","Gestione membri",JOptionPane.YES_NO_OPTION)==0)app.command("GROUP",obj("conversationId",active,"action",action[0],"other",s(u,"id")),null);});return menu;}
    private void searchMessages(){String q=JOptionPane.showInputDialog(this,"Cerca nel testo dei messaggi (vuoto per mostrare tutti)",messageQuery);if(q!=null){messageQuery=q.toLowerCase(Locale.ROOT);renderToken="";renderConversation();}}
    private void attachmentMenu(){JPopupMenu p=new JPopupMenu();item(p,"Allega foto, video o documento…",this::chooseFile);item(p,"Crea sondaggio…",this::poll);item(p,"Crea evento…",this::event);item(p,"Programma un messaggio…",this::schedule);item(p,"Messaggio a tempo…",this::timedMessage);item(p,"GIF dal computer…",this::chooseFile);item(p,"Lavagna condivisa",()->new BoardPage(app,active).open(this));p.show(composer,0,0);}
    private void emoji(){emojiPanel.setVisible(!emojiPanel.isVisible());composePanel.revalidate();composer.requestFocusInWindow();}
    private void chooseFile(){JFileChooser f=new JFileChooser();f.setMultiSelectionEnabled(true);if(f.showOpenDialog(this)==0)for(java.io.File file:f.getSelectedFiles())upload(file.toPath());}
    private void upload(Path path){if(active.isEmpty())return;String cid=active;if(JOptionPane.showConfirmDialog(this,"Inviare "+path.getFileName()+" ("+MessageBubble.formatSize(path.toFile().length())+")?","Condividi allegato",JOptionPane.OK_CANCEL_OPTION)!=0)return;app.execute(()->{JsonObject content=new FileTransferService(app).upload(cid,path,n->SwingUtilities.invokeLater(()->typing.setText("Caricamento allegato "+n+"%")));app.sendBlocking(cid,"file",content,"",0);SwingUtilities.invokeLater(()->typing.setText(""));});}
    private void download(JsonObject m){JFileChooser f=new JFileChooser();f.setSelectedFile(new java.io.File(s(o(m,"content"),"name")));if(f.showSaveDialog(this)==0){Path dest=f.getSelectedFile().toPath();if(Files.exists(dest)&&JOptionPane.showConfirmDialog(this,"Sostituire il file esistente?","Conferma",JOptionPane.YES_NO_OPTION)!=0)return;app.execute(()->{new FileTransferService(app).download(s(m,"conversation_id"),o(m,"content"),dest,n->SwingUtilities.invokeLater(()->typing.setText("Download "+n+"%")));SwingUtilities.invokeLater(()->{typing.setText("");JOptionPane.showMessageDialog(this,"Allegato salvato: "+dest.getFileName());});});}}
    private void poll(){String cid=active;PollEditor.open(this,(question,options)->app.send(cid,"poll",obj("text",question,"options",options),"",0));}
    private void event(){JTextField title=Ui.field("Titolo"),date=Ui.field("2026-11-20 15:30"),place=Ui.field("Luogo o collegamento");if(JOptionPane.showConfirmDialog(this,Ui.col(Ui.label("Titolo",12,Theme.MUTED),title,Ui.space(10),Ui.label("Data e ora locale · yyyy-MM-dd HH:mm",12,Theme.MUTED),date,Ui.space(10),place),"Nuovo evento",JOptionPane.OK_CANCEL_OPTION)==0){try{LocalDateTime.parse(date.getText(),DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));if(title.getText().isBlank())throw new Exception("Inserisci un titolo");app.send(active,"event",obj("text",title.getText(),"date",date.getText()+" "+ZoneId.systemDefault(),"place",place.getText()),"",0);}catch(Exception e){Ui.error(this,new Exception("Controlla titolo, data e ora"));}}}
    private void schedule(){String text=JOptionPane.showInputDialog(this,"Messaggio da programmare");if(text==null||text.isBlank())return;String date=JOptionPane.showInputDialog(this,"Data e ora locale (yyyy-MM-dd HH:mm)");if(date!=null)try{long at=LocalDateTime.parse(date,DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();if(at<=System.currentTimeMillis())throw new Exception("Scegli una data futura");app.send(active,"text",obj("text",text),"",at);}catch(Exception e){Ui.error(this,new Exception("Data non valida o già trascorsa"));}}
    private void forward(JsonObject selected){
        String source=active;List<JsonObject> rows=a(app.conversation(source),"items").asList().stream().map(JsonElement::getAsJsonObject).filter(m->!b(o(m,"content"),"deleted")&&!b(o(m,"content"),"unavailable")).toList();
        List<JsonObject> targets=a(app.snapshot,"conversations").asList().stream().map(JsonElement::getAsJsonObject).filter(c->!s(c,"kind").equals("direct")||app.relation(directUser(c)).equals("accepted")).toList();
        JList<String> messages=new JList<>(rows.stream().map(m->app.name(s(m,"sender"))+" · "+MessageBubble.clip(s(o(m,"content"),"text"),60)).toArray(String[]::new));
        if(selected!=null)messages.setSelectedIndex(rows.indexOf(selected));
        JList<String> chats=new JList<>(targets.stream().map(app::conversationName).toArray(String[]::new));
        messages.getAccessibleContext().setAccessibleName("Messaggi da inoltrare");chats.getAccessibleContext().setAccessibleName("Chat destinatarie");
        var form=Ui.col(Ui.title("Messaggi",16),new JScrollPane(messages),Ui.title("Destinatari",16),new JScrollPane(chats),Ui.label("Usa Ctrl o Maiusc per selezionare più righe.",12,Theme.MUTED));
        if(JOptionPane.showConfirmDialog(this,form,"Inoltra messaggi",JOptionPane.OK_CANCEL_OPTION)!=0)return;
        var ids=Arrays.stream(messages.getSelectedIndices()).mapToObj(i->s(rows.get(i),"id")).toList();var dest=Arrays.stream(chats.getSelectedIndices()).mapToObj(i->s(targets.get(i),"id")).toList();
        app.execute(()->new cyberchat.client.service.Sharing(app).forward(source,ids,dest,id()));
    }
    private void streakDialog(JsonObject cv){
        String cid=s(cv,"id");JsonObject row=o(cv,"streak");String status=s(row,"status");JPanel body=Ui.col(Ui.title("Uovo della chat",21),Ui.space(10));
        if(status.isEmpty())body.add(Ui.primary("Invia un uovo",()->app.command("SOCIAL",obj("op","STREAK","action","send","conversationId",cid),null)));
        else if(status.equals("pending")){body.add(Ui.label("Uovo in attesa di risposta",14,Theme.TEXT));if(!s(row,"inviter").equals(app.userId))for(String a:List.of("accept","decline"))body.add(Ui.button(a.equals("accept")?"Accetta":"Rifiuta",()->app.command("SOCIAL",obj("op","STREAK","action",a,"conversationId",cid),null)));}
        else {body.add(Ui.label(l(row,"days")+(l(row,"days")==1?" giorno":" giorni")+" · record "+l(row,"best"),15,Theme.TEXT));for(int tier:List.of(0,10,50,100,200,300)){JButton btn=Ui.button(tier==0?"Sfondo personale":"Sfondo "+tier+" giorni",()->app.command("SOCIAL",obj("op","STREAK","action","wall","tier",tier,"conversationId",cid),null));btn.setEnabled(tier<=l(row,"best"));body.add(btn);}}
        JOptionPane.showMessageDialog(this,body,"Streak",JOptionPane.PLAIN_MESSAGE);
    }
    private void timedMessage(){String cid=active;var text=new JTextArea(3,30);text.setLineWrap(true);var duration=new JComboBox<>(new String[]{"30 secondi","5 minuti","1 ora","1 giorno"});
        var form=Ui.col(DeskPage.field("Messaggio",text),DeskPage.field("Visibile per",duration));if(JOptionPane.showConfirmDialog(this,form,"Messaggio a tempo",JOptionPane.OK_CANCEL_OPTION)!=0||text.getText().isBlank())return;
        long expiry=System.currentTimeMillis()+1000L*new int[]{30,300,3600,86400}[duration.getSelectedIndex()];var data=obj("text",text.getText().strip());app.execute(()->app.sendWithExpiry(cid,"text",data,"",0,expiry));
    }
    private void newConversation(){new NewConversationDialog(SwingUtilities.getWindowAncestor(this),app,id->{select(id);}).setVisible(true);}
    private void settings(boolean chat){new SettingsDialog(SwingUtilities.getWindowAncestor(this),app,chat?active:"",()->{if(!chat&&SwingUtilities.getWindowAncestor(this) instanceof JFrame frame){MainView updated=new MainView(app);updated.setCallHandler(callHandler);updated.setSocial(companion);updated.select(active);frame.setContentPane(updated);frame.revalidate();frame.repaint();}else{renderToken="";refresh();}}).setVisible(true);}
    private void profile(){JTextField name=Ui.field("Nome"),bio=Ui.field("Bio");name.setText(s(o(app.snapshot,"user"),"name"));bio.setText(s(o(app.snapshot,"user"),"bio"));String current="";
        for(JsonElement e:a(app.snapshot,"portraits"))if(s(e.getAsJsonObject(),"user_id").equals(app.userId))current=s(e.getAsJsonObject(),"photo");
        JPanel fields=Ui.col(new JLabel("Nome visibile"),name,Ui.space(6),new JLabel("Bio"),bio);
        PhotoEditor dialog=new PhotoEditor(this,"Il tuo profilo","Salva profilo",96,current,fields,photo->{
            if(name.getText().isBlank()){name.requestFocusInWindow();return false;}
            JsonObject update=obj("name",name.getText(),"bio",bio.getText(),"color",s(o(app.snapshot,"user"),"color"));
            if(photo!=null)update.addProperty("photo",photo);app.command("PROFILE",update,null);return true;});
        dialog.bindEnter(name);dialog.bindEnter(bio);dialog.setVisible(true);
    }
    private void lock(){JPasswordField p=new JPasswordField();if(JOptionPane.showConfirmDialog(this,p,"Imposta un codice per questo blocco",JOptionPane.OK_CANCEL_OPTION)!=0)return;String code=new String(p.getPassword());if(code.length()<4){Ui.error(this,new Exception("Usa almeno 4 caratteri"));return;}if(companion!=null)companion.close();JDialog d=new JDialog(SwingUtilities.getWindowAncestor(this),"Charvis bloccata",Dialog.ModalityType.APPLICATION_MODAL);d.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);JPasswordField unlock=new JPasswordField(18);JLabel error=Ui.label("",12,new Color(0xF87171));JPanel panel=Ui.col(new JLabel(new Icons("lock",48,Theme.CYAN)),Ui.space(18),Ui.title("Il tuo spazio è bloccato.",20),Ui.space(16),unlock,Ui.space(12),error,Ui.primary("Sblocca",()->{if(code.equals(new String(unlock.getPassword())))d.dispose();else error.setText("Codice non corretto");}));Ui.pad(panel,40,40,40,40);d.setContentPane(panel);d.pack();d.setLocationRelativeTo(this);d.setVisible(true);}
    private void gallery(){JPanel p=Ui.col();for(JsonElement e:a(app.conversation(active),"items")){JsonObject m=e.getAsJsonObject();if(s(m,"kind").equals("file"))p.add(Ui.button(s(o(m,"content"),"name")+"   ·   "+MessageBubble.formatSize(l(o(m,"content"),"size")),()->download(m)));}if(p.getComponentCount()==0)p.add(Ui.label("Nessun allegato condiviso",14,Theme.MUTED));JOptionPane.showMessageDialog(this,Ui.scroll(p),"Allegati della conversazione",JOptionPane.PLAIN_MESSAGE);}
    private void showStatuses(){header.removeAll();header.add(Ui.title("Aggiornamenti",23));Ui.pad(header,25,28,25,28);header.add(Ui.primary("Pubblica stato",()->{JTextArea edit=new JTextArea(4,28);edit.setLineWrap(true);edit.setWrapStyleWord(true);
            String[] colors={"#31304E","#23484B","#59334D"};JComboBox<String> palette=new JComboBox<>(new String[]{"Viola notte","Verde petrolio","Rosa antico"});
            JPanel fields=Ui.col(new JLabel("Stato · Invio per pubblicare, Maiusc+Invio per andare a capo"),new JScrollPane(edit),Ui.space(6),palette);
            PhotoEditor dialog=new PhotoEditor(this,"Nuovo stato","Pubblica stato",240,"",fields,photo->{
                String text=edit.getText().strip(),image=photo==null?"":photo;
                if(text.isEmpty()&&image.isEmpty()){edit.requestFocusInWindow();return false;}
                app.command("STATUS_CREATE",obj("content",text.isEmpty()?"Foto":text,"image",image,"style",colors[palette.getSelectedIndex()]),null);return true;});
            dialog.bindEnter(edit);dialog.setVisible(true);}),BorderLayout.EAST);JPanel statuses=Ui.col();Ui.pad(statuses,28,28,28,28);for(JsonElement e:a(app.snapshot,"statuses")){JsonObject s=e.getAsJsonObject();Ui.Card card=new Ui.Card(new BorderLayout(12,12),s(s,"style").matches("#[a-fA-F0-9]{6}")?Color.decode(s(s,"style")):new Color(0x31304E));Ui.pad(card,20,20,20,20);card.add(Ui.row(12,portrait(s(s,"author"),s(s,"name"),s(s,"color"),44),Ui.col(Ui.title(s(s,"name"),16),Ui.label("Scade alle "+DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(l(s,"expires"))),11,Theme.MUTED))),BorderLayout.NORTH);JTextArea text=new JTextArea(s(s,"content"));text.setFont(Theme.font(20,Font.PLAIN));text.setOpaque(false);text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);JPanel story=Ui.col();ImageIcon picture=ChatMedia.icon(s(s,"image"));if(picture!=null)story.add(new JLabel(picture));text.setForeground(Color.WHITE);story.add(text);card.add(story);if(s(s,"author").equals(app.userId))card.add(Ui.button("Elimina",()->app.command("STATUS_DELETE",obj("id",s(s,"id")),this::showStatuses)),BorderLayout.SOUTH);card.setMaximumSize(new Dimension(840,Math.max(148,card.getPreferredSize().height+20)));statuses.add(card);statuses.add(Ui.space(20));}if(a(app.snapshot,"statuses").isEmpty())statuses.add(Ui.col(new JLabel(new Icons("status",52,Theme.CYAN)),Ui.space(16),Ui.title("Nessuno stato nelle ultime 24 ore",23),Ui.space(8),Ui.label("Scegli Pubblica stato per scrivere ai tuoi contatti.",14,Theme.MUTED)));history.setViewportView(statuses);header.revalidate();header.repaint();}
    private void showCalls(){
        header.removeAll();Ui.pad(header,25,28,25,28);header.add(Ui.title("Registro chiamate",23));
        JPanel entries=Ui.col();Ui.pad(entries,24,28,24,28);
        var calls=new ArrayList<>(app.calls().asMap().values());
        calls.sort(Comparator.comparingLong((JsonElement e)->l(e.getAsJsonObject(),"time")).reversed());
        if(calls.isEmpty())entries.add(Ui.label("Le chiamate audio e video di questo dispositivo appariranno qui.",14,Theme.MUTED));
        for(var value:calls){var call=value.getAsJsonObject();var card=new Ui.Card(new BorderLayout(12,8),Theme.PANEL);
            Ui.pad(card,15,18,15,18);card.add(new JLabel(new Icons(s(call,"mode").equals("video")?"video":"phone",24,Theme.CYAN)),BorderLayout.WEST);
            card.add(Ui.col(Ui.title(s(call,"name"),16),Ui.space(6),Ui.label(s(call,"direction")+" · "+(s(call,"mode").equals("video")?"Video":"Audio")+" · "+s(call,"status"),13,Theme.MUTED)));
            card.add(Ui.label(DateTimeFormatter.ofPattern("dd/MM · HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(l(call,"time"))),12,Theme.MUTED),BorderLayout.EAST);
            card.setMaximumSize(new Dimension(840,82));entries.add(card);entries.add(Ui.space(8));}
        history.setViewportView(entries);header.revalidate();header.repaint();
    }
    private void recordVoice(){VoiceRecorderDialog d=new VoiceRecorderDialog(SwingUtilities.getWindowAncestor(this),p->upload(p));d.setVisible(true);}
    private static final class ChatBackground extends JPanel {
        final JsonObject theme;java.awt.image.BufferedImage image;
        ChatBackground(JsonObject theme){this.theme=theme;setOpaque(true);setBackground(Theme.color(theme,"background"));if(!s(theme,"image").isEmpty())try{image=javax.imageio.ImageIO.read(Path.of(s(theme,"image")).toFile());}catch(Exception ignored){}}
        @Override protected void paintComponent(Graphics graphics){super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();if(image!=null){g.setComposite(AlphaComposite.SrcOver.derive((100-(float)l(theme,"overlay"))/100));double scale=Math.max(getWidth()/(double)image.getWidth(),getHeight()/(double)image.getHeight());int w=(int)(image.getWidth()*scale),h=(int)(image.getHeight()*scale);g.drawImage(image,(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);g.setComposite(AlphaComposite.SrcOver);}g.setColor(new Color(95,195,178,42));if(s(theme,"pattern").equals("Circuito")){
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int height=getHeight(),width=getWidth();
            for(int y=8;y<height;y+=20)for(int x=8;x<width;x+=20){g.setColor(new Color(161,168,166,27));g.fillRect(x,y,1,1);}
            for(int i=0;i<20;i++){
                java.awt.geom.Path2D path=new java.awt.geom.Path2D.Double();
                for(int x=0;x<=width+6;x+=6){double y=height*.64+i*6+38*Math.sin(x/125d+i*.095)+24*Math.cos(x/220d+i*.13);
                    if(x==0)path.moveTo(x,y);else path.lineTo(x,y);}
                g.setColor(new Color(143,153,147,19));g.draw(path);
            }
        }else if(s(theme,"pattern").equals("Griglia")){for(int x=0;x<getWidth();x+=36)g.drawLine(x,0,x,getHeight());for(int y=0;y<getHeight();y+=36)g.drawLine(0,y,getWidth(),y);}else if(s(theme,"pattern").equals("Punti"))for(int x=12;x<getWidth();x+=24)for(int y=12;y<getHeight();y+=24)g.fillOval(x,y,2,2);g.dispose();}
    }
}
