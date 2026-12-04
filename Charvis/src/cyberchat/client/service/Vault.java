package cyberchat.client.service;

import cyberchat.common.*;
import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.*;
import java.sql.*;
import java.util.*;
import static cyberchat.common.Json.*;

/** SQLite values are individually AEAD encrypted. No clear message, draft or private key on disk. */
public final class Vault implements AutoCloseable {
    public byte[] key;
    private final Connection db;
    public final Path folder;
    public Vault(Path folder,char[] password) throws Exception {
        this.folder=folder;Files.createDirectories(folder);Path salt=folder.resolve("salt.bin");if(!Files.exists(salt))Files.write(salt,Crypto.random(16));key=Crypto.derive(password,Files.readAllBytes(salt));
        db=DriverManager.getConnection("jdbc:sqlite:"+folder.resolve("cache.db"));try(Statement s=db.createStatement()){s.execute("PRAGMA busy_timeout=7000");s.execute("CREATE TABLE IF NOT EXISTS vault(id TEXT PRIMARY KEY,value TEXT NOT NULL)");}
        JsonObject check=get("check");if(check.isEmpty())put("check",obj("ok",true));
    }
    public synchronized JsonObject get(String id) throws Exception {
        try(PreparedStatement s=db.prepareStatement("SELECT value FROM vault WHERE id=?")){s.setString(1,id);try(ResultSet r=s.executeQuery()){if(!r.next())return obj();return parse(new String(Crypto.open(key,Crypto.un64(r.getString(1)),id),StandardCharsets.UTF_8));}}
    }
    public synchronized void put(String id,JsonObject value) throws Exception {
        String enc=Crypto.b64(Crypto.seal(key,GSON.toJson(value).getBytes(StandardCharsets.UTF_8),id));
        try(PreparedStatement s=db.prepareStatement("INSERT INTO vault(id,value) VALUES(?,?) ON CONFLICT(id) DO UPDATE SET value=excluded.value")){s.setString(1,id);s.setString(2,enc);s.executeUpdate();}
    }
    public synchronized void backup(Path path,char[] passphrase) throws Exception {
        JsonObject all=obj("schema",1,"created",System.currentTimeMillis());JsonObject entries=obj();try(Statement s=db.createStatement();ResultSet r=s.executeQuery("SELECT id FROM vault")){while(r.next())entries.add(r.getString(1),get(r.getString(1)));}all.add("entries",entries);
        byte[] salt=Crypto.random(16),sealed=Crypto.seal(Crypto.derive(passphrase,salt),GSON.toJson(all).getBytes(StandardCharsets.UTF_8),"CyberChatBackup/v1");JsonObject archive=obj("schema",1,"salt",Crypto.b64(salt),"data",Crypto.b64(sealed));Path temp=path.resolveSibling(path.getFileName()+".tmp");Files.writeString(temp,GSON.toJson(archive));Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);
    }
    public synchronized int restore(Path path,char[] passphrase) throws Exception {
        if(Files.size(path)>100*1024*1024)throw new IllegalArgumentException("Backup troppo grande");JsonObject a=parse(Files.readString(path));if(l(a,"schema")!=1)throw new IllegalArgumentException("Versione backup non supportata");JsonObject data=parse(new String(Crypto.open(Crypto.derive(passphrase,Crypto.un64(s(a,"salt"))),Crypto.un64(s(a,"data")),"CyberChatBackup/v1"),StandardCharsets.UTF_8));
        JsonObject entries=o(data,"entries");db.setAutoCommit(false);try{int n=0;for(String id:entries.keySet()){if(id.equals("identity")||id.equals("signal")||id.equals("check"))continue;if(get(id).isEmpty()){put(id,entries.getAsJsonObject(id));n++;}}db.commit();return n;}catch(Exception e){db.rollback();throw e;}finally{db.setAutoCommit(true);}
    }
    @Override public synchronized void close(){try{db.close();}catch(Exception ignored){}Arrays.fill(key,(byte)0);}
}
