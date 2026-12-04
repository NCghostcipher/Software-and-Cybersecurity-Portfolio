package cyberchat.client.network;

import com.google.gson.*;
import cyberchat.common.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javax.net.ssl.*;
import static cyberchat.common.Json.*;

/** Exactly one reader and one bounded writer; request futures never run Swing work. */
public final class ConnectionManager implements AutoCloseable {
    private SSLSocket socket;
    public SSLContext tls;
    public String host;public int port;
    private final Map<String,CompletableFuture<JsonObject>> pending=new ConcurrentHashMap<>();
    private volatile BlockingQueue<JsonObject> queue=new ArrayBlockingQueue<>(128);
    private volatile long generation;
    private final Map<String,StringBuilder> parts=new ConcurrentHashMap<>();
    private final ExecutorService io=Executors.newVirtualThreadPerTaskExecutor();
    private volatile boolean open;
    public Consumer<JsonObject> events=x->{};
    public Consumer<String> status=x->{};
    private String roomPin="", fingerprint="";
    public void configure(Properties c){roomPin=c.getProperty("room.pin","");fingerprint=c.getProperty("room.fingerprint","");}
    public void connect(String host,int port,Path trust,String password) throws Exception {
        closeSocket();this.host=host;this.port=port;tls=fingerprint.isEmpty()?Tls.context(trust,password,false):Room.pinned(fingerprint);socket=Tls.connect(tls,host,port);socket.setSoTimeout(75000);LiveWire wire;
        try{wire=LiveWire.client(socket,host,roomPin.isEmpty()?"/local":"/room/"+roomPin);}catch(Exception e){socket.close();throw e;}
        open=true;
        long current=++generation;BlockingQueue<JsonObject> sendQueue=new ArrayBlockingQueue<>(128);queue=sendQueue;
        
        io.submit(()->{try{while(open&&current==generation){JsonObject o=wire.read();String rid=s(o,"requestId");if(s(o,"type").equals("RESPONSE_PART")){if(!pending.containsKey(rid))continue;StringBuilder text=parts.computeIfAbsent(rid,k->new StringBuilder());text.append(s(o,"data"));if(text.length()>4*1024*1024)throw new IOException("Sincronizzazione oltre limite");if(b(o,"last")){parts.remove(rid);CompletableFuture<JsonObject> done=pending.remove(rid);if(done!=null)done.complete(parse(text.toString()));}continue;}CompletableFuture<JsonObject> f=pending.remove(rid);if(f!=null){if(b(o,"ok"))f.complete(o(o,"payload"));else f.completeExceptionally(new IOException(s(o,"error")));}else events.accept(o);}}catch(Exception e){if(current==generation){lost("Connessione interrotta. Le bozze sono al sicuro");}}});
        io.submit(()->{try{while(open&&current==generation){JsonObject next=sendQueue.poll(1,TimeUnit.SECONDS);if(next!=null&&current==generation)wire.write(next);}}catch(Exception e){if(current==generation)lost("Invio interrotto. Riconnetti per riprovare");}});
        status.accept("Connesso con TLS 1.3");
    }
    public boolean isOpen(){return open;}
    public CompletableFuture<JsonObject> request(String type,JsonObject payload) {
        if(!open)return CompletableFuture.failedFuture(new IOException("Sei offline. Riconnetti per continuare"));
        String id=id();CompletableFuture<JsonObject> f=new CompletableFuture<>();pending.put(id,f);
        if(!queue.offer(obj("type",type,"requestId",id,"payload",payload))){pending.remove(id);f.completeExceptionally(new IOException("Coda piena. Attendi e riprova"));}
        f.orTimeout(20,TimeUnit.SECONDS).whenComplete((v,e)->{pending.remove(id);parts.remove(id);});return f;
    }
    public JsonObject call(String type,JsonObject p) throws Exception {try{return request(type,p).get(22,TimeUnit.SECONDS);}catch(ExecutionException e){throw new IOException(e.getCause().getMessage(),e.getCause());}}
    private void lost(String message){if(!open)return;closeSocket();status.accept(message);}
    private synchronized void closeSocket(){open=false;generation++;try{if(socket!=null)socket.close();}catch(Exception ignored){}queue.clear();pending.values().forEach(f->f.completeExceptionally(new IOException("Connessione chiusa")));pending.clear();parts.clear();}
    public void disconnect(){closeSocket();}
    @Override public void close(){closeSocket();io.shutdownNow();}
}
