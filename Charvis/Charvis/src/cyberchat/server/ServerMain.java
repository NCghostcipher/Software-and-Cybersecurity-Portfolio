package cyberchat.server;

import com.google.gson.*;
import cyberchat.common.*;
import javax.net.ssl.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;

/** TLS listener, bounded per-session writers, authenticated routing and scheduled expiry. */
public final class ServerMain implements AutoCloseable {
    public final Database db;
    private final SSLContext tls;
    private final Properties config;
    private final Map<String,Session> sessions=new ConcurrentHashMap<>();
    private final Semaphore slots;
    private final ExecutorService workers=Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService scheduler=Executors.newSingleThreadScheduledExecutor();
    private final Map<String,Ticket> tickets=new ConcurrentHashMap<>();
    private final Map<String,Attempt> attempts=new ConcurrentHashMap<>();
    private SSLServerSocket listener,files;
    private volatile boolean running=true;
    private final String roomPin=String.format(java.util.Locale.ROOT,"%08d",new java.security.SecureRandom().nextInt(100000000));
    private final String roomFingerprint;
    public Room.Address room(){return new Room.Address(config.getProperty("room.publicHost",Room.lanHost()),Integer.parseInt(config.getProperty("room.publicPort",String.valueOf(listener.getLocalPort()))),roomPin,roomFingerprint);}
    private boolean pathAllowed(Session s,String path){try{if(path.equals("/local"))return Room.local(s.socket.getInetAddress()); if(path.matches("/room/[0-9]{8}")){rate("pin:"+s.socket.getInetAddress().getHostAddress());return path.equals("/room/"+roomPin);}return false;}catch(Exception e){return false;}}
    private record Ticket(String uid,String cid,String blob,String op,long expires) {}
    private static final class Attempt{long start=System.currentTimeMillis();int count;}
    public ServerMain(Properties config) throws Exception {
        this.config=config;roomFingerprint=Room.serverFingerprint(config);db=new Database(config);slots=new Semaphore(Integer.parseInt(config.getProperty("sessions.max","40")));
        tls=Tls.context(Path.of(config.getProperty("tls.keystore","config/server.p12")),config.getProperty("tls.password"),true);Files.createDirectories(Path.of("data/blobs"));
    }
    public void start() throws Exception {
        listener=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket(Integer.parseInt(config.getProperty("port","7443")),50,java.net.InetAddress.getByName(config.getProperty("bind","127.0.0.1")));
        files=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket(Integer.parseInt(config.getProperty("files.port","7444")),20,java.net.InetAddress.getByName(config.getProperty("bind","127.0.0.1")));
        workers.submit(()->{while(running)try{SSLSocket s=(SSLSocket)files.accept();workers.submit(()->transfer(s));}catch(IOException e){if(running)System.err.println("FILE_ACCEPT_ERROR");}});
        scheduler.scheduleAtFixedRate(this::expireGames,1,1,TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(()->{tickets.entrySet().removeIf(e->e.getValue().expires<System.currentTimeMillis());attempts.entrySet().removeIf(e->System.currentTimeMillis()-e.getValue().start>600000);changed("");},3,3,TimeUnit.SECONDS);
        workers.submit(()->{while(running)try{
            SSLSocket s=(SSLSocket)listener.accept();s.setSoTimeout(20000);s.setTcpNoDelay(true);
            if(!slots.tryAcquire()){workers.submit(()->{try(s){Protocol.write(new DataOutputStream(s.getOutputStream()),obj("type","ERROR","errorCode","SERVER_BUSY","error","Server occupato. Riprova tra poco"));}catch(Exception ignored){}});continue;}
            workers.submit(()->{Session session=new Session(s);try{session.run();}finally{slots.release();}});
        }catch(IOException e){if(running)System.err.println("ACCEPT_ERROR");}});
        System.out.println("Charvis • TLS attivo sulla porta "+listener.getLocalPort()+" • file "+files.getLocalPort());
    }
    private void gameChanged(JsonObject row){
        var event=obj("type","game_updated","id",s(row,"id"),"state",s(row,"state"),"revision",l(row,"revision"),"host",s(row,"host"),"guest",s(row,"guest"),"kind",s(row,"kind"));
        sessions.values().stream().filter(x->x.uid.equals(s(row,"host"))||x.uid.equals(s(row,"guest"))).forEach(x->x.push(event));
    }
    private synchronized void expireGames(){try(var c=db.connection()){
        long now=System.currentTimeMillis();
        if(one(c,"SELECT id FROM board_games WHERE deadline>0 AND deadline<=? AND state='playing' LIMIT 1",now).isEmpty())return;
        c.setAutoCommit(false);JsonArray rows=BoardGames.expired(c,now);c.commit();for(var r:rows)gameChanged(r.getAsJsonObject());
    }catch(Exception e){if(running)System.err.println("Verifica orologi partite non riuscita");}}
    private void socialChanged(String op){sessions.values().forEach(s->s.push(obj("type","SOCIAL_CHANGED","op",op)));changed("");}
    private void changed(String cid){JsonObject e=obj("type","CHANGED","conversationId",cid);sessions.values().forEach(s->s.push(e));}
    private final class Session {
        final SSLSocket socket;final BlockingQueue<JsonObject> output=new ArrayBlockingQueue<>(128);String uid="",did="",pendingTotp="";volatile boolean closed;
        Session(SSLSocket s){socket=s;}
        void push(JsonObject p){if(!closed&&!output.offer(p))close();}
        void response(String rid,JsonObject result){
            String json=GSON.toJson(result);
            if(json.length()<70000){push(obj("type","RESPONSE","requestId",rid,"ok",true,"payload",result));return;}
            if(json.length()>4*1024*1024){push(obj("type","RESPONSE","requestId",rid,"ok",false,"error","Sincronizzazione troppo grande. Riduci il numero di conversazioni.","errorCode","SYNC_LIMIT"));return;}
            int index=0;
            for(int from=0;from<json.length();){int to=Math.min(from+48000,json.length());if(to<json.length()&&Character.isHighSurrogate(json.charAt(to-1)))to--;push(obj("type","RESPONSE_PART","requestId",rid,"part",index++,"data",json.substring(from,to),"last",to==json.length()));from=to;}
        }
        void close(){closed=true;sessions.remove(did,this);try{socket.close();}catch(Exception ignored){}}
        void run(){
            try(socket){socket.startHandshake();LiveWire wire=LiveWire.server(socket,path->pathAllowed(this,path));
                Future<?> writer=workers.submit(()->{try{while(!closed){JsonObject p=output.poll(5,TimeUnit.SECONDS);if(p!=null)wire.write(p);}}catch(Exception e){close();}});
                try{while(!closed){JsonObject req=wire.read();String rid=s(req,"requestId");try{JsonObject result=route(this,s(req,"type"),o(req,"payload"));response(rid,result);}catch(Exception e){String message=e instanceof IllegalArgumentException?e.getMessage():"Operazione non riuscita. Riprova";push(obj("type","RESPONSE","requestId",rid,"ok",false,"error",message,"errorCode",e instanceof IllegalArgumentException?"VALIDATION":"SERVICE_ERROR","retryable",!(e instanceof IllegalArgumentException)));if(!(e instanceof IllegalArgumentException))System.err.println("SERVICE_ERROR "+rid+" "+e.getClass().getSimpleName());}}}finally{writer.cancel(true);}
            }catch(Exception ignored){}finally{close();changed("");}
        }
    }
    private JsonObject route(Session session,String type,JsonObject p) throws Exception {
        if(!session.uid.isEmpty()&&type.equals("SOCIAL")&&SocialService.readOnly(s(p,"op"))&&!s(p,"op").equals("COIN_HOME")){
            try(var connection=db.connection()){return SocialService.handle(connection,session.uid,p,Boolean.parseBoolean(config.getProperty("club.verifyAge","false")));}
        }
        return mutate(session,type,p);
    }
    private synchronized JsonObject mutate(Session session,String type,JsonObject p) throws Exception {
        if(!session.uid.isEmpty()&&Set.of("REGISTER","LOGIN","RECOVER").contains(type))throw new IllegalArgumentException("La sessione è già autenticata");
        if(type.equals("PING"))return obj("time",System.currentTimeMillis());
        if(type.equals("REGISTER"))return db.register(p);
        if(type.equals("RECOVER")) {
            String name=require(p,"username",24).toLowerCase(Locale.ROOT);rate(session.socket.getInetAddress().getHostAddress()+name);
            String pass=require(p,"password",128);if(pass.length()<10||!pass.matches("(?s).*[A-Z].*")||!pass.matches("(?s).*[^a-zA-Z0-9].*"))throw new IllegalArgumentException("Password: almeno 10 caratteri, una maiuscola e un simbolo");
            try(var c=db.connection()){JsonObject u=one(c,"SELECT * FROM users WHERE username=?",name);if(u.isEmpty()||!s(u,"recovery").equals(Crypto.sha(s(p,"recovery").getBytes(java.nio.charset.StandardCharsets.UTF_8))))throw new IllegalArgumentException("Prova di recupero non valida");String recovery=Crypto.b64(Crypto.random(24));exec(c,"UPDATE users SET password=?,recovery=? WHERE id=?",Crypto.hashPassword(pass),Crypto.sha(recovery.getBytes(java.nio.charset.StandardCharsets.UTF_8)),s(u,"id"));revokeAll(s(u,"id"),"");return obj("recovery",recovery);}
        }
        if(type.equals("LOGIN")) {
            String username=require(p,"username",24).toLowerCase(Locale.ROOT);rate(session.socket.getInetAddress().getHostAddress()+username);
            try(var c=db.connection()){
                JsonObject u=one(c,"SELECT * FROM users WHERE username=?",username);
                if(u.isEmpty()||!Crypto.verify(s(p,"password"),s(u,"password")))throw new IllegalArgumentException("Username o password non corretti");
                if(!s(u,"totp").isEmpty()&&!Crypto.verifyTotp(s(u,"totp"),s(p,"totp")))throw new IllegalArgumentException("Inserisci un codice a due fattori valido");
                String did=require(p,"deviceId",64),uid=s(u,"id");JsonObject d=one(c,"SELECT * FROM devices WHERE id=?",did);
                if(!d.isEmpty()&&!s(d,"user_id").equals(uid))throw new IllegalArgumentException("Dispositivo già associato a un altro account");
                if(d.isEmpty()){
                    JsonArray existing=query(c,"SELECT id FROM devices WHERE user_id=? AND approved=1",uid);if(existing.size()>=2)throw new IllegalArgumentException("Due dispositivi già collegati. Revocane uno prima di aggiungerne un altro");
                    exec(c,"INSERT INTO devices(id,user_id,name,bundle,approved,last_seen) VALUES(?,?,?,?,?,?)",did,uid,require(p,"deviceName",80),GSON.toJson(o(p,"bundle")),existing.isEmpty()?1:0,System.currentTimeMillis());
                    d=one(c,"SELECT * FROM devices WHERE id=?",did);
                }else if(!s(d,"bundle").equals(GSON.toJson(o(p,"bundle"))))throw new IllegalArgumentException("Le chiavi del dispositivo sono cambiate. Usa un nuovo profilo locale");
                if(l(d,"approved")!=1){changed("");throw new IllegalArgumentException("Approva questo dispositivo da Impostazioni → Dispositivi su un client già autorizzato");}
                long active=sessions.values().stream().filter(x->x.uid.equals(uid)&&x!=session).count();if(active>=2&&!sessions.containsKey(did))throw new IllegalArgumentException("Limite di due sessioni per account");
                Session old=sessions.get(did);if(old!=null&&old!=session)old.close();session.uid=uid;session.did=did;sessions.put(did,session);session.socket.setSoTimeout(75000);exec(c,"UPDATE devices SET last_seen=? WHERE id=?",System.currentTimeMillis(),did);changed("");return obj("userId",uid);
            }
        }
        if(session.uid.isEmpty())throw new IllegalArgumentException("Accedi prima di continuare");String uid=session.uid,did=session.did;
        try(var c=db.connection()) {
            switch(type){
                case "GAME": {
                    c.setAutoCommit(false);JsonObject result;
                    try{result=BoardGames.handle(c,uid,p);c.commit();}catch(Exception e){c.rollback();throw e;}
                    if(!Set.of("list","get").contains(s(p,"op"))||b(result,"expiredOnRead"))gameChanged(result);
                    result.remove("expiredOnRead");
                    return result;
                }
                case "ROOM_INFO": {if(!Room.local(session.socket.getInetAddress()))throw new IllegalArgumentException("L’invito si consulta sull’host o in LAN");return obj("invite",room().invite(),"pin",roomPin,"host",room().host(),"port",room().port(),"fingerprint",roomFingerprint);}
                case "SOCIAL": {
                    c.setAutoCommit(false);JsonObject result;
                    try{result=SocialService.handle(c,uid,p,Boolean.parseBoolean(config.getProperty("club.verifyAge","false")));c.commit();}catch(Exception ex){c.rollback();throw ex;}
                    String op=s(p,"op");
                    if(op.equals("POST_DELETE"))Files.deleteIfExists(SocialMedia.path(s(p,"post")));
                    if(!SocialService.readOnly(op))socialChanged(op);
                    return result;
                }
                case "SOCIAL_MEDIA_TICKET": {
                    String post=require(p,"post",64),op=require(p,"op",8);
                    if(op.equals("put")){if(one(c,"SELECT id FROM social_posts WHERE id=? AND author=? AND published=0 AND kind IN ('photo','reel')",post,uid).isEmpty())throw new IllegalArgumentException("Caricamento non disponibile");}
                    else if(op.equals("get"))SocialService.post(c,uid,post);else throw new IllegalArgumentException("Operazione non valida");
                    String token=Crypto.b64(Crypto.random(32));tickets.put(token,new Ticket(uid,"",post,"social-"+op,System.currentTimeMillis()+60000));return obj("ticket",token,"port",files.getLocalPort());
                }
                case "SYNC": {JsonObject snap=db.snapshot(uid,did);JsonArray online=new JsonArray();sessions.values().stream().map(x->x.uid).distinct().forEach(online::add);snap.add("online",online);return snap;}
                case "SEARCH_USERS": {String q=require(p,"query",40).toLowerCase(Locale.ROOT);return obj("users",query(c,"SELECT id,username,name,bio,color FROM users WHERE username LIKE ? AND id<>? LIMIT 30",q+"%",uid));}
                case "CONVERSATION_CREATE": {JsonObject r=db.createConversation(uid,p);changed(s(r,"id"));return r;}
                case "INK_READ": {
                    String cid=require(p,"conversationId",64);var member=requireMember(c,uid,cid);Database.allowCommunication(c,uid,cid);
                    long since=Math.max(0,l(p,"since")),joined=l(member,"joined");
                    long clear=l(one(c,"SELECT MAX(sequence) AS n FROM messages WHERE conversation_id=? AND kind='ink_clear' AND created>=?",cid,joined),"n");
                    var rows=query(c,"SELECT id,conversation_id,client_id,device,sequence,payload FROM messages WHERE conversation_id=? AND kind='ink' AND created>=? AND sequence>? ORDER BY sequence LIMIT 8",cid,joined,Math.max(clear,since));
                    for(var value:rows){var r=value.getAsJsonObject();r.add("payload",parse(s(r,"payload")));}return obj("clear",clear,"items",rows);
                }
                case "MESSAGE_SEND": {JsonObject r=db.send(uid,did,p);String cid=s(p,"conversationId");
                    if(Set.of("ink","ink_clear").contains(s(p,"kind"))){var members=query(c,"SELECT user_id FROM members WHERE conversation_id=?",cid);
                        var users=new HashSet<String>();members.forEach(v->users.add(s(v.getAsJsonObject(),"user_id")));
                        sessions.values().stream().filter(x->users.contains(x.uid)).forEach(x->x.push(obj("type","ink_changed","conversationId",cid)));
                    }else changed(cid);return r;}
                case "MESSAGE_SCHEDULE_CANCEL": {JsonObject m=one(c,"SELECT * FROM messages WHERE id=?",s(p,"id"));if(!s(m,"sender").equals(uid)||l(m,"release_at")<=System.currentTimeMillis())throw new IllegalArgumentException("Messaggio non annullabile");exec(c,"DELETE FROM messages WHERE id=?",s(p,"id"));changed(s(m,"conversation_id"));return obj();}
                case "SCHEDULED":return obj("items",query(c,"SELECT id,conversation_id,release_at,revision FROM messages WHERE sender=? AND release_at>?",uid,System.currentTimeMillis()));
                case "RECEIPT": {String cid=s(p,"conversationId");requireMember(c,uid,cid);long max=l(one(c,"SELECT COALESCE(MAX(sequence),0) AS n FROM messages WHERE conversation_id=? AND (release_at=0 OR release_at<=?)",cid,System.currentTimeMillis()),"n");long seq=Math.max(0,Math.min(max,l(p,"sequence")));String col=b(p,"read")?"read_seq":"delivered_seq";exec(c,"UPDATE members SET "+col+"=CASE WHEN "+col+"<? THEN ? ELSE "+col+" END WHERE conversation_id=? AND user_id=?",seq,seq,cid,uid);return obj();}
                case "typing_start": case "typing_stop": case "TYPING": {String cid=require(p,"conversationId",64);requireMember(c,uid,cid);boolean typing=type.equals("TYPING")?b(p,"active"):type.equals("typing_start");Database.allowCommunication(c,uid,cid);JsonArray members=query(c,"SELECT user_id FROM members WHERE conversation_id=?",cid);Set<String> us=new HashSet<>();members.forEach(e->us.add(s(e.getAsJsonObject(),"user_id")));sessions.values().stream().filter(x->us.contains(x.uid)&&!x.uid.equals(uid)).forEach(x->x.push(obj("type",typing?"typing_start":"typing_stop","conversationId",cid,"userId",uid,"deviceId",did,"active",typing)));return obj();}
                case "PROFILE": {if(p.has("photo")){String photo=s(p,"photo");if(photo.length()>26000 || !photo.matches("[A-Za-z0-9+/=]*"))throw new IllegalArgumentException("Foto non valida");exec(c,"INSERT INTO portraits(user_id,photo) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET photo=excluded.photo",uid,photo);}exec(c,"UPDATE users SET name=?,bio=?,color=? WHERE id=?",require(p,"name",60),s(p,"bio").substring(0,Math.min(240,s(p,"bio").length())),require(p,"color",9),uid);changed("");return obj();}
                case "PASSWORD": {JsonObject u=one(c,"SELECT password FROM users WHERE id=?",uid);if(!Crypto.verify(s(p,"oldPassword"),s(u,"password")))throw new IllegalArgumentException("Password attuale errata");String np=require(p,"newPassword",128);if(np.length()<10||!np.matches("(?s).*[A-Z].*")||!np.matches("(?s).*[^a-zA-Z0-9].*"))throw new IllegalArgumentException("Password troppo debole");exec(c,"UPDATE users SET password=? WHERE id=?",Crypto.hashPassword(np),uid);revokeAll(uid,did);return obj();}
                case "SETTINGS": {String scope=require(p,"scope",80);JsonObject existing=one(c,"SELECT revision FROM settings WHERE user_id=? AND scope=?",uid,scope);long rev=l(existing,"revision");if(rev!=l(p,"revision"))throw new IllegalArgumentException("Preferenze cambiate su un altro dispositivo. Sincronizza prima di salvare");exec(c,"INSERT INTO settings(user_id,scope,value,revision) VALUES(?,?,?,?) ON CONFLICT(user_id,scope) DO UPDATE SET value=excluded.value,revision=excluded.revision",uid,scope,GSON.toJson(o(p,"value")),rev+1);return obj("revision",rev+1);}
                case "CONTACT": {String other=require(p,"other",64),action=s(p,"action");if(other.equals(uid)||one(c,"SELECT id FROM users WHERE id=?",other).isEmpty())throw new IllegalArgumentException("Contatto non valido");if(!Set.of("request","accept","remove","block","unblock").contains(action))throw new IllegalArgumentException("Azione non valida");String mine=s(one(c,"SELECT state FROM relations WHERE owner=? AND other=?",uid,other),"state");
                    String theirs=s(one(c,"SELECT state FROM relations WHERE owner=? AND other=?",other,uid),"state");
                    c.setAutoCommit(false);
                    if(action.equals("request")||action.equals("accept")){
                        if(mine.equals("blocked")||theirs.equals("blocked"))throw new IllegalArgumentException("Contatto bloccato");
                        if(action.equals("request")&&(mine.equals("accepted")||mine.equals("incoming")))throw new IllegalArgumentException("Verifica lo stato della richiesta nei contatti");
                        if(action.equals("accept")&&!(mine.equals("incoming")&&theirs.equals("outgoing")))throw new IllegalArgumentException("Richiesta non presente");
                        String sql="INSERT INTO relations(owner,other,state) VALUES(?,?,?) ON CONFLICT(owner,other) DO UPDATE SET state=excluded.state";
                        exec(c,sql,uid,other,action.equals("request")?"outgoing":"accepted");
                        exec(c,sql,other,uid,action.equals("request")?"incoming":"accepted");
                    }else{
                        exec(c,"DELETE FROM relations WHERE ((owner=? AND other=?) OR (owner=? AND other=?)) AND state<>'blocked'",uid,other,other,uid);
                        if(action.equals("block"))exec(c,"INSERT INTO relations(owner,other,state) VALUES(?,?,'blocked') ON CONFLICT(owner,other) DO UPDATE SET state='blocked'",uid,other);
                        if(action.equals("unblock"))exec(c,"DELETE FROM relations WHERE owner=? AND other=? AND state='blocked'",uid,other);
                    }
                    if(action.equals("block")||action.equals("remove"))exec(c,"DELETE FROM messages WHERE release_at>? AND conversation_id IN (SELECT c.id FROM conversations c JOIN members a ON a.conversation_id=c.id JOIN members b ON b.conversation_id=c.id WHERE c.kind='direct' AND a.user_id=? AND b.user_id=?)",System.currentTimeMillis(),uid,other);
                    if(action.equals("block")||action.equals("remove")){
                        exec(c,"UPDATE coin_tables SET state='cancelled' WHERE ((host=? AND guest=?) OR (host=? AND guest=?)) AND state IN ('invited','ready')",uid,other,other,uid);
                        if(Set.of("block","remove").contains(action))BoardGames.cancelPair(c,uid,other);
                        exec(c,"UPDATE casino_tables SET state='cancelled' WHERE ((host=? AND guest=?) OR (host=? AND guest=?)) AND state IN ('invited','ready')",uid,other,other,uid);
                        if(action.equals("block"))exec(c,"DELETE FROM social_follows WHERE (follower=? AND followee=?) OR (follower=? AND followee=?)",uid,other,other,uid);
                    }
                    c.commit();socialChanged("CONTACT");return obj();}
                case "GROUP": {String cid=s(p,"conversationId"),action=s(p,"action"),other=s(p,"other");JsonObject m=requireMember(c,uid,cid);boolean owner=s(m,"role").equals("owner"),admin=owner||s(m,"role").equals("admin");
                    if(action.equals("leave")){if(owner)throw new IllegalArgumentException("Trasferisci prima la proprietà");exec(c,"DELETE FROM members WHERE conversation_id=? AND user_id=?",cid,uid);}
                    else if(!admin)throw new IllegalArgumentException("Permessi amministratore richiesti");
                    else if(action.equals("rename")){exec(c,"UPDATE conversations SET name=?,description=? WHERE id=?",require(p,"name",80),s(p,"description"),cid);}
                    else if(action.equals("add")){if(one(c,"SELECT id FROM users WHERE id=?",other).isEmpty())throw new IllegalArgumentException("Utente inesistente");if(one(c,"SELECT owner FROM relations WHERE owner=? AND other=? AND state='accepted'",other,uid).isEmpty())throw new IllegalArgumentException("Il contatto deve prima accettare la tua richiesta");exec(c,"INSERT INTO members(conversation_id,user_id,role,joined) VALUES(?,?,?,?) ON CONFLICT DO NOTHING",cid,other,"member",System.currentTimeMillis());}
                    else if(action.equals("remove")){if(other.equals(s(m,"owner")))throw new IllegalArgumentException("Il proprietario non può essere rimosso");JsonObject om=one(c,"SELECT role FROM members WHERE conversation_id=? AND user_id=?",cid,other);if(s(om,"role").equals("admin")&&!owner)throw new IllegalArgumentException("Solo il proprietario può rimuovere un amministratore");exec(c,"DELETE FROM members WHERE conversation_id=? AND user_id=?",cid,other);}
                    else if(Set.of("promote","demote","transfer").contains(action)){if(!owner)throw new IllegalArgumentException("Solo il proprietario può modificare questi ruoli");if(other.equals(uid)||one(c,"SELECT role FROM members WHERE conversation_id=? AND user_id=?",cid,other).isEmpty())throw new IllegalArgumentException("Membro non valido");if(action.equals("transfer")){exec(c,"UPDATE members SET role='admin' WHERE conversation_id=? AND user_id=?",cid,uid);exec(c,"UPDATE conversations SET owner=? WHERE id=?",other,cid);}exec(c,"UPDATE members SET role=? WHERE conversation_id=? AND user_id=?",action.equals("transfer")?"owner":action.equals("promote")?"admin":"member",cid,other);}
                    else throw new IllegalArgumentException("Azione sconosciuta");exec(c,"UPDATE conversations SET revision=revision+1 WHERE id=?",cid);changed(cid);return obj();}
                case "DEVICE_APPROVE": {JsonObject d=one(c,"SELECT id FROM devices WHERE id=? AND user_id=?",s(p,"id"),uid);if(d.isEmpty())throw new IllegalArgumentException("Dispositivo non trovato");if(query(c,"SELECT id FROM devices WHERE user_id=? AND approved=1",uid).size()>=2)throw new IllegalArgumentException("Limite dispositivi raggiunto");exec(c,"UPDATE devices SET approved=1 WHERE id=?",s(p,"id"));changed("");return obj();}
                case "DEVICE_REVOKE": {String id=s(p,"id");if(id.equals(did))throw new IllegalArgumentException("Usa Esci per questo dispositivo");exec(c,"UPDATE devices SET approved=0 WHERE id=? AND user_id=?",id,uid);Session d=sessions.get(id);if(d!=null&&d.uid.equals(uid))d.close();changed("");return obj();}
                case "2FA_SETUP": {String secret=Crypto.b64(Crypto.random(20));session.pendingTotp=secret;return obj("secret",Crypto.base32(Crypto.un64(secret)),"uri","otpauth://totp/Charvis?secret="+Crypto.base32(Crypto.un64(secret))+"&issuer=Charvis");}
                case "2FA_CONFIRM": {if(session.pendingTotp.isEmpty()||!Crypto.verifyTotp(session.pendingTotp,s(p,"code")))throw new IllegalArgumentException("Codice non valido");exec(c,"UPDATE users SET totp=? WHERE id=?",session.pendingTotp,uid);session.pendingTotp="";return obj();}
                case "2FA_DISABLE": {JsonObject u=one(c,"SELECT * FROM users WHERE id=?",uid);if(!Crypto.verify(s(p,"password"),s(u,"password"))||!Crypto.verifyTotp(s(u,"totp"),s(p,"code")))throw new IllegalArgumentException("Verifica non valida");exec(c,"UPDATE users SET totp='' WHERE id=?",uid);return obj();}
                case "STATUS_CREATE": {String content=require(p,"content",1200),id=id();String image=s(p,"image"),style=s(p,"style");if(image.length()>80000||!image.matches("[A-Za-z0-9+/=]*"))throw new IllegalArgumentException("Immagine troppo grande");exec(c,"INSERT INTO statuses(id,author,content,created,expires) VALUES(?,?,?,?,?)",id,uid,content,System.currentTimeMillis(),System.currentTimeMillis()+86400000);exec(c,"INSERT INTO status_styles(status_id,style,image) VALUES(?,?,?)",id,style.matches("#[0-9A-Fa-f]{6}")?style:"#31304E",image);changed("");return obj("id",id);}
                case "STATUS_DELETE": {exec(c,"DELETE FROM status_styles WHERE status_id IN (SELECT id FROM statuses WHERE id=? AND author=?)",s(p,"id"),uid);exec(c,"DELETE FROM statuses WHERE id=? AND author=?",s(p,"id"),uid);changed("");return obj();}
                case "FILE_TICKET": {String cid=require(p,"conversationId",64);requireMember(c,uid,cid);if(s(p,"op").equals("upload"))Database.allowCommunication(c,uid,cid);String op=s(p,"op"),blob=op.equals("upload")?id():require(p,"blob",64);if(op.equals("download")&&one(c,"SELECT id FROM blobs WHERE id=? AND conversation_id=?",blob,cid).isEmpty())throw new IllegalArgumentException("Allegato non disponibile");if(!Set.of("upload","download").contains(op))throw new IllegalArgumentException("Operazione non valida");String token=Crypto.b64(Crypto.random(32));tickets.put(token,new Ticket(uid,cid,blob,op,System.currentTimeMillis()+60000));return obj("ticket",token,"blob",blob,"port",files.getLocalPort());}
                case "CALL_SIGNAL": {String cid=require(p,"conversationId",64);Database.allowCommunication(c,uid,cid);String target=require(p,"to",64);requireMember(c,target,cid);String action=require(p,"action",20);if(!Set.of("INVITE","ACCEPT","REJECT","BUSY","END","OFFER","ANSWER","ICE","PEERS","SOUND").contains(action))throw new IllegalArgumentException("Segnale chiamata non valido");if(!one(c,"SELECT owner FROM relations WHERE ((owner=? AND other=?) OR (owner=? AND other=?)) AND state='blocked'",uid,target,target,uid).isEmpty())throw new IllegalArgumentException("Contatto bloccato");Session peer=sessions.values().stream().filter(x->x.uid.equals(target)).findFirst().orElseThrow(()->new IllegalArgumentException("Il contatto è offline"));peer.push(obj("type","CALL_SIGNAL","conversationId",cid,"from",uid,"fromDevice",did,"action",action,"callId",require(p,"callId",64),"signalId",require(p,"signalId",64),"payload",o(p,"payload")));return obj();}
                case "REPORT": {exec(c,"INSERT INTO reports(id,author,subject,reason,created) VALUES(?,?,?,?,?)",id(),uid,require(p,"subject",100),require(p,"reason",1500),System.currentTimeMillis());return obj();}
                case "ADMIN": {if(l(one(c,"SELECT admin FROM users WHERE id=?",uid),"admin")!=1)throw new IllegalArgumentException("Accesso riservato all'amministratore");return obj("sessions",sessions.size(),"users",query(c,"SELECT id,username,name,created FROM users"),"messages",l(one(c,"SELECT COUNT(*) AS n FROM messages"),"n"),"reports",query(c,"SELECT * FROM reports ORDER BY created DESC LIMIT 100"),"diskFree",Path.of("data").toFile().getUsableSpace());}
                case "LOGOUT": {workers.submit(()->{try{Thread.sleep(200);}catch(Exception ignored){}session.close();});return obj();}
                default:throw new IllegalArgumentException("Comando non supportato: "+type);
            }
        }
    }
    private synchronized void rate(String key){Attempt a=attempts.computeIfAbsent(key,x->new Attempt());if(System.currentTimeMillis()-a.start>60000){a.start=System.currentTimeMillis();a.count=0;}if(++a.count>15)throw new IllegalArgumentException("Troppi tentativi. Attendi un minuto");}
    private void revokeAll(String uid,String except){sessions.values().stream().filter(s->s.uid.equals(uid)&&!s.did.equals(except)).toList().forEach(Session::close);}
    private final Semaphore fileSlots=new Semaphore(8);
    private void transfer(SSLSocket socket){boolean acquired=fileSlots.tryAcquire();try(socket){if(!acquired)return;socket.setSoTimeout(30000);socket.startHandshake();DataInputStream in=new DataInputStream(socket.getInputStream());DataOutputStream out=new DataOutputStream(socket.getOutputStream());JsonObject hello=Protocol.read(in);Ticket t=tickets.remove(s(hello,"ticket"));if(t==null||t.expires<System.currentTimeMillis())throw new IOException("Ticket scaduto");if(t.op.startsWith("social-")){
                try{if(t.op.equals("social-get"))SocialMedia.send(db,t.uid,t.blob,out);
                    else{SocialMedia.receive(db,t.uid,t.blob,l(hello,"size"),in,out);socialChanged("POST_CREATE");}}
                catch(Exception ex){Protocol.write(out,obj("ok",false,"error",ex instanceof IllegalArgumentException?ex.getMessage():"Contenuto multimediale non valido"));}return;
            }try(var c=db.connection()){requireMember(c,t.uid,t.cid);}
            Path file=Path.of("data/blobs",t.blob);
            if(t.op.equals("upload")){long size=l(hello,"size");String hash=s(hello,"hash");if(size<28||size>50L*1024*1024+28)throw new IOException("Dimensione non consentita");if(Path.of("data").toFile().getUsableSpace()<size+10485760)throw new IOException("Spazio esaurito");Path part=file.resolveSibling(t.blob+".part");try(OutputStream f=Files.newOutputStream(part)){byte[] buffer=new byte[65536];long remaining=size;while(remaining>0){int n=in.read(buffer,0,(int)Math.min(buffer.length,remaining));if(n<0)throw new EOFException();f.write(buffer,0,n);remaining-=n;}}if(!Crypto.sha(Files.readAllBytes(part)).equals(hash)){Files.deleteIfExists(part);throw new IOException("Hash non valido");}Files.move(part,file,StandardCopyOption.REPLACE_EXISTING);try(var c=db.connection()){exec(c,"INSERT INTO blobs(id,conversation_id,owner,size,hash,created) VALUES(?,?,?,?,?,?)",t.blob,t.cid,t.uid,size,hash,System.currentTimeMillis());}Protocol.write(out,obj("ok",true,"blob",t.blob));}
            else{try(var c=db.connection()){JsonObject b=one(c,"SELECT size,hash FROM blobs WHERE id=?",t.blob);Protocol.write(out,obj("ok",true,"size",l(b,"size"),"hash",s(b,"hash")));try(InputStream f=Files.newInputStream(file)){f.transferTo(out);}out.flush();}}
        }catch(Exception ignored){}finally{if(acquired)fileSlots.release();}}
    @Override public void close(){running=false;try{listener.close();files.close();}catch(Exception ignored){}sessions.values().forEach(Session::close);workers.shutdownNow();scheduler.shutdownNow();}
    public static void main(String[] args) throws Exception {Properties p=new Properties();try(InputStream in=Files.newInputStream(Path.of(args.length>0?args[0]:"config/server.properties"))){p.load(in);}ServerMain server=new ServerMain(p);server.start();System.out.println("Stanza Charvis · "+server.room().invite());Runtime.getRuntime().addShutdownHook(new Thread(server::close));Thread.currentThread().join();}
}
