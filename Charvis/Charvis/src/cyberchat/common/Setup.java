package cyberchat.common;

import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Generates a unique lab certificate and random store password on first use; never trusts all hosts. */
public final class Setup {
    private Setup(){}
    public static Properties load() throws Exception {Properties p=new Properties();try(InputStream in=Files.newInputStream(Path.of("config/client.properties"))){p.load(in);}return p;}
    public static synchronized void ensure() throws Exception {
        Path folder=Path.of("config");Files.createDirectories(folder);
        try(var channel=java.nio.channels.FileChannel.open(folder.resolve("setup.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);var lock=channel.lock()){ensureLocked();}
    }
    private static void ensureLocked() throws Exception {
        Path serverFile=Path.of("config/server.properties");
        if(Files.exists(Path.of("config/client.properties"))&&Files.exists(serverFile)){
            Properties props=new Properties();try(var in=Files.newInputStream(serverFile)){props.load(in);}
            if(!props.containsKey("room.scope")&&props.getProperty("bind","").equals("127.0.0.1")&&Files.readAllLines(serverFile).stream().limit(1).anyMatch(line->line.contains("configurazione locale generata"))){
                props.setProperty("bind","0.0.0.0");props.setProperty("room.scope","dual");Path tmp=Files.createTempFile(serverFile.getParent(),"room-",".tmp");
                try{store(props,tmp.toString());try{Files.move(tmp,serverFile,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException unsupported){Files.move(tmp,serverFile,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}
            }return;
        }
        Files.createDirectories(Path.of("config"));Files.createDirectories(Path.of("data"));String password=Crypto.b64(Crypto.random(24));
        String tool=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"keytool.exe":"keytool").toString();
        if(Files.exists(Path.of("config/server.p12"))||Files.exists(Path.of("config/trust.p12")))throw new IOException("Configurazione incompleta. Ripristina i file .properties o scegli una nuova cartella di installazione");
        run(tool,"-genkeypair","-alias","cyberchat","-keyalg","RSA","-keysize","3072","-storetype","PKCS12","-keystore","config/server.p12","-storepass",password,"-keypass",password,"-dname","CN=localhost, O=Charvis Lab","-validity","365","-ext","SAN=dns:localhost,ip:127.0.0.1"+(Room.lanHost().equals("localhost")?"":",ip:"+Room.lanHost()),"-noprompt");
        run(tool,"-exportcert","-alias","cyberchat","-keystore","config/server.p12","-storepass",password,"-rfc","-file","config/server.crt");
        run(tool,"-importcert","-alias","cyberchat","-keystore","config/trust.p12","-storetype","PKCS12","-storepass",password,"-file","config/server.crt","-noprompt");
        Properties server=new Properties();server.setProperty("port","7443");server.setProperty("files.port","7444");server.setProperty("bind","0.0.0.0");server.setProperty("room.scope","dual");server.setProperty("tls.keystore","config/server.p12");server.setProperty("tls.password",password);server.setProperty("database.url","jdbc:sqlite:data/server.db");server.setProperty("sessions.max","40");store(server,"config/server.properties");
        Properties client=new Properties();client.setProperty("host","localhost");client.setProperty("port","7443");client.setProperty("tls.truststore","config/trust.p12");client.setProperty("tls.password",password);client.setProperty("media.stun","");client.setProperty("media.turn","");store(client,"config/client.properties");
        for(String f:new String[]{"config/server.properties","config/client.properties","config/server.p12","config/trust.p12"})try{Files.setPosixFilePermissions(Path.of(f),java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));}catch(UnsupportedOperationException ignored){}
    }
    private static void store(Properties p,String file) throws IOException {try(OutputStream out=Files.newOutputStream(Path.of(file))){p.store(out,"Charvis - configurazione locale generata al primo avvio");}}
    private static void run(String... args) throws Exception {Process p=new ProcessBuilder(args).redirectErrorStream(true).start();p.getInputStream().transferTo(OutputStream.nullOutputStream());if(p.waitFor()!=0)throw new IOException("Impossibile generare il certificato di laboratorio");}
    public static void main(String[] args) throws Exception {ensure();System.out.println("Configurazione pronta. Certificato attendibile per localhost e 127.0.0.1.");}
}
