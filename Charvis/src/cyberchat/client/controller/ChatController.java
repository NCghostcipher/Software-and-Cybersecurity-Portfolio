package cyberchat.client.controller;

import com.google.gson.*;
import cyberchat.common.*;
import cyberchat.client.network.*;
import cyberchat.client.service.*;
import java.nio.file.*;
import java.nio.charset.*;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.*;
import static cyberchat.common.Json.*;

/** Coordinates networking, crypto, local queue and presentation; UI mutations always use the EDT. */
public final class ChatController implements AutoCloseable {
    public final ConnectionManager network=new ConnectionManager();
    public Vault vault;public CryptoService crypto;
    public volatile JsonObject snapshot=obj();public volatile long snapshotVersion;
    public volatile String userId="",activeId="",connectionState="Offline";
    public Runnable onChange=()->{};
    public volatile Runnable socialEvent=()->{}, mobileChatEvent=()->{};
    public volatile java.util.function.BooleanSupplier mobileBusy=()->false;
    public volatile java.util.function.Predicate<JsonObject> mobileSignal=e->false;
    public java.util.function.Consumer<JsonObject> onSignal=e->{};
    public java.util.function.Consumer<Throwable> onError=e->{};
    public java.util.function.Consumer<String> onTyping=s->{};
    public java.util.function.Consumer<JsonObject> onNotification=n->{};
    public volatile boolean visible=true;
    public final ExecutorService tasks=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"cyberchat-services");t.setDaemon(true);return t;});
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"cyberchat-sync");t.setDaemon(true);return t;});
    private JsonObject local=obj(),outbox=obj("items",new JsonArray());private boolean syncing;
    private String username="",password="",host="";private int port;private Properties config;
    public ChatController(){
        network.status=s->{connectionState=s;notifyUi();};
        network.events=e->{
            String type=s(e,"type");
            switch(type){
                case "CHANGED" -> sync();
                case "typing_start","typing_stop","TYPING" -> receiveTyping(e);
                case "SOCIAL_CHANGED" -> socialEvent.run();
                case "CALL_SIGNAL" -> {if(!mobileSignal.test(e))onSignal.accept(e);}
                default -> {}
            }
            for(var listener:liveListeners)listener.accept(e);
        };
        timer.scheduleAtFixedRate(()->{if(typingPeers.values().removeIf(t->t.until()<System.currentTimeMillis()))showTyping();},1,1,TimeUnit.SECONDS);
        timer.scheduleAtFixedRate(()->{if(network.isOpen()&&!userId.isEmpty()){network.request("PING",obj());sync();}},10,10,TimeUnit.SECONDS);
    }
    public final CopyOnWriteArrayList<java.util.function.Consumer<JsonObject>> liveListeners=new CopyOnWriteArrayList<>();
    private record Typist(String conversation,String uid,long until){}
    private final ConcurrentMap<String,Typist> typingPeers=new ConcurrentHashMap<>();
    private void receiveTyping(JsonObject e){
        String cid=s(e,"conversationId"),uid=s(e,"userId"),key=cid+"/"+uid+"/"+s(e,"deviceId");
        if(b(e,"active"))typingPeers.put(key,new Typist(cid,uid,System.currentTimeMillis()+4800));
        else typingPeers.remove(key);
        showTyping();
    }
    public String typingLabel(String cid){
        var names=typingPeers.values().stream().filter(t->t.conversation().equals(cid)&&t.until()>System.currentTimeMillis()).map(t->name(t.uid())).distinct().sorted().toList();
        return names.isEmpty()?"":String.join(", ",names)+(names.size()==1?" sta scrivendo…":" stanno scrivendo…");
    }
    private void showTyping(){SwingUtilities.invokeLater(()->onTyping.accept(typingLabel(activeId)));}
    public void typing(String cid,boolean active){
        if(!cid.isBlank()&&network.isOpen())network.request(active?"typing_start":"typing_stop",obj("conversationId",cid));
    }
    public void login(String username,String password,String totp,String host,int port,Path profile,Properties config,Runnable success){execute(()->{loginBlocking(username,password,totp,host,port,profile,config);SwingUtilities.invokeLater(success);});}
    public void loginBlocking(String username,String password,String totp,String host,int port,Path profile,Properties config) throws Exception {
        if(vault!=null&&!this.username.equals(username)){vault.close();vault=null;crypto=null;}
        this.config=config;this.username=username;this.password=password;this.host=host;this.port=port;
        if(vault==null){vault=new Vault(profile,password.toCharArray());crypto=new CryptoService(vault);callHistory=vault.get("calls");for(JsonElement value:callHistory.asMap().values()){JsonObject item=value.getAsJsonObject();if(Set.of("In attesa","In corso").contains(s(item,"status")))item.addProperty("status","Interrotta");}local=vault.get("local");if(local.isEmpty())local=obj("theme",cyberchat.client.ui.Theme.defaults(),"chats",obj(),"drafts",obj(),"saved",obj());JsonObject old=o(local,"theme");if(s(old,"name").equals("Carbonio")&&s(old,"sent").equals("#D6EC97")&&s(old,"accent").equals("#DAF694")&&s(old,"background").equals("#111216")){
            var current=cyberchat.client.ui.Theme.defaults();for(String key:List.of("name","sent","sent2","accent","background","received","sentText"))old.add(key,current.get(key).deepCopy());vault.put("local",local);}
            outbox=vault.get("outbox");if(outbox.isEmpty())outbox=obj("items",new JsonArray());}
        network.configure(config);network.connect(host,port,Path.of(config.getProperty("tls.truststore","config/trust.p12")),config.getProperty("tls.password"));
        JsonObject r=network.call("LOGIN",obj("username",username,"password",password,"totp",totp,"deviceId",crypto.deviceId,"deviceName",System.getProperty("os.name")+" · "+profile.getFileName(),"bundle",crypto.bundle()));
        userId=s(r,"userId");syncBlocking();flush();connectionState="Connesso · TLS 1.3";
    }
    public void reconnect(){execute(()->{network.configure(config);network.connect(host,port,Path.of(config.getProperty("tls.truststore","config/trust.p12")),config.getProperty("tls.password"));network.call("LOGIN",obj("username",username,"password",password,"deviceId",crypto.deviceId,"deviceName",System.getProperty("os.name"),"bundle",crypto.bundle()));syncBlocking();flush();});}
    public void execute(Checked action){tasks.submit(()->{try{action.run();}catch(Exception e){SwingUtilities.invokeLater(()->onError.accept(e));}});}
    @FunctionalInterface public interface Checked{void run() throws Exception;}
    public void command(String type,JsonObject payload,Runnable after){execute(()->{network.call(type,payload);syncBlocking();if(after!=null)SwingUtilities.invokeLater(after);});}
    public synchronized void sync(){if(syncing||userId.isEmpty()||!network.isOpen())return;syncing=true;tasks.submit(()->{try{syncBlocking();}catch(Exception e){connectionState=e.getMessage();}finally{syncing=false;}});}
    public void syncBlocking() throws Exception {
        JsonObject snap=network.call("SYNC",obj());
        for(JsonElement ce:a(snap,"conversations")){JsonObject cv=ce.getAsJsonObject();Map<String,JsonObject> originals=new LinkedHashMap<>();JsonArray events=a(cv,"messages");
            for(JsonElement me:events){JsonObject m=me.getAsJsonObject();JsonObject content;try{content=crypto.decrypt(m);}catch(Exception e){content=obj("text","Impossibile decifrare questo messaggio su questo dispositivo","unavailable",true);}
                m.add("content",content);String kind=s(m,"kind"),target=s(m,"target");
                if(Set.of("text","file","poll","event").contains(kind))originals.put(s(m,"id"),m);
                else if(originals.containsKey(target)){JsonObject original=originals.get(target);switch(kind){
                    case "edit":original.add("content",content);original.addProperty("edited",true);break;
                    case "delete":original.add("content",obj("text","Messaggio eliminato","deleted",true));break;
                    case "reaction":{JsonObject reactions=o(original,"reactions");String emoji=s(content,"emoji");if(emoji.isEmpty())reactions.remove(s(m,"sender"));else reactions.addProperty(s(m,"sender"),emoji);original.add("reactions",reactions);break;}
                    case "vote":{JsonObject votes=o(original,"votes");votes.add(s(m,"sender"),content.get("option"));original.add("votes",votes);break;}
                    case "rsvp":{JsonObject votes=o(original,"rsvp");votes.addProperty(s(m,"sender"),s(content,"answer"));original.add("rsvp",votes);break;}
                    case "pin":original.addProperty("pinned",b(content,"pinned"));break;
                }}
            }
            JsonArray items=new JsonArray();for(JsonObject m:originals.values())if(!b(chat(s(cv,"id")),"hide:"+s(m,"id")))items.add(m);cv.add("items",items);
            if(!events.isEmpty()){long seq=l(events.get(events.size()-1).getAsJsonObject(),"sequence");network.request("RECEIPT",obj("conversationId",s(cv,"id"),"sequence",seq,"read",false));}
        }
        JsonObject previous=snapshot;snapshot=snap;if(!previous.equals(snap)){snapshotVersion++;mobileChatEvent.run();}vault.put("snapshot",snap);
        if(!previous.isEmpty())for(JsonElement ce:a(snap,"conversations")){
            JsonObject cv=ce.getAsJsonObject();String cid=s(cv,"id");long old=0;
            for(JsonElement p:a(previous,"conversations"))if(s(p.getAsJsonObject(),"id").equals(cid)){JsonArray items=a(p.getAsJsonObject(),"items");if(!items.isEmpty())old=l(items.get(items.size()-1).getAsJsonObject(),"sequence");}
            JsonArray items=a(cv,"items");if(items.isEmpty())continue;JsonObject last=items.get(items.size()-1).getAsJsonObject();JsonObject pref=theme(cid);
            if(l(last,"sequence")>old&&!s(last,"sender").equals(userId)&&!b(pref,"dnd")&&!b(chat(cid),"muted")){
                if(b(pref,"sounds"))SwingUtilities.invokeLater(()->{if(!java.awt.GraphicsEnvironment.isHeadless())java.awt.Toolkit.getDefaultToolkit().beep();});
                if(b(pref,"notifications")&&(!visible||!cid.equals(activeId)))SwingUtilities.invokeLater(()->onNotification.accept(obj("title",conversationName(cv),"text",s(o(last,"content"),"text"))));
            }
        }
        if(visible&&!activeId.isEmpty()&&b(theme(activeId),"readReceipts")){JsonArray items=a(conversation(activeId),"items");if(!items.isEmpty())network.request("RECEIPT",obj("conversationId",activeId,"sequence",l(items.get(items.size()-1).getAsJsonObject(),"sequence"),"read",true));}
        notifyUi();
    }
    public void notifyUi(){SwingUtilities.invokeLater(onChange);}
    public JsonObject conversation(String id){for(JsonElement e:a(snapshot,"conversations"))if(s(e.getAsJsonObject(),"id").equals(id))return e.getAsJsonObject();return obj();}
    public String name(String uid){JsonObject me=o(snapshot,"user");if(s(me,"id").equals(uid))return s(me,"name");for(JsonElement c:a(snapshot,"conversations"))for(JsonElement m:a(c.getAsJsonObject(),"members"))if(s(m.getAsJsonObject(),"id").equals(uid))return s(m.getAsJsonObject(),"name");for(var item:a(snapshot,"relations")){var r=item.getAsJsonObject();if(uid.equals(s(r,"other")))return s(r,"name");}return "Contatto";}
    public String conversationName(JsonObject cv){if(s(cv,"kind").equals("direct")){for(JsonElement m:a(cv,"members"))if(!s(m.getAsJsonObject(),"id").equals(userId))return s(m.getAsJsonObject(),"name");}return s(cv,"name");}
    public boolean online(String uid){return strings(a(snapshot,"online")).contains(uid);}
    public String relation(String peer){
        for(JsonElement entry:a(snapshot,"relations"))if(s(entry.getAsJsonObject(),"other").equals(peer))return s(entry.getAsJsonObject(),"state");
        return "";
    }
    public synchronized JsonObject calls(){return callHistory.deepCopy();}
    private JsonObject callHistory=obj();
    public synchronized void recordCall(String id,String cid,String mode,String direction,String status){
        JsonObject entry=o(callHistory,id);
        if(entry.isEmpty()){
            entry=obj("cid",cid,"mode",mode,"direction",direction,"time",System.currentTimeMillis(),"name",conversationName(conversation(cid)));
            callHistory.add(id,entry);
        }
        entry.addProperty("status",status);
        try{vault.put("calls",callHistory);}catch(Exception e){SwingUtilities.invokeLater(()->onError.accept(e));}
        notifyUi();
    }
    public synchronized JsonObject local(){return local;}
    public synchronized JsonObject chat(String cid){JsonObject chats=o(local,"chats");if(!chats.has(cid)){chats.add(cid,obj());local.add("chats",chats);}return o(chats,cid);}
    public synchronized JsonObject theme(String cid){return cyberchat.client.ui.Theme.merge(o(local,"theme"),cid.isEmpty()?obj():o(chat(cid),"theme"));}
    public synchronized void saveLocal(){if(vault!=null)execute(()->vault.put("local",local));}
    public void setTheme(String cid,JsonObject t){cyberchat.client.ui.Theme.validate(t);synchronized(this){if(cid.isEmpty())local.add("theme",t.deepCopy());else chat(cid).add("theme",t.deepCopy());}saveLocal();notifyUi();}
    public void resetChatTheme(String cid){chat(cid).remove("theme");saveLocal();notifyUi();}
    public synchronized void draft(String cid,String text){o(local,"drafts").addProperty(cid,text);saveLocal();}
    public synchronized String draft(String cid){return s(o(local,"drafts"),cid);}
    public void opened(String cid){activeId=cid;JsonObject cv=conversation(cid);JsonArray items=a(cv,"items");if(!items.isEmpty()&&b(theme(cid),"readReceipts"))network.request("RECEIPT",obj("conversationId",cid,"sequence",l(items.get(items.size()-1).getAsJsonObject(),"sequence"),"read",true));}
    public void send(String cid,String kind,JsonObject content,String target,long releaseAt){execute(()->sendBlocking(cid,kind,content,target,releaseAt));}
    public void sendBlocking(String cid,String kind,JsonObject content,String target,long releaseAt) throws Exception {
        sendWithExpiry(cid,kind,content,target,releaseAt,0);
    }
    public void sendWithExpiry(String cid,String kind,JsonObject content,String target,long releaseAt,long expires) throws Exception {
        JsonObject cv=conversation(cid);if(cv.isEmpty())throw new IllegalArgumentException("Apri una conversazione prima di inviare");
        String clientId=id();JsonObject payload=crypto.encrypt(content,a(cv,"devices"),cid+":"+clientId);
        JsonObject request=obj("conversationId",cid,"clientMessageId",clientId,"kind",kind,"target",target,"releaseAt",releaseAt,"expires",expires,"revision",l(cv,"revision"),"payload",payload);
        a(outbox,"items").add(request);vault.put("outbox",outbox);flush();
    }
    public synchronized int pending(){return a(outbox,"items").size();}
    public void flush() throws Exception {
        if(!network.isOpen()){notifyUi();return;}JsonArray queue=a(outbox,"items");
        for(int index=0;index<queue.size();){JsonObject req=queue.get(index).getAsJsonObject();if(b(req,"failed")){index++;continue;}try{network.call("MESSAGE_SEND",req);queue.remove(index);vault.put("outbox",outbox);}catch(Exception e){req.addProperty("failed",true);req.addProperty("error",e.getMessage());vault.put("outbox",outbox);notifyUi();throw e;}}syncBlocking();
    }
    public void retry(){execute(()->{for(JsonElement e:a(outbox,"items"))e.getAsJsonObject().remove("failed");flush();});}
    public void discardFailed(){execute(()->{JsonArray items=a(outbox,"items");for(int i=items.size()-1;i>=0;i--)if(b(items.get(i).getAsJsonObject(),"failed"))items.remove(i);vault.put("outbox",outbox);notifyUi();});}
    public void exportChat(String cid,Path path) throws Exception {StringBuilder out=new StringBuilder("Charvis — "+conversationName(conversation(cid))+"\n\n");for(JsonElement e:a(conversation(cid),"items")){JsonObject m=e.getAsJsonObject();out.append(java.time.Instant.ofEpochMilli(l(m,"created"))).append("  ").append(name(s(m,"sender"))).append("\n").append(s(o(m,"content"),"text")).append('\n').append('\n');}Files.writeString(path,out,StandardCharsets.UTF_8);}
    @Override public void close(){password="";timer.shutdownNow();network.close();tasks.shutdownNow();if(vault!=null)vault.close();}
}
