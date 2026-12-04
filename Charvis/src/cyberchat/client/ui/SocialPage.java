package cyberchat.client.ui;

import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import cyberchat.client.service.*;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import static cyberchat.common.Json.*;

final class SocialPage extends DeskPage {
    private String tab="feed",owner="",post="";
    private JsonObject cursor;
    private boolean busy,more;
    private JButton older;
    private final Consumer<String> player;
    SocialPage(ChatController app,Consumer<String> player){super(app,"Social");this.player=player;
        tools.add(Ui.button("Feed",()->feed("feed","")));tools.add(Ui.button("Reels",()->feed("reel","")));
        tools.add(Ui.button("Persone",this::discover));tools.add(Ui.button("Il mio profilo",()->profile(app.userId)));tools.add(Ui.primary("Pubblica",this::compose));
        scroll.getVerticalScrollBar().addAdjustmentListener(e->{var bar=scroll.getVerticalScrollBar();if(bar.getValue()>0&&more&&!busy&&bar.getValue()+bar.getVisibleAmount()>=bar.getMaximum()-36)next();});
    }
    @Override void clear(String title){super.clear(title);more=false;busy=false;cursor=null;older=null;}
    void load(){if(post.isEmpty())feed("feed","");else single(post);}
    void initialPost(String id){post=id;}
    private void feed(String mode,String user){tab=mode;owner=user;post="";clear(mode.equals("reel")?"Reels":"Feed locale");resetPosts();
        if(mode.equals("reel"))addRow(Ui.primary("Apri lettore verticale sul PC",()->player.accept("feed")));next();}
    private void resetPosts(){cursor=null;more=true;busy=false;older=null;}
    private void next(){if(busy||!more)return;busy=true;if(older!=null){older.setEnabled(false);older.setText("Caricamento…");}
        var q=obj("kind",tab.equals("reel")?"reel":"","user",owner);if(cursor!=null){q.addProperty("before",l(cursor,"created"));q.addProperty("cursor",s(cursor,"id"));}
        work(()->{try{return app.network.call("SOCIAL",withOp("FEED",q));}catch(Exception e){SwingUtilities.invokeLater(()->{busy=false;if(older!=null){older.setEnabled(true);older.setText("Riprova");}});throw e;}},r->{
            if(older!=null){body.remove(older);older=null;}var rows=a(r,"items");busy=false;more=rows.size()==8;
            for(var v:rows){cursor=v.getAsJsonObject();addRow(postCard(cursor));}
            if(rows.isEmpty()&&cursor==null)addRow(paragraph("Ancora nessuna pubblicazione."));
            if(more){older=Ui.button("Carica altri contenuti",this::next);body.add(older);}body.revalidate();body.repaint();
        });
    }
    static JsonObject withOp(String op,JsonObject p){p.addProperty("op",op);return p;}
    private void single(String id){tab="post";post=id;clear("Pubblicazione");social("POST",obj("post",id),p->addRow(postCard(p)));}
    private JPanel postCard(JsonObject p){
        String id=s(p,"id"),kind=s(p,"kind");var name=Ui.button(s(p,"name")+"  @"+s(p,"username"),()->profile(s(p,"author")));
        var controls=Ui.row(5);var like=new JButton();Runnable likeLabel=()->like.setText((b(p,"liked")?"♥  ":"♡  ")+l(p,"likes")+" · Mi piace");likeLabel.run();
        like.addActionListener(e->{like.setEnabled(false);boolean on=!b(p,"liked");social("LIKE",obj("post",id,"on",on),r->{p.addProperty("liked",on);p.addProperty("likes",l(p,"likes")+(on?1:-1));likeLabel.run();like.setEnabled(true);});});controls.add(like);
        controls.add(Ui.button("Commenti · "+l(p,"comments"),()->comments(id)));controls.add(Ui.button("Condividi in chat",()->share(p)));
        var content=Ui.col(name,Ui.space(7),paragraph(s(p,"caption")));if(!kind.equals("post")){
            String alt=s(p,"alternative");content.add(Ui.space(6));content.add(paragraph(alt));if(kind.equals("reel"))content.add(Ui.primary("▶  Riproduci reel",()->player.accept("post/"+id)));
            else {var picture=new JLabel();picture.getAccessibleContext().setAccessibleName(alt);content.add(picture);work(()->{
                var bytes=new SocialFiles(app).transfer(id,null);return ChatMedia.icon(ChatMedia.thumbnail(new ByteArrayInputStream(bytes),280));},image->{picture.setIcon(image);content.revalidate();body.revalidate();});}
        }
        if(s(p,"author").equals(app.userId))controls.add(Ui.button("Elimina",()->{if(JOptionPane.showConfirmDialog(this,"Eliminare questa pubblicazione?","Charvis",JOptionPane.YES_NO_OPTION)==0)social("POST_DELETE",obj("post",id),r->feed("feed",""));}));
        content.add(Ui.space(9));content.add(controls);var card=new Ui.Card(new BorderLayout(),Theme.PANEL){public Dimension getMaximumSize(){return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);}};Ui.pad(card,12,16,12,16);card.add(content);card.setAlignmentX(LEFT_ALIGNMENT);return card;
    }
    private void comments(String id){clear("Commenti");addRow(Ui.button("← Pubblicazione",()->single(id)));
        var input=Ui.field("Scrivi un commento");var send=Ui.primary("Invia",()->social("COMMENT",obj("post",id,"text",input.getText(),"nonce",id()),r->comments(id)));
        input.addActionListener(e->send.doClick());addRow(Ui.row(6,field("Il tuo commento",input),send));
        social("COMMENTS",obj("post",id),r->{if(a(r,"items").isEmpty())addRow(paragraph("Scrivi il primo commento."));for(var v:a(r,"items")){var c=v.getAsJsonObject();addRow(card(Ui.title(s(c,"name"),15),paragraph(s(c,"body"))));}});}
    private void share(JsonObject p){
        var targets=new ArrayList<Person>();for(var v:a(app.snapshot,"conversations")){var cv=v.getAsJsonObject();if(s(cv,"kind").equals("direct")&&a(cv,"members").asList().stream().noneMatch(e->app.relation(s(e.getAsJsonObject(),"id")).equals("accepted")))continue;
            if(s(cv,"kind").equals("channel")&&s(cv,"role").equals("member"))continue;targets.add(new Person(s(cv,"id"),app.conversationName(cv)));}
        var pick=new JList<>(targets.toArray(Person[]::new));pick.getAccessibleContext().setAccessibleName("Chat destinatarie");if(JOptionPane.showConfirmDialog(this,new JScrollPane(pick),"Condividi nelle chat selezionate",JOptionPane.OK_CANCEL_OPTION)!=0)return;
        var selection=pick.getSelectedValuesList();var data=obj("text","Pubblicazione di "+s(p,"name")+" · "+s(p,"caption"),"postId",s(p,"id"));String batch=id();
        work(()->{var sharing=new Sharing(app);for(var dest:selection)sharing.sendOnce(dest.id(),"text",batch,()->data);app.syncBlocking();return selection.size();},n->status.setText("Condiviso in "+n+" chat."));
    }
    private void profile(String uid){
        clear(uid.equals(app.userId)?"Il mio profilo":"Profilo");tab="profile";owner=uid;resetPosts();
        social("PERSON",obj("user",uid),p->{
            var avatar=new Ui.Avatar(s(p,"name"),s(p,"color"),60);var photo=ChatMedia.icon(s(p,"photo"));if(photo!=null)avatar.photo=photo.getImage();
            var actions=Ui.row(5,Ui.button(l(p,"followers")+" follower",()->people(uid,true)),Ui.button(l(p,"follows")+" seguiti",()->people(uid,false)));
            var interests=a(p,"interests").asList().stream().map(e->s(e.getAsJsonObject(),"tag")).toList();
            if(uid.equals(app.userId))actions.add(Ui.button("Modifica profilo",()->edit(p,interests)));
            else{actions.add(Ui.primary(b(p,"following")?"Smetti di seguire":"Segui",()->social("FOLLOW",obj("user",uid,"on",!b(p,"following")),r->profile(uid))));
                String rel=app.relation(uid);if(rel.equals("accepted"))actions.add(Ui.button("Sfida 1v1",()->new GamePage(app,uid).open(this)));
                else if(rel.isEmpty()||rel.equals("incoming"))actions.add(Ui.button(rel.equals("incoming")?"Accetta amicizia":"Chiedi amicizia",()->work(()->{var v=app.network.call("CONTACT",obj("other",uid,"action",rel.isEmpty()?"request":"accept"));app.syncBlocking();return v;},v->profile(uid))));}
            addRow(card(Ui.row(12,avatar,Ui.col(Ui.title(s(p,"name"),23),Ui.label("@"+s(p,"username"),14,Theme.MUTED))),Ui.space(7),paragraph(s(p,"bio")),paragraph(String.join("  ·  ",interests)),Ui.space(5),actions));
            addRow(Ui.title("Pubblicazioni",18));next();
        });}
    private void edit(JsonObject p,List<String> interests){
        var name=Ui.field("Nome");name.setText(s(p,"name"));var bio=Ui.field("Bio");bio.setText(s(p,"bio"));var tags=Ui.field("Interessi");tags.setText(String.join(", ",interests));
        new PhotoEditor(this,"Modifica profilo","Salva",120,s(p,"photo"),Ui.col(field("Nome",name),field("Bio",bio),field("Interessi separati da virgole",tags)),photo->{
            var q=obj("name",name.getText(),"bio",bio.getText(),"tags",Arrays.stream(tags.getText().split(",")).map(String::strip).filter(t->!t.isEmpty()).toList());if(photo!=null)q.addProperty("photo",photo);social("PROFILE_SAVE",q,r->{app.sync();profile(app.userId);});return true;
        }).setVisible(true);}
    private void people(String uid,boolean incoming){clear(incoming?"Follower":"Seguiti");addRow(Ui.button("← Profilo",()->profile(uid)));peopleMore(uid,incoming,"");}
    private void peopleMore(String uid,boolean incoming,String after){social("PEOPLE",obj("user",uid,"direction",incoming?"followers":"follows","after",after),r->{var items=a(r,"items");for(var v:items){var p=v.getAsJsonObject();addRow(Ui.button(s(p,"name")+"  @"+s(p,"username"),()->profile(s(p,"id"))));}if(items.isEmpty())addRow(paragraph("Nessuna persona da mostrare."));if(items.size()==30){var next=Ui.button("Carica altri",()->peopleMore(uid,incoming,s(items.get(29).getAsJsonObject(),"username")));next.addActionListener(e->next.setVisible(false));addRow(next);}});}
    private void discover(){clear("Persone suggerite");var find=Ui.field("Nome o username");var results=Ui.col();Runnable search=()->social("SUGGEST",obj("search",find.getText()),r->{
        results.removeAll();for(var v:a(r,"items")){var p=v.getAsJsonObject();results.add(card(Ui.button(s(p,"name")+"  @"+s(p,"username"),()->profile(s(p,"id"))),Ui.space(4),Ui.label(l(p,"mutual")+" amici in comune  ·  "+l(p,"common_tags")+" interessi condivisi",14,Theme.MUTED)));results.add(Ui.space(8));}
        if(a(r,"items").isEmpty())results.add(paragraph("Nessun profilo trovato."));results.revalidate();results.repaint();});
        find.addActionListener(e->search.run());addRow(Ui.row(8,field("Cerca persone",find),Ui.button("Cerca",search)));addRow(results);search.run();}
    private void compose(){
        clear("Nuova pubblicazione");var caption=new JTextArea(3,38);caption.setLineWrap(true);var alt=new JTextArea(2,38);var subtitles=new JTextArea(4,38);var silent=new JCheckBox("Il reel è senza parlato");
        var kind=new JComboBox<>(new String[]{"Post di testo","Foto","Reel"});var filename=Ui.label("Nessun file scelto",13,Theme.MUTED);Path[] chosen={null};
        var attach=Ui.button("Scegli file…",()->{var dialog=new JFileChooser();dialog.setFileFilter(kind.getSelectedIndex()==1?new FileNameExtensionFilter("Foto JPEG o PNG","jpg","jpeg","png"):new FileNameExtensionFilter("Video MP4","mp4"));if(dialog.showOpenDialog(this)==0){chosen[0]=dialog.getSelectedFile().toPath();filename.setText(chosen[0].getFileName().toString());}});
        var media=Ui.col(Ui.row(8,attach,filename),field("Descrizione accessibile del media",alt));var subs=Ui.col(silent,field("Sottotitoli WebVTT per il parlato",subtitles));
        kind.addActionListener(e->{chosen[0]=null;filename.setText("Nessun file scelto");media.setVisible(kind.getSelectedIndex()!=0);subs.setVisible(kind.getSelectedIndex()==2);body.revalidate();});silent.addActionListener(e->subtitles.setEnabled(!silent.isSelected()));media.setVisible(false);subs.setVisible(false);
        addRow(field("Formato",kind));addRow(field("Didascalia",caption));addRow(media);addRow(subs);
        String nonce=id();var publish=new JButton("Pubblica");publish.addActionListener(e->{int k=kind.getSelectedIndex();Path f=chosen[0];if(k!=0&&f==null){status.setText("Scegli il file da pubblicare.");return;}
            String mime=k==0?"":k==2?"video/mp4":f.toString().toLowerCase(Locale.ROOT).endsWith(".png")?"image/png":"image/jpeg";var q=obj("op","POST_CREATE","kind",new String[]{"post","photo","reel"}[k],"mime",mime,"caption",caption.getText(),"alternative",alt.getText(),"captions",subtitles.getText(),"silent",silent.isSelected(),"nonce",nonce);
            publish.setEnabled(false);status.setText("Pubblicazione in corso…");work(()->{try{if(f!=null&&Files.size(f)>SocialFiles.LIMIT)throw new IOException("Il limite è 24 MiB");var r=app.network.call("SOCIAL",q);if(f!=null&&l(r,"published")==0)new SocialFiles(app).transfer(s(r,"id"),Files.readAllBytes(f));return r;}finally{SwingUtilities.invokeLater(()->publish.setEnabled(true));}},r->single(s(r,"id")));
        });addRow(publish);
    }
}
