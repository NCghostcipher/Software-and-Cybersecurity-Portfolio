package cyberchat.server;

import com.google.gson.*;
import cyberchat.common.*;
import java.sql.*;
import java.nio.file.*;
import java.util.*;
import static cyberchat.common.Json.*;

/** A connection belongs to exactly one operation. Writes are serialized for SQLite and PostgreSQL. */
public final class Database {
    private final String url,user,password;
    public Database(Properties config) throws Exception {
        url=config.getProperty("database.url","jdbc:sqlite:data/server.db");user=config.getProperty("database.user","");password=System.getenv().getOrDefault("CYBERCHAT_DB_PASSWORD",config.getProperty("database.password",""));
        Files.createDirectories(Path.of("data"));
        try(Connection c=connection();Statement st=c.createStatement()) {
            if(url.startsWith("jdbc:sqlite:"))st.execute("PRAGMA journal_mode=WAL");
            for(String q:new String[]{
                "CREATE TABLE IF NOT EXISTS users(id TEXT PRIMARY KEY,username TEXT UNIQUE NOT NULL,name TEXT NOT NULL,password TEXT NOT NULL,bio TEXT NOT NULL DEFAULT '',color TEXT NOT NULL DEFAULT '#8B5CF6',totp TEXT NOT NULL DEFAULT '',recovery TEXT NOT NULL,admin INTEGER NOT NULL DEFAULT 0,created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS portraits(user_id TEXT PRIMARY KEY,photo TEXT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS devices(id TEXT PRIMARY KEY,user_id TEXT NOT NULL,name TEXT NOT NULL,bundle TEXT NOT NULL,approved INTEGER NOT NULL,last_seen BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS conversations(id TEXT PRIMARY KEY,kind TEXT NOT NULL,name TEXT NOT NULL,description TEXT NOT NULL DEFAULT '',owner TEXT NOT NULL,revision INTEGER NOT NULL DEFAULT 1,created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS members(conversation_id TEXT NOT NULL,user_id TEXT NOT NULL,role TEXT NOT NULL,joined BIGINT NOT NULL,read_seq BIGINT NOT NULL DEFAULT 0,delivered_seq BIGINT NOT NULL DEFAULT 0,PRIMARY KEY(conversation_id,user_id))",
                "CREATE TABLE IF NOT EXISTS messages(id TEXT PRIMARY KEY,client_id TEXT NOT NULL,conversation_id TEXT NOT NULL,sender TEXT NOT NULL,device TEXT NOT NULL,sequence BIGINT NOT NULL,payload TEXT NOT NULL,kind TEXT NOT NULL,target TEXT NOT NULL DEFAULT '',created BIGINT NOT NULL,release_at BIGINT NOT NULL DEFAULT 0,expires BIGINT NOT NULL DEFAULT 0,revision INTEGER NOT NULL,UNIQUE(device,client_id),UNIQUE(conversation_id,sequence))",
                "CREATE TABLE IF NOT EXISTS settings(user_id TEXT NOT NULL,scope TEXT NOT NULL,value TEXT NOT NULL,revision INTEGER NOT NULL DEFAULT 1,PRIMARY KEY(user_id,scope))",
                "CREATE TABLE IF NOT EXISTS relations(owner TEXT NOT NULL,other TEXT NOT NULL,state TEXT NOT NULL,PRIMARY KEY(owner,other))",
                "CREATE TABLE IF NOT EXISTS statuses(id TEXT PRIMARY KEY,author TEXT NOT NULL,content TEXT NOT NULL,created BIGINT NOT NULL,expires BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS status_styles(status_id TEXT PRIMARY KEY,style TEXT NOT NULL,image TEXT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS blobs(id TEXT PRIMARY KEY,conversation_id TEXT NOT NULL,owner TEXT NOT NULL,size BIGINT NOT NULL,hash TEXT NOT NULL,created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS reports(id TEXT PRIMARY KEY,author TEXT NOT NULL,subject TEXT NOT NULL,reason TEXT NOT NULL,created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS audit(id TEXT PRIMARY KEY,actor TEXT NOT NULL,action TEXT NOT NULL,subject TEXT NOT NULL,created BIGINT NOT NULL)",
                "CREATE INDEX IF NOT EXISTS messages_sync ON messages(conversation_id,sequence)",
                "CREATE INDEX IF NOT EXISTS member_user ON members(user_id)"}) st.execute(q);
            for(String migration:List.of("social-v1.sql","games-v2.sql","casino-v3.sql"))try(var schema=Database.class.getResourceAsStream("/sql/"+migration)){
                if(schema==null)throw new IllegalStateException("Migrazione social mancante");
                c.setAutoCommit(false);
                for(String sql:new String(schema.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split(";"))if(!sql.isBlank())st.execute(sql);
                c.commit();
            }
        }
    }
    public Connection connection() throws SQLException {
        if(url.startsWith("jdbc:sqlite:")){
            Properties options=new Properties();options.setProperty("busy_timeout","7000");options.setProperty("transaction_mode","IMMEDIATE");
            return DriverManager.getConnection(url,options);
        }
        Connection c=DriverManager.getConnection(url,user,password);
        return c;
    }
    public static int exec(Connection c,String q,Object... args) throws SQLException {
        try(PreparedStatement s=c.prepareStatement(q)){bind(s,args);return s.executeUpdate();}
    }
    private static void bind(PreparedStatement s,Object[] args) throws SQLException {for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);}
    public static JsonArray query(Connection c,String q,Object... args) throws SQLException {
        try(PreparedStatement s=c.prepareStatement(q)){bind(s,args);try(ResultSet r=s.executeQuery()){JsonArray a=new JsonArray();ResultSetMetaData m=r.getMetaData();while(r.next()){JsonObject o=new JsonObject();for(int i=1;i<=m.getColumnCount();i++){Object v=r.getObject(i);o.add(m.getColumnLabel(i),GSON.toJsonTree(v));}a.add(o);}return a;}}
    }
    public static JsonObject one(Connection c,String q,Object... args) throws SQLException {JsonArray a=query(c,q,args);return a.isEmpty()?new JsonObject():a.get(0).getAsJsonObject();}
    public synchronized JsonObject register(JsonObject p) throws Exception {
        String username=require(p,"username",24).toLowerCase(Locale.ROOT), name=require(p,"name",60), password=require(p,"password",128);
        if(!username.matches("[a-z0-9_]{3,24}"))throw new IllegalArgumentException("Username: da 3 a 24 lettere, numeri o underscore");
        if(password.length()<10||!password.matches("(?s).*[A-Z].*")||!password.matches("(?s).*[^a-zA-Z0-9].*"))throw new IllegalArgumentException("Password: almeno 10 caratteri, una maiuscola e un simbolo");
        String id=id(),recovery=Crypto.b64(Crypto.random(24));
        try(Connection c=connection()) {
            if(!one(c,"SELECT id FROM users WHERE username=?",username).isEmpty())throw new IllegalArgumentException("Username già utilizzato");
            boolean first=query(c,"SELECT id FROM users LIMIT 1").isEmpty();
            c.setAutoCommit(false);
            try{exec(c,"INSERT INTO users(id,username,name,password,recovery,admin,created) VALUES(?,?,?,?,?,?,?)",id,username,name,Crypto.hashPassword(password),Crypto.sha(recovery.getBytes(java.nio.charset.StandardCharsets.UTF_8)),first?1:0,System.currentTimeMillis());
                String conv=id();exec(c,"INSERT INTO conversations(id,kind,name,owner,created) VALUES(?,?,?,?,?)",conv,"self","Messaggi personali",id,System.currentTimeMillis());exec(c,"INSERT INTO members(conversation_id,user_id,role,joined) VALUES(?,?,?,?)",conv,id,"owner",0);c.commit();
            }catch(Exception e){c.rollback();throw e;}
        }
        return obj("id",id,"recovery",recovery);
    }
    public synchronized JsonObject createConversation(String uid,JsonObject p) throws Exception {
        String kind=s(p,"kind");if(!Set.of("direct","group","channel","community").contains(kind))throw new IllegalArgumentException("Tipo conversazione non valido");
        List<String> requested=strings(a(p,"members"));if(requested.size()>39)throw new IllegalArgumentException("Massimo 40 membri");
        Set<String> members=new LinkedHashSet<>();members.add(uid);members.addAll(requested);
        try(Connection c=connection()) {
            for(String u:members){if(one(c,"SELECT id FROM users WHERE id=?",u).isEmpty())throw new IllegalArgumentException("Utente inesistente");if(!one(c,"SELECT owner FROM relations WHERE ((owner=? AND other=?) OR (owner=? AND other=?)) AND state='blocked'",u,uid,uid,u).isEmpty())throw new IllegalArgumentException("Contatto bloccato");}
            if(kind.equals("direct")){if(members.size()!=2)throw new IllegalArgumentException("Seleziona un contatto");requireAccepted(c,uid,requested.get(0));JsonObject existing=one(c,"SELECT c.id FROM conversations c JOIN members m ON c.id=m.conversation_id WHERE c.kind='direct' GROUP BY c.id HAVING SUM(CASE WHEN m.user_id IN (?,?) THEN 1 ELSE 0 END)=2",uid,requested.get(0));if(!existing.isEmpty())return existing;}
            String id=id(),name=kind.equals("direct")?"":require(p,"name",80);c.setAutoCommit(false);
            try{exec(c,"INSERT INTO conversations(id,kind,name,description,owner,created) VALUES(?,?,?,?,?,?)",id,kind,name,s(p,"description"),uid,System.currentTimeMillis());for(String m:members)exec(c,"INSERT INTO members(conversation_id,user_id,role,joined) VALUES(?,?,?,?)",id,m,m.equals(uid)?"owner":"member",System.currentTimeMillis());c.commit();}catch(Exception e){c.rollback();throw e;}
            return obj("id",id);
        }
    }
    public static JsonObject requireMember(Connection c,String uid,String cid) throws Exception {
        JsonObject m=one(c,"SELECT m.*,c.kind,c.owner,c.revision FROM members m JOIN conversations c ON c.id=m.conversation_id WHERE m.user_id=? AND m.conversation_id=?",uid,cid);if(m.isEmpty())throw new IllegalArgumentException("Accesso alla conversazione negato");return m;
    }
    static void requireAccepted(Connection c,String uid,String peer) throws Exception {
        if(query(c,"SELECT owner FROM relations WHERE ((owner=? AND other=?) OR (owner=? AND other=?)) AND state='accepted'",uid,peer,peer,uid).size()!=2)
            throw new IllegalArgumentException("Per scrivere in privato serve una richiesta accettata.");
    }
    static void allowCommunication(Connection c,String uid,String cid) throws Exception {
        JsonObject member=requireMember(c,uid,cid);
        if(s(member,"kind").equals("direct"))requireAccepted(c,uid,s(one(c,"SELECT user_id FROM members WHERE conversation_id=? AND user_id<>?",cid,uid),"user_id"));
    }
    public synchronized JsonObject send(String uid,String did,JsonObject p) throws Exception {
        String cid=require(p,"conversationId",64),clientId=require(p,"clientMessageId",64),kind=s(p,"kind"),target=s(p,"target");
        if(!Set.of("text","file","poll","event","reaction","edit","delete","vote","rsvp","pin","ink","ink_clear").contains(kind))throw new IllegalArgumentException("Tipo messaggio non valido");
        if(!o(p,"payload").has("ciphertext")||!o(p,"payload").has("keys"))throw new IllegalArgumentException("Contenuto cifrato mancante");
        try(Connection c=connection()) {
            JsonObject m=requireMember(c,uid,cid);allowCommunication(c,uid,cid);
            if(!one(c,"SELECT r.owner FROM relations r JOIN members other ON (r.owner=other.user_id OR r.other=other.user_id) WHERE other.conversation_id=? AND r.state='blocked' AND ((r.owner=? AND r.other=other.user_id) OR (r.other=? AND r.owner=other.user_id))",cid,uid,uid).isEmpty())throw new IllegalArgumentException("Non puoi inviare messaggi a un contatto bloccato in questa conversazione");
            if(s(m,"kind").equals("channel")&&s(m,"role").equals("member")&&!kind.equals("reaction"))throw new IllegalArgumentException("Solo gli amministratori possono pubblicare nel canale");
            JsonObject exists=one(c,"SELECT * FROM messages WHERE device=? AND client_id=?",did,clientId);
            String content=GSON.toJson(o(p,"payload"));
            if(!exists.isEmpty()){if(!s(exists,"payload").equals(content)||!s(exists,"conversation_id").equals(cid)||!s(exists,"kind").equals(kind)||!s(exists,"target").equals(target))throw new IllegalArgumentException("ID già usato per un contenuto differente");return obj("id",s(exists,"id"),"sequence",l(exists,"sequence"),"duplicate",true);}
            if(l(p,"revision")!=l(m,"revision"))throw new IllegalArgumentException("Il gruppo è cambiato. Sincronizza e riprova");
            JsonObject keys=o(o(p,"payload"),"keys");JsonArray ds=query(c,"SELECT d.id FROM devices d JOIN members m ON m.user_id=d.user_id WHERE m.conversation_id=? AND d.approved=1",cid);
            Set<String> expected=new HashSet<>();for(JsonElement e:ds)expected.add(s(e.getAsJsonObject(),"id"));
            if(!keys.keySet().equals(expected))throw new IllegalArgumentException("Elenco dispositivi cambiato. Sincronizza prima di inviare");
            long now=System.currentTimeMillis();
            if(!target.isEmpty()) {
                JsonObject orig=one(c,"SELECT * FROM messages WHERE id=? AND conversation_id=?",target,cid);if(orig.isEmpty())throw new IllegalArgumentException("Messaggio originale non trovato");
                if((kind.equals("edit")||kind.equals("delete"))&&(!s(orig,"sender").equals(uid)||now-l(orig,"created")>(kind.equals("edit")?900000:86400000)))throw new IllegalArgumentException("Non puoi modificare o eliminare questo messaggio");
            } else if(Set.of("edit","delete","reaction","vote","rsvp","pin").contains(kind))throw new IllegalArgumentException("Messaggio di riferimento mancante");
            long release=l(p,"releaseAt"),expires=l(p,"expires");if(release>now+366L*86400000)throw new IllegalArgumentException("Data troppo lontana");
            long seq=l(one(c,"SELECT COALESCE(MAX(sequence),0)+1 AS n FROM messages WHERE conversation_id=?",cid),"n");String id=id();
            c.setAutoCommit(false);try{exec(c,"INSERT INTO messages(id,client_id,conversation_id,sender,device,sequence,payload,kind,target,created,release_at,expires,revision) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",id,clientId,cid,uid,did,seq,content,kind,target,now,release,expires,l(m,"revision"));
                if(s(m,"kind").equals("direct")&&release<=now&&Set.of("text","file","poll","event").contains(kind))Streaks.record(c,cid,uid,Streaks.day(now));
                c.commit();}catch(Exception e){c.rollback();throw e;}
            return obj("id",id,"sequence",seq);
        }
    }
    public JsonObject snapshot(String uid,String did) throws Exception {
        try(Connection c=connection()) {
            long now=System.currentTimeMillis();JsonArray convs=query(c,"SELECT c.*,m.read_seq,m.delivered_seq,m.role FROM conversations c JOIN members m ON c.id=m.conversation_id WHERE m.user_id=? ORDER BY c.created",uid);
            for(JsonElement e:convs){JsonObject cv=e.getAsJsonObject();String cid=s(cv,"id");
                if(s(cv,"kind").equals("direct"))cv.add("streak",Streaks.view(c,cid,uid,Streaks.day(now)));
                cv.add("members",query(c,"SELECT u.id,u.username,u.name,u.bio,u.color,m.role,m.read_seq,m.delivered_seq FROM users u JOIN members m ON m.user_id=u.id WHERE m.conversation_id=?",cid));
                cv.add("devices",query(c,"SELECT d.id,d.user_id,d.bundle FROM devices d JOIN members m ON d.user_id=m.user_id WHERE m.conversation_id=? AND d.approved=1",cid));
                JsonObject own=one(c,"SELECT joined FROM members WHERE conversation_id=? AND user_id=?",cid,uid);
                JsonArray messages=query(c,"SELECT * FROM (SELECT * FROM messages WHERE conversation_id=? AND kind NOT IN ('ink','ink_clear') AND created>=? AND (release_at=0 OR release_at<=?) AND (release_at=0 OR revision=?) AND (expires=0 OR expires>?) ORDER BY sequence DESC LIMIT 200) recent ORDER BY sequence",cid,l(own,"joined"),now,l(cv,"revision"),now);
                for(JsonElement me:messages){JsonObject msg=me.getAsJsonObject();JsonObject pl=parse(s(msg,"payload"));JsonObject ks=o(pl,"keys");JsonObject mine=new JsonObject();if(ks.has(did))mine.add(did,ks.get(did));pl.add("keys",mine);msg.add("payload",pl);}cv.add("messages",messages);
            }
            JsonObject user=one(c,"SELECT id,username,name,bio,color,admin FROM users WHERE id=?",uid);
            return obj("portraits",query(c,"SELECT user_id,photo FROM portraits WHERE user_id=? OR user_id IN (SELECT m.user_id FROM members m JOIN members mine ON mine.conversation_id=m.conversation_id WHERE mine.user_id=?) OR user_id IN (SELECT other FROM relations WHERE owner=? AND state='accepted')",uid,uid,uid),"user",user,"conversations",convs,"settings",query(c,"SELECT scope,value,revision FROM settings WHERE user_id=?",uid),"devices",query(c,"SELECT id,name,approved,last_seen FROM devices WHERE user_id=?",uid),"statuses",query(c,"SELECT s.*,u.name,u.color,v.style,v.image FROM statuses s JOIN users u ON s.author=u.id LEFT JOIN status_styles v ON v.status_id=s.id WHERE expires>? AND (s.author=? OR EXISTS(SELECT 1 FROM relations r WHERE r.owner=? AND r.other=s.author AND r.state='accepted')) ORDER BY created DESC",now,uid,uid),"relations",query(c,"SELECT r.*,u.name,u.username FROM relations r JOIN users u ON r.other=u.id WHERE r.owner=?",uid));
        }
    }
}
