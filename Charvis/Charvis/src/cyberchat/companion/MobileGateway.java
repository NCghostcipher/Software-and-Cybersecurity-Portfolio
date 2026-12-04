package cyberchat.companion;
import com.google.gson.*;
import com.sun.net.httpserver.*;
import cyberchat.client.controller.ChatController;
import cyberchat.client.service.*;
import cyberchat.client.media.Sounds;
import javax.net.ssl.SSLContext;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static cyberchat.common.Json.*;
public final class MobileGateway implements AutoCloseable {
    private static final int MAX_JSON=110000;
    private static final long LIFE=8*60*60*1000L;
    private static final SecureRandom RND=new SecureRandom();
    private final ChatController app;
    private final CompanionApi api;
    private final BrowserCalls calls;
    private final HttpsServer http;
    private final WebEvents events;
    private final ExecutorService workers=Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService cleaner=Executors.newSingleThreadScheduledExecutor();
    private final Map<String, WebEvents.Inbox> sessions=new ConcurrentHashMap<>();
    private final Map<String, Ticket> tickets=new ConcurrentHashMap<>();
    private final Semaphore requests=new Semaphore(20), transfers=new Semaphore(3);
    private final Set<String> origins;
    private final Map<String,Long> codes=new LinkedHashMap<>();
    private final java.util.function.Consumer<JsonObject> typingListener=e->{String type=s(e,"type");if(type.equals("typing_start")||type.equals("typing_stop"))sessions.values().forEach(box->box.add(type,e));};
    private final String cookie;
    private record Ticket(WebEvents.Inbox box, String origin, long expires) {
    }
    private record Media(String id, String mime, byte[] bytes) {
    }
    private volatile Media cached;
    public MobileGateway(ChatController app, Properties config, SSLContext tls, String address, BooleanSupplier busy) throws Exception {
        this.app=app;
        this.api=new CompanionApi(app, config);
        this.calls=new BrowserCalls(app, busy);
        String bind=config.getProperty("companion.bind", "0.0.0.0");
        int preferred=Integer.parseInt(config.getProperty("companion.port", "8443"));
        InetAddress iface=InetAddress.getByName(bind);
        HttpsServer server;
        try{
            server=HttpsServer.create(new InetSocketAddress(iface, preferred), 24);
        } catch (BindException used) {
            server=HttpsServer.create(new InetSocketAddress(iface, 0), 24);
        }
        http=server;
        cookie="__Host-Charvis"+port();
        origins=new HashSet<>();
        for (String host:List.of("localhost", "127.0.0.1", address))origins.add("https://"+host+":"+port());
        http.setHttpsConfigurator(new HttpsConfigurator(tls));
        http.createContext("/", this::request);
        http.setExecutor(workers);
        events=new WebEvents(tls, iface, Integer.parseInt(config.getProperty("companion.events.port", "0")), (token, origin)->{
            Ticket t=tickets.remove(token);
            return t!=null&&t.expires>System.currentTimeMillis()&&t.origin.equals(origin)&&!t.box.closed?t.box:null;
        });
        events.typing=(box,e)->{if(box.closed||!sessions.containsValue(box))return;
            String cid=s(e,"conversationId");if(!app.conversation(cid).isEmpty()&&b(app.theme(cid),"typing"))app.typing(cid,s(e,"type").equals("typing_start"));};
        app.liveListeners.add(typingListener);
        app.socialEvent=()->broadcast("social");
        app.mobileChatEvent=()->broadcast("chat");
        app.mobileSignal=calls::inbound;
        app.mobileBusy=calls::busy;
        http.start();
        cleaner.scheduleAtFixedRate(()->{
            long now=System.currentTimeMillis();
            sessions.forEach((k, v)->{
                if (v.touched+LIFE<now||!app.network.isOpen())drop(k);
            });
            tickets.values().removeIf(t->t.expires<now);
        }, 15, 15, TimeUnit.SECONDS);
    }
    public int port() {
        return http.getAddress().getPort();
    }
    public int eventPort() {
        return events.port();
    }
    public synchronized String newCode() {
        long now=System.currentTimeMillis();codes.values().removeIf(expiry->expiry<now);
        if(codes.size()>=12)codes.remove(codes.keySet().iterator().next());String code=random(12);codes.put(code,now+180000);return code;
    }
    private static String random(int n) {
        byte[] buf=new byte[n];
        RND.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }
    private synchronized boolean redeem(String code) {
        Long expiry=codes.remove(code);return expiry!=null&&expiry>=System.currentTimeMillis();
    }
    private void broadcast(String type) {
        sessions.values().forEach(box->box.add(type, obj()));
    }
    private void drop(String key) {
        var box=sessions.remove(key);
        if (box!=null) {
            box.end();
            calls.release(box);
        }
    }
    private String getSession(HttpExchange x) {
        for (String h:x.getRequestHeaders().getOrDefault("Cookie", List.of()))for (String val:h.split(";"))if (val.strip().startsWith(cookie+"="))return val.strip().substring(cookie.length()+1);
        return "";
    }
    private void request(HttpExchange x) throws IOException {
        if (!requests.tryAcquire()) {
            x.sendResponseHeaders(503, -1);
            x.close();
            return;
        }
        try (x) {
            try{
                var h=x.getResponseHeaders();
                h.set("X-Content-Type-Options", "nosniff");
                h.set("Cache-Control", "no-store");
                h.set("Referrer-Policy", "no-referrer");
                h.set("X-Frame-Options", "DENY");
                h.set("Content-Security-Policy", "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; media-src 'self' blob: data:; connect-src 'self' wss:; object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
                String origin="https://"+x.getRequestHeaders().getFirst("Host"), reported=x.getRequestHeaders().getFirst("Origin");
                if (!origins.contains(origin)||reported!=null&&!origin.equals(reported)) {
                    error(x, 403, "Origine non autorizzata");
                    return;
                }
                String path=x.getRequestURI().getPath(), method=x.getRequestMethod();
                boolean post=method.equals("POST");boolean handset=!x.getRemoteAddress().getAddress().isLoopbackAddress();
                if (!post&&!method.equals("GET")) {
                    error(x, 405, "Metodo non supportato");
                    return;
                }
                if (post&&!"1".equals(x.getRequestHeaders().getFirst("X-Charvis"))) {
                    error(x, 403, "Richiesta non valida");
                    return;
                }
                if (!post&&staticFile(x, path))return;
                if (!app.network.isOpen()) {
                    error(x, 503, "Il profilo sul PC è disconnesso");
                    return;
                }
                if (path.equals("/pair")&&post) {
                    String code=s(body(x), "code").strip();
                    if (!redeem(code)) {
                        error(x, 403, "Codice errato, scaduto o già usato. Generane uno sul PC.");
                        return;
                    }
                    if (sessions.size()>=8) {
                        var oldest=sessions.entrySet().stream().min(Comparator.comparingLong(e->e.getValue().touched)).orElse(null);
                        if (oldest!=null)drop(oldest.getKey());
                    }
                    String id=random(32);
                    sessions.put(id, new WebEvents.Inbox());
                    h.add("Set-Cookie", cookie+"="+id+"; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=28800");
                    json(x, 200, obj());
                    return;
                }
                String token=getSession(x);
                var session=sessions.get(token);
                if (session==null||session.closed) {
                    error(x, 401, "Collega il dispositivo dal profilo sul PC");
                    return;
                }session.touched=System.currentTimeMillis();
                if (path.equals("/api")&&post) {
                    JsonObject p=body(x), data=o(p, "data");
                    String op=s(p, "op");
                    if(handset&&(!Set.of("phone_state","phone_direct","thread","say","typing","events","socket","logout","callClaim","callRelease","signal").contains(op)||op.equals("say")&&!s(data,"kind").equals("text"))){error(x,403,"Operazione disponibile sul computer");return;}
                    JsonObject result=switch (op) {
                        case "events" -> session.since(l(data, "since"));
                        case "socket" -> {
                            String ticket=random(24);
                            tickets.put(ticket, new Ticket(session, origin, System.currentTimeMillis()+20000));
                            yield obj("port", events.port(), "ticket", ticket);
                        }
                        case "logout" -> {
                            drop(token);
                            h.set("Set-Cookie", cookie+"=; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=0");
                            yield obj();
                        }
                        case "callClaim" -> calls.claim(session);
                        case "callRelease" -> {
                            calls.release(session);
                            yield obj();
                        }
                        case "signal" -> serialized(()->calls.signal(session, data));
                        case "social" -> api.execute(op, data);
                        default -> serialized(()->api.execute(op, data));
                    };
                    json(x, 200, result);
                    return;
                }
                if (path.matches("/media/[0-9a-f-]{36}")||path.matches("/file/[0-9a-f-]{36}/[0-9a-f-]{36}")||path.matches("/attach/[0-9a-f-]{36}")) {
                    if(handset&&(post||!path.startsWith("/file/"))){error(x,403,"Operazione disponibile sul computer");return;}
                    if (!transfers.tryAcquire()) {
                        error(x, 429, "Attendi il trasferimento in corso");
                        return;
                    }
                    try{
                        binary(x, path, post);
                    } finally{
                        transfers.release();
                    }return;
                }
                error(x, 404, "Risorsa non disponibile");
            } catch (Exception ex) {
                Throwable cause=ex;
                while (cause instanceof ExecutionException&&cause.getCause()!=null)cause=cause.getCause();
                error(x, 400, cause.getMessage()==null?"Operazione non riuscita":cause.getMessage());
            }
        } finally{
            requests.release();
        }
    }
    private JsonObject serialized(Callable<JsonObject> job) throws Exception {
        return app.tasks.submit(job).get(80, TimeUnit.SECONDS);
    }
    private void binary(HttpExchange x, String path, boolean post) throws Exception {
        String[] parts=path.split("/");
        String id=parts[2];
        if (path.startsWith("/attach/")&&post) {
            String encoded=Optional.ofNullable(x.getRequestHeaders().getFirst("X-Name")).orElse("file");
            String name=URLDecoder.decode(encoded, StandardCharsets.UTF_8);
            if (name.isBlank()||name.length()>180)throw new IllegalArgumentException("Nome allegato non valido");
            String nonce=x.getRequestHeaders().getFirst("X-Nonce");
            if (nonce==null||nonce.isBlank())throw new IllegalArgumentException("Invio non valido");
            byte[] input=limited(x, 50*1024*1024);
            String mime=x.getRequestHeaders().getFirst("Content-Type");
            JsonObject sent=serialized(()->{
                var ack=api.sharing.sendOnce(id, "file", nonce, ()->new FileTransferService(app).uploadBytes(id, name, mime, input, n->{
                }));
                app.syncBlocking();
                return ack;
            });
            json(x, 200, sent);
            return;
        }
        if (path.startsWith("/file/")&&!post) {
            var m=api.sharing.find(id, parts[3]);
            JsonObject c=o(m, "content");
            if (!s(m, "kind").equals("file")||b(c, "deleted")||b(c, "unavailable"))throw new IllegalArgumentException("Allegato non disponibile");
            String mime=s(c, "mime");
            if (!Set.of("image/jpeg", "image/png", "image/gif", "audio/wav", "audio/x-wav", "audio/webm", "audio/ogg", "audio/mp4", "audio/mpeg", "video/mp4", "video/webm").contains(mime))mime="application/octet-stream";
            if (mime.equals("application/octet-stream"))x.getResponseHeaders().set("Content-Disposition", "attachment; filename*=UTF-8''"+URLEncoder.encode(s(c, "name"), StandardCharsets.UTF_8).replace("+", "%20"));
            range(x, mime, new FileTransferService(app).read(id, c, n->{
            }));
            return;
        }
        if (!path.startsWith("/media/")) {
            error(x, 405, "Metodo non supportato");
            return;
        }
        if (post) {
            api.media.transfer(id, limited(x, SocialFiles.LIMIT));
            json(x, 200, obj());
            return;
        }
        JsonObject meta=api.execute("social", obj("op", "POST", "post", id));
        Media data=cached;
        if (data==null||!data.id.equals(id)) {
            data=new Media(id, s(meta, "mime"), api.media.transfer(id, null));
            cached=data;
        }
        range(x, data.mime, data.bytes);
    }
    static void range(HttpExchange x, String mime, byte[] bytes) throws IOException {
        int total=bytes.length, first=0, last=total-1;
        String r=x.getRequestHeaders().getFirst("Range");
        if (r!=null) {
            try{
                if (!r.matches("bytes=[0-9]*-[0-9]*"))throw new NumberFormatException();
                String[] n=r.substring(6).split("-", -1);
                if (n[0].isEmpty()) {
                    int len=Integer.parseInt(n[1]);
                    first=Math.max(0, total-len);
                } else{
                    first=Integer.parseInt(n[0]);
                    if (!n[1].isEmpty())last=Math.min(last, Integer.parseInt(n[1]));
                }
                if (first<0||first>last)throw new NumberFormatException();
            } catch (NumberFormatException e) {
                x.getResponseHeaders().set("Content-Range", "bytes */"+total);
                x.sendResponseHeaders(416, -1);
                return;
            }x.getResponseHeaders().set("Content-Range", "bytes "+first+"-"+last+"/"+total);
        }
        x.getResponseHeaders().set("Content-Type", mime);
        x.getResponseHeaders().set("Accept-Ranges", "bytes");
        x.sendResponseHeaders(r==null?200:206, last-first+1);
        x.getResponseBody().write(bytes, first, last-first+1);
    }
    private static boolean staticFile(HttpExchange x, String path) throws Exception {
        if (path.matches("/sound/(chime|orbit|echo)[.]wav")) {
            range(x, "audio/wav", Sounds.wav(path.substring(7, path.length()-4)));
            return true;
        }
        if(path.equals("/")||path.equals("/index.html"))path="/phone.html";
        if(path.equals("/desktop")||path.equals("/desktop.html")){
            if(!x.getRemoteAddress().getAddress().isLoopbackAddress()){error(x,404,"Pagina non disponibile");return true;}path="/desktop.html";
        }
        if (!Set.of("/phone.html","/phone.css","/phone.js","/desktop.html", "/ui.css", "/app.js", "/views.js", "/calls.js", "/core.js", "/logo.png", "/links.png", "/manifest.webmanifest").contains(path))return false;
        try (var in=MobileGateway.class.getResourceAsStream("/web"+path)) {
            if (in==null)return false;
            String mime=path.endsWith(".html")?"text/html; charset=utf-8":path.endsWith(".css")?"text/css":path.endsWith(".js")?"text/javascript; charset=utf-8":path.endsWith(".png")?"image/png":"application/manifest+json";
            send(x, 200, mime, in.readAllBytes());
        }return true;
    }
    private static byte[] limited(HttpExchange x, int limit) throws IOException {
        String n=x.getRequestHeaders().getFirst("Content-Length");
        if (n!=null&&Long.parseLong(n)>limit)throw new IllegalArgumentException("File troppo grande");
        byte[] result=x.getRequestBody().readNBytes(limit+1);
        if (result.length>limit)throw new IllegalArgumentException("File troppo grande");
        return result;
    }
    private static JsonObject body(HttpExchange x)throws IOException{
        return parse(new String(limited(x, MAX_JSON), StandardCharsets.UTF_8));
    }
    private static void error(HttpExchange x, int status, String msg)throws IOException{
        json(x, status, obj("error", msg));
    }
    private static void json(HttpExchange x, int code, JsonObject obj)throws IOException{
        send(x, code, "application/json; charset=utf-8", GSON.toJson(obj).getBytes(StandardCharsets.UTF_8));
    }
    private static void send(HttpExchange x, int code, String mime, byte[] bytes)throws IOException{
        x.getResponseHeaders().set("Content-Type", mime);
        x.sendResponseHeaders(code, bytes.length);
        x.getResponseBody().write(bytes);
    }
    public void close() {
        app.mobileSignal=e->false;
        app.mobileBusy=()->false;
        app.liveListeners.remove(typingListener);
        app.socialEvent=()->{
        };
        app.mobileChatEvent=()->{
        };
        sessions.keySet().forEach(this::drop);
        events.close();
        http.stop(0);
        cleaner.shutdownNow();
        workers.shutdownNow();
        cached=null;
    }
}
