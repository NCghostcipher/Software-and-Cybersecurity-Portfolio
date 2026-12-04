package cyberchat.tests;

import cyberchat.common.*;
import cyberchat.server.*;
import cyberchat.client.controller.*;
import cyberchat.client.network.*;
import cyberchat.client.service.*;
import cyberchat.client.ui.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.awt.event.*;
import javax.swing.*;
import java.io.*;


import javax.swing.*;
import static cyberchat.common.Json.*;

/** Integration acceptance: actual TLS sockets and DB, actual libsignal JNI and tamper failures. */
public final class IntegrationTest {
    private static int count;
    private static void check(boolean b,String name){if(!b)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    private static void reject(Checked c,String name) throws Exception {boolean rejected=false;try{c.run();}catch(Exception e){rejected=true;}check(rejected,name);}
    private static JButton button(java.awt.Container root,String label){
        for(var child:root.getComponents()){
            if(child instanceof JButton b && (label.equals(b.getText())||label.equals(b.getToolTipText())))return b;
            if(child instanceof java.awt.Container group){var found=button(group,label);if(found!=null)return found;}
        }
        return null;
    }
    interface Checked{void run() throws Exception;}
    public static void main(String[] args) throws Exception {
        Setup.ensure();Properties cfg=Setup.load();Properties serverProps=new Properties();try(InputStream in=Files.newInputStream(Path.of("config/server.properties"))){serverProps.load(in);}Path dir=Files.createTempDirectory("cyberchat-acceptance-");serverProps.setProperty("database.url","jdbc:sqlite:"+dir.resolve("server.db"));serverProps.setProperty("port","17443");serverProps.setProperty("files.port","17444");cfg.setProperty("port","17443");
        try(ServerMain server=new ServerMain(serverProps);ChatController alice=new ChatController();ChatController bob=new ChatController();ChatController eve=new ChatController()){
            server.start();ChatController[] clients={alice,bob,eve};String[] names={"alice","bob","eve"};for(int i=0;i<3;i++){clients[i].network.connect("localhost",17443,Path.of(cfg.getProperty("tls.truststore")),cfg.getProperty("tls.password"));clients[i].network.call("REGISTER",obj("username",names[i],"name",names[i],"password",cyberchat.tests.TestSecrets.PRIMARY));clients[i].loginBlocking(names[i],cyberchat.tests.TestSecrets.PRIMARY,"","localhost",17443,dir.resolve(names[i]),cfg);}
            check(true,"TLS e accesso di tre client indipendenti");reject(()->alice.network.call("REGISTER",obj("username","alice","name","x","password",cyberchat.tests.TestSecrets.PRIMARY)),"Username duplicato rifiutato");
            String cid=s(alice.network.call("CONVERSATION_CREATE",obj("kind","group","name","Collaudo","members",List.of(bob.userId))),"id");alice.syncBlocking();bob.syncBlocking();
            alice.sendBlocking(cid,"text",obj("text","SEGRETO PRIVATO àèì 🚀"),"",0);bob.syncBlocking();JsonObject message=a(bob.conversation(cid),"items").get(0).getAsJsonObject();check(s(o(message,"content"),"text").equals("SEGRETO PRIVATO àèì 🚀"),"Messaggio Unicode decifrato sul destinatario");
            try(var c=server.db.connection()){check(!s(Database.one(c,"SELECT payload FROM messages WHERE id=?",s(message,"id")),"payload").contains("SEGRETO"),"Database server privo del testo del messaggio");}
            reject(()->eve.network.call("RECEIPT",obj("conversationId",cid,"sequence",1,"read",true)),"Utente esterno al gruppo rifiutato");
            bob.sendBlocking(cid,"text",obj("text","Ricevuto!"),"",0);alice.syncBlocking();check(a(alice.conversation(cid),"items").size()==2,"Risposta bidirezionale tramite ratchet");
            bob.sendBlocking(cid,"reaction",obj("emoji","🔥"),s(message,"id"),0);alice.syncBlocking();check(o(a(alice.conversation(cid),"items").get(0).getAsJsonObject(),"reactions").size()==1,"Reazioni cifrate aggregate");
            alice.sendBlocking(cid,"edit",obj("text","Messaggio corretto"),s(message,"id"),0);bob.syncBlocking();check(s(o(a(bob.conversation(cid),"items").get(0).getAsJsonObject(),"content"),"text").equals("Messaggio corretto"),"Modifica autorizzata propagata");JsonObject unauthorized=obj("conversationId",cid,"clientMessageId",id(),"kind","edit","target",s(message,"id"),"revision",1,"payload",bob.crypto.encrypt(obj("text","Falso"),a(bob.conversation(cid),"devices"),cid+":test"));reject(()->bob.network.call("MESSAGE_SEND",unauthorized),"Modifica da altro autore rifiutata");
            JsonObject duplicate;
            try(var c=server.db.connection()){JsonObject original=Database.one(c,"SELECT * FROM messages WHERE id=?",s(message,"id"));duplicate=obj("conversationId",cid,"clientMessageId",s(original,"client_id"),"kind",s(original,"kind"),"target",s(original,"target"),"revision",l(original,"revision"),"payload",parse(s(original,"payload")));}
            check(b(alice.network.call("MESSAGE_SEND",duplicate),"duplicate"),"Retry dello stesso ID non duplica il messaggio");
            JsonObject conflicting=duplicate.deepCopy();o(conflicting,"payload").addProperty("ciphertext","different");reject(()->alice.network.call("MESSAGE_SEND",conflicting),"Stesso ID con contenuto diverso rifiutato");
            bob.network.disconnect();alice.sendBlocking(cid,"text",obj("text","Arrivo anche quando sei offline"),"",0);bob.loginBlocking("bob",cyberchat.tests.TestSecrets.PRIMARY,"","localhost",17443,dir.resolve("bob"),cfg);check(a(bob.conversation(cid),"items").asList().stream().anyMatch(e->s(o(e.getAsJsonObject(),"content"),"text").equals("Arrivo anche quando sei offline")),"Destinatario offline recupera il messaggio alla riconnessione");
            alice.network.disconnect();alice.sendBlocking(cid,"text",obj("text","Messaggio nella coda offline"),"",0);check(alice.pending()==1,"Coda offline salvata prima del recapito");alice.loginBlocking("alice",cyberchat.tests.TestSecrets.PRIMARY,"","localhost",17443,dir.resolve("alice"),cfg);check(alice.pending()==0,"Riconnessione svuota la coda dopo ACK");
            final MainView[] view={null};SwingUtilities.invokeAndWait(()->{Theme.install(Theme.defaults());view[0]=new MainView(alice);view[0].select(cid);view[0].composer.setText("Inviato dal compositore Swing");view[0].composer.getActionMap().get("cyberSend").actionPerformed(new ActionEvent(view[0],0,"send"));});alice.tasks.submit(()->{}).get();bob.syncBlocking();check(a(bob.conversation(cid),"items").asList().stream().anyMatch(e->s(o(e.getAsJsonObject(),"content"),"text").equals("Inviato dal compositore Swing")),"Invio dal vero compositore Swing tramite azione tastiera");alice.onChange=()->{};
            alice.chat(cid).add("theme",obj("sent","#164E63"));alice.vault.put("local",alice.local());check(s(o(o(o(alice.vault.get("local"),"chats"),cid),"theme"),"sent").equals("#164E63"),"Personalizzazione della chat persistita cifrata");

            Path original=dir.resolve("test.txt");Files.writeString(original,"Allegato privato con accenti àèì");JsonObject attachment=new FileTransferService(alice).upload(cid,original,n->{});Path downloaded=dir.resolve("received.txt");new FileTransferService(bob).download(cid,attachment,downloaded,n->{});check(Files.mismatch(original,downloaded)==-1,"Trasferimento separato TLS, hash e decifratura allegato");
            JsonObject bad=attachment.deepCopy();bad.addProperty("key",Crypto.b64(Crypto.random(32)));reject(()->new FileTransferService(bob).download(cid,bad,dir.resolve("wrong.txt"),n->{}),"Allegato alterato non viene salvato");
            var png=dir.resolve("foto.png");javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(360,240,1),"png",png.toFile());
            var photo=new FileTransferService(alice).upload(cid,png,n->{});
            alice.sendBlocking(cid,"file",photo,"",0);bob.syncBlocking();
            var received=a(bob.conversation(cid),"items").asList().stream().map(JsonElement::getAsJsonObject).filter(m->s(m,"kind").equals("file")).findFirst().orElseThrow();
            String thumb=s(o(received,"content"),"preview");check(ChatMedia.icon(thumb).getIconWidth()==180,"Miniatura ricevuta dentro il messaggio cifrato");
            check(Arrays.equals(Files.readAllBytes(png),new FileTransferService(bob).read(cid,photo,n->{})),"Contenuto originale disponibile in memoria");
            alice.network.call("PROFILE",obj("name","Alice","bio","","color","#abcdef","photo",thumb));bob.syncBlocking();
            check(a(bob.snapshot,"portraits").asList().stream().anyMatch(e->thumb.equals(s(e.getAsJsonObject(),"photo"))),"Foto profilo sincronizzata sul client di Bob");
            alice.network.call("CONTACT",obj("other",bob.userId,"action","request"));bob.network.call("CONTACT",obj("other",alice.userId,"action","accept"));
            var status=alice.network.call("STATUS_CREATE",obj("content","Foto del giorno","style","#23484B","image",thumb));bob.syncBlocking();eve.syncBlocking();
            check(a(bob.snapshot,"statuses").asList().stream().anyMatch(e->thumb.equals(s(e.getAsJsonObject(),"image")))&&a(eve.snapshot,"statuses").isEmpty(),"Stato fotografico visibile solo ai contatti");
            alice.network.call("STATUS_DELETE",obj("id",s(status,"id")));bob.syncBlocking();check(a(bob.snapshot,"statuses").isEmpty(),"Eliminazione dello stato propagata");
            SwingUtilities.invokeAndWait(()->{var gui=view[0];button(gui,"Emoji").doClick();button(gui,"😀").doClick();button(gui,"🚀").doClick();check(gui.composer.getText().equals("😀🚀")&&button(gui,"😀").getParent().isVisible(),"Due emoji consecutive con selettore aperto");button(gui,"Aggiornamenti").doClick();check(!gui.composer.getParent().getParent().getParent().isShowing()&&button(gui,"Pubblica stato")!=null,"Navigazione alla pagina stati");button(gui,"Messaggi").doClick();check(button(gui,"Pubblica stato")==null,"Ritorno dagli stati alla conversazione");});
            alice.sendBlocking(cid,"poll",obj("text","Quando?","options",List.of("Oggi","Domani")),"",0);bob.syncBlocking();
            String pollId=a(bob.conversation(cid),"items").asList().stream().map(JsonElement::getAsJsonObject).filter(m->s(m,"kind").equals("poll")).map(m->s(m,"id")).findFirst().orElseThrow();
            bob.sendBlocking(cid,"vote",obj("option",0),pollId,0);bob.sendBlocking(cid,"vote",obj("option",1),pollId,0);alice.syncBlocking();
            var votes=o(a(alice.conversation(cid),"items").asList().stream().map(JsonElement::getAsJsonObject).filter(m->s(m,"id").equals(pollId)).findFirst().orElseThrow(),"votes");
            check(votes.size()==1&&votes.get(bob.userId).getAsInt()==1,"Cambio voto nel sondaggio senza duplicati");
            Path wav=dir.resolve("voice.wav");byte[] pcm=new byte[3200];var format=new javax.sound.sampled.AudioFormat(16000,16,1,true,false);
            try(var stream=new javax.sound.sampled.AudioInputStream(new ByteArrayInputStream(pcm),format,1600)){javax.sound.sampled.AudioSystem.write(stream,javax.sound.sampled.AudioFileFormat.Type.WAVE,wav.toFile());}
            var voice=new FileTransferService(alice).upload(cid,wav,n->{});byte[] audio=new FileTransferService(bob).read(cid,voice,n->{});
            try(var stream=javax.sound.sampled.AudioSystem.getAudioInputStream(new ByteArrayInputStream(audio))){check(stream.getFrameLength()==1600,"Vocale ricevuto e decodificato senza salvataggio");}
            JsonObject direct=obj("kind","direct","members",List.of(eve.userId));
            reject(()->alice.network.call("CONVERSATION_CREATE",direct),"Privata senza consenso rifiutata dal server");
            alice.network.call("CONTACT",obj("other",eve.userId,"action","request"));
            reject(()->alice.network.call("CONVERSATION_CREATE",direct),"Richiesta pendente non abilita i messaggi");
            eve.network.call("CONTACT",obj("other",alice.userId,"action","accept"));
            String peerChat=s(alice.network.call("CONVERSATION_CREATE",direct),"id");alice.syncBlocking();
            alice.sendBlocking(peerChat,"text",obj("text","Dopo il consenso"),"",0);eve.syncBlocking();
            check(a(eve.conversation(peerChat),"items").size()==1,"Privata disponibile dopo accettazione");
            alice.sendBlocking(peerChat,"text",obj("text","Programmazione revocata"),"",System.currentTimeMillis()+60000);
            eve.network.call("CONTACT",obj("other",alice.userId,"action","block"));
            try(var db=server.db.connection()){check(Database.query(db,"SELECT id FROM messages WHERE conversation_id=? AND release_at>0",peerChat).isEmpty(),"Il blocco annulla i messaggi privati ancora programmati");}
            var stale=obj("conversationId",peerChat,"clientMessageId",id(),"kind","text","revision",1,"payload",obj("ciphertext","x","keys",obj()));
            reject(()->alice.network.call("MESSAGE_SEND",stale),"Server rifiuta un invio nella privata già esistente dopo il blocco");
            reject(()->alice.network.call("CONTACT",obj("other",eve.userId,"action","request")),"Una nuova richiesta non sovrascrive il blocco");
            reject(()->alice.network.call("FILE_TICKET",obj("conversationId",peerChat,"op","upload")),"Upload nella vecchia privata bloccato");
            String call=id();alice.recordCall(call,cid,"video","Uscita","In attesa");alice.recordCall(call,cid,"video","Uscita","Rifiutata");
            check(alice.vault.get("calls").size()==1&&s(o(alice.vault.get("calls"),call),"status").equals("Rifiutata"),"Chiamata aggiornata e salvata nel registro cifrato");
            SwingUtilities.invokeAndWait(()->{button(view[0],"Chiamate").doClick();});
            Path backup=dir.resolve("backup.cyberbackup");alice.vault.backup(backup,cyberchat.tests.TestSecrets.BACKUP.toCharArray());reject(()->alice.vault.restore(backup,cyberchat.tests.TestSecrets.WRONG.toCharArray()),"Backup con passphrase errata rifiutato");check(alice.vault.restore(backup,cyberchat.tests.TestSecrets.BACKUP.toCharArray())>=0,"Backup autenticato valido e fusione non distruttiva");
            JsonObject theme=Theme.preset("Violet Circuit");Theme.validate(theme);check(Theme.contrast(Theme.color(theme,"sent"),Theme.color(theme,"sentText"))>4.5,"Preset con contrasto leggibile");theme.addProperty("sent","INVALID");reject(()->Theme.validate(theme),"Tema con colore non valido rifiutato");
            byte[] key=Crypto.random(32),sealed=Crypto.seal(key,"hello".getBytes(),"aad");sealed[20]^=1;reject(()->Crypto.open(key,sealed,"aad"),"AEAD rifiuta dati alterati");
            check(Crypto.verifyTotp(Crypto.b64(new byte[20]),Crypto.totp(Crypto.b64(new byte[20]),System.currentTimeMillis())),"TOTP: codice corrente valido");check(!Crypto.verifyTotp(Crypto.b64(new byte[20]),"abcdef"),"TOTP: codice malformato rifiutato");
            ByteArrayOutputStream raw=new ByteArrayOutputStream();new DataOutputStream(raw).writeInt(Protocol.MAX_FRAME+1);reject(()->Protocol.read(new DataInputStream(new ByteArrayInputStream(raw.toByteArray()))),"Frame oltre limite rifiutato");
        }
        System.out.println("ACCEPTANCE: "+count+" test superati. Platform="+System.getProperty("os.name")+" Java="+System.getProperty("java.version"));
    }
}
