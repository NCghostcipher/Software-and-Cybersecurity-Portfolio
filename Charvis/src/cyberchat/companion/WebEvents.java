package cyberchat.companion;
import com.google.gson.*;
import javax.net.ssl.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiFunction;
import static cyberchat.common.Json.*;
/** Outbound event notifications over RFC 6455. Mutations use same-origin HTTPS with a session. */
final class WebEvents implements AutoCloseable {
    static final class Inbox {
        private final ArrayDeque<JsonObject> queue=new ArrayDeque<>();
        private long sequence;
        volatile boolean closed;
        volatile long touched=System.currentTimeMillis();
        synchronized void add(String type, JsonObject data) {
            if (closed)return;
            queue.add(obj("seq", ++sequence, "type", type, "data", data));
            while (queue.size()>200)queue.remove();
            notifyAll();
        }
        synchronized JsonObject since(long seq) {
            var items=new JsonArray();
            for (var v:queue)if (l(v, "seq")>seq)items.add(v);
            return obj("events", items, "seq", sequence, "reset", !queue.isEmpty()&&seq<l(queue.peek(), "seq")-1);
        }
        synchronized long waitAfter(long seq) throws InterruptedException {
            if (seq==sequence&&!closed)wait(15000);
            return sequence;
        }
        synchronized void end() {
            closed=true;
            notifyAll();
        }
    }
    volatile java.util.function.BiConsumer<Inbox,JsonObject> typing=(box,event)->{};
    private final SSLServerSocket listener;
    private final Set<Socket> connections=ConcurrentHashMap.newKeySet();
    private final Semaphore slots=new Semaphore(12);
    private final BiFunction<String, String, Inbox> claim;
    WebEvents(SSLContext tls, InetAddress bind, int preferred, BiFunction<String, String, Inbox> claim) throws IOException {
        this.claim=claim;
        SSLServerSocket initial;
        try{
            initial=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket(preferred, 12, bind);
        } catch (BindException e) {
            initial=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket(0, 12, bind);
        }listener=initial;
        Thread.startVirtualThread(()->{
            while (!listener.isClosed())try{
                Socket socket=listener.accept();
                if (!slots.tryAcquire()) {
                    socket.close();
                    continue;
                }connections.add(socket);
                Thread.startVirtualThread(()->{
                    try (socket) {
                        serve(socket);
                    } catch (Exception ignored) {
                    } finally{
                        connections.remove(socket);
                        slots.release();
                    }
                });
            } catch (IOException ignored) {
            }
        });
    }
    int port() {
        return listener.getLocalPort();
    }
    private void serve(Socket s) throws Exception {
        s.setSoTimeout(6000);
        var in=new DataInputStream(new BufferedInputStream(s.getInputStream()));
        var out=new DataOutputStream(s.getOutputStream());
        String request=line(in);
        if (!request.matches("GET /events/[A-Za-z0-9_-]{32} HTTP/1.1"))return;
        Map<String, String> headers=new HashMap<>();
        for (int count=0;count<32;count++) {
            String h=line(in);
            if (h.isEmpty())break;
            int sep=h.indexOf(':');
            if (sep<1||count==31)return;
            headers.put(h.substring(0, sep).toLowerCase(Locale.ROOT), h.substring(sep+1).strip());
        }
        String key=headers.getOrDefault("sec-websocket-key", "");
        if (!"websocket".equalsIgnoreCase(headers.get("upgrade"))||!"13".equals(headers.get("sec-websocket-version"))||Base64.getDecoder().decode(key).length!=16)return;
        Inbox box=claim.apply(request.substring(12, 44), headers.get("origin"));
        if (box==null)return;
        String accept=Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
        out.writeBytes("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "+accept+"\r\n\r\n");
        out.flush();
        s.setSoTimeout(45000);
        Thread reader=Thread.startVirtualThread(()->{
            try{
                while (!box.closed) {
                    int first=in.readUnsignedByte(), second=in.readUnsignedByte(), op=first&15, len=second&127;
                    if ((first&0xf0)!=0x80||(second&128)==0||len>125||!(op==1||op==8||op==9||op==10))break;
                    byte[] mask=new byte[4], body=new byte[len];
                    in.readFully(mask);
                    in.readFully(body);
                    for (int i=0;i<len;i++)body[i]^=mask[i%4];
                    if(op==1){var event=parse(new String(body,StandardCharsets.UTF_8));String t=s(event,"type");
                        if(!t.equals("typing_start")&&!t.equals("typing_stop"))break;typing.accept(box,event);}
                    if (op==8)break;
                    if (op==9)frame(out, 10, body);
                }
            } catch (Exception ignored) {
            } finally{
                try{
                    s.close();
                } catch (IOException ignored) {
                }
            }
        });
        try{
            long last=-1;
            while (!box.closed&&!s.isClosed()) {
                long seq=box.waitAfter(last);
                if (box.closed)break;
                if (seq!=last)frame(out, 1, Long.toString(seq).getBytes(StandardCharsets.US_ASCII));
                else frame(out, 9, new byte[0]);
                last=seq;
            }
        }
        finally{
            reader.interrupt();
        }
    }
    private static String line(DataInputStream in) throws IOException {
        StringBuilder s=new StringBuilder();
        while (s.length()<2000) {
            int c=in.readUnsignedByte();
            if (c==10)return s.toString();
            if (c!=13)s.append((char)c);
        }throw new IOException("Intestazione troppo lunga");
    }
    private static void frame(DataOutputStream out, int opcode, byte[] body) throws IOException {
        synchronized(out) {
            out.writeByte(128|opcode);
            out.writeByte(body.length);
            out.write(body);
            out.flush();
        }
    }
    public void close() {
        try{
            listener.close();
        } catch (IOException ignored) {
        }for (Socket s:connections)try{
            s.close();
        } catch (IOException ignored) {
        }
    }
}
