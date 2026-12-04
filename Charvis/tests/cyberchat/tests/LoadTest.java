package cyberchat.tests;

import cyberchat.common.*;
import cyberchat.server.*;
import cyberchat.client.network.*;
import cyberchat.client.service.*;
import com.google.gson.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static cyberchat.common.Json.*;

/** Measures 20 accounts / 40 concurrent TLS sessions. This is a messaging test, not a media benchmark. */
public final class LoadTest {
    public static void main(String[] args) throws Exception {
        Setup.ensure();Properties client=Setup.load(),props=new Properties();try(InputStream in=Files.newInputStream(Path.of("config/server.properties"))){props.load(in);}Path dir=Files.createTempDirectory("cyberchat-load-");props.setProperty("database.url","jdbc:sqlite:"+dir.resolve("server.db"));props.setProperty("port","18443");props.setProperty("files.port","18444");long started=System.nanoTime();List<ConnectionManager> connections=new ArrayList<>();List<Vault> vaults=new ArrayList<>();List<String> uids=new ArrayList<>();
        try(ServerMain server=new ServerMain(props)){
            server.start();
            for(int i=0;i<20;i++){
                String user="load_"+i;ConnectionManager first=connect(client);connections.add(first);first.call("REGISTER",obj("username",user,"name","Load "+i,"password",cyberchat.tests.TestSecrets.PRIMARY));
                for(int device=0;device<2;device++){
                    ConnectionManager connection=device==0?first:connect(client);if(device>0)connections.add(connection);
                    Vault vault=new Vault(dir.resolve(user+"-"+device),cyberchat.tests.TestSecrets.PRIMARY.toCharArray());vaults.add(vault);CryptoService crypto=new CryptoService(vault);
                    JsonObject login=obj("username",user,"password",cyberchat.tests.TestSecrets.PRIMARY,"deviceId",crypto.deviceId,"deviceName","Load "+device,"bundle",crypto.bundle());
                    if(device>0){try{connection.call("LOGIN",login);throw new AssertionError("Secondo dispositivo approvato senza consenso");}catch(IOException expected){if(!expected.getMessage().contains("Approva"))throw expected;}first.call("DEVICE_APPROVE",obj("id",crypto.deviceId));}
                    JsonObject response=connection.call("LOGIN",login);if(device==0)uids.add(s(response,"userId"));
                }
            }
            long setup=System.nanoTime();ExecutorService parallel=Executors.newVirtualThreadPerTaskExecutor();long[] latencies=new long[40];List<Future<?>> futures=new ArrayList<>();for(int i=0;i<40;i++){final int index=i;futures.add(parallel.submit(()->{try{long t=System.nanoTime();connections.get(index).call("PING",obj());connections.get(index).call("SYNC",obj());latencies[index]=(System.nanoTime()-t)/1000000;}catch(Exception e){throw new RuntimeException(e);}}));}for(Future<?> f:futures)f.get();parallel.shutdown();Arrays.sort(latencies);System.out.println("PASS 20 account / 40 sessioni TLS concorrenti, due dispositivi approvati ciascuno");System.out.println("PASS approvazione obbligatoria per tutti i secondi dispositivi");System.out.println("SYNC+PING round trip ms: p50="+latencies[20]+" p95="+latencies[38]+" max="+latencies[39]);System.out.println("Setup ms="+(setup-started)/1000000+" heapMiB="+(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576+" CPU="+Runtime.getRuntime().availableProcessors());
        }finally{connections.forEach(ConnectionManager::close);vaults.forEach(Vault::close);}
    }
    private static ConnectionManager connect(Properties p) throws Exception {ConnectionManager c=new ConnectionManager();c.connect("localhost",18443,Path.of(p.getProperty("tls.truststore")),p.getProperty("tls.password"));return c;}
}
