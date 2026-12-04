package cyberchat.companion;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import cyberchat.client.controller.ChatController;
import cyberchat.client.service.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static cyberchat.common.Json.*;

/** Private on-demand desktop player. The browser receives ranges directly from local memory. */
public final class ReelPlayer implements AutoCloseable {
    private final ChatController app;
    private final SocialFiles media;
    private final HttpServer server;
    private final ExecutorService workers=Executors.newVirtualThreadPerTaskExecutor();
    private final Semaphore slots=new Semaphore(12);
    private final String prefix="/"+id()+"/", origin;
    private String cachedId="";private byte[] cached;
    public ReelPlayer(ChatController app)throws IOException{
        this.app=app;media=new SocialFiles(app);server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),10);
        origin="http://127.0.0.1:"+server.getAddress().getPort();server.createContext("/",this::request);server.setExecutor(workers);server.start();
    }
    public URI url(String route){return URI.create(origin+prefix+(route.startsWith("post/")?"#"+UUID.fromString(route.substring(5)):""));}
    private void request(HttpExchange x)throws IOException{
        try(x){if(!slots.tryAcquire()){x.sendResponseHeaders(429,-1);return;}
            try{String path=x.getRequestURI().getPath(),host=x.getRequestHeaders().getFirst("Host"),from=x.getRequestHeaders().getFirst("Origin");
                if(!origin.equals("http://"+host)||from!=null&&!from.equals(origin)||!path.startsWith(prefix)||!app.network.isOpen()){x.sendResponseHeaders(403,-1);return;}
                path=path.substring(prefix.length());var h=x.getResponseHeaders();h.set("Cache-Control","no-store");h.set("Referrer-Policy","no-referrer");h.set("X-Content-Type-Options","nosniff");
                h.set("Content-Security-Policy","default-src 'self'; media-src 'self' blob:; img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
                if(x.getRequestMethod().equals("GET")){
                    if(path.matches("movie/[0-9a-f-]{36}")){String post=path.substring(6);app.network.call("SOCIAL",obj("op","POST","post",post));byte[] data;
                        synchronized(this){if(!post.equals(cachedId)){cached=media.transfer(post,null);cachedId=post;}data=cached;}
                        MobileGateway.range(x,"video/mp4",data);return;}
                    String resource=switch(path){case ""->"reels.html";case "reels.js","reels.css"->path;default->"";};
                    if(resource.isBlank()){x.sendResponseHeaders(404,-1);return;}try(var in=ReelPlayer.class.getResourceAsStream("/web/"+resource)){if(in==null){x.sendResponseHeaders(404,-1);return;}send(x,200,resource.endsWith(".js")?"text/javascript":resource.endsWith(".css")?"text/css":"text/html",in.readAllBytes());}return;
                }
                if(!path.equals("api")||!x.getRequestMethod().equals("POST")||!"1".equals(x.getRequestHeaders().getFirst("X-Charvis"))){x.sendResponseHeaders(405,-1);return;}
                byte[] input=x.getRequestBody().readNBytes(16001);if(input.length>16000){x.sendResponseHeaders(413,-1);return;}
                var q=parse(new String(input,StandardCharsets.UTF_8));String op=s(q,"op");JsonObject result;
                if(op.equals("CHATS")){var options=new JsonArray();for(var value:a(app.snapshot,"conversations")){var cv=value.getAsJsonObject();
                    if(s(cv,"kind").equals("direct")&&a(cv,"members").asList().stream().noneMatch(m->app.relation(s(m.getAsJsonObject(),"id")).equals("accepted")))continue;
                    if(s(cv,"kind").equals("channel")&&s(cv,"role").equals("member"))continue;options.add(obj("id",s(cv,"id"),"name",app.conversationName(cv)));}result=obj("items",options);}
                else if(op.equals("SHARE")){var post=app.network.call("SOCIAL",obj("op","POST","post",require(q,"post",64)));String dest=require(q,"chat",64),key=require(q,"nonce",64);
                    result=app.tasks.submit(()->new Sharing(app).sendOnce(dest,"text",key,()->obj("text","Pubblicazione di "+s(post,"name")+" · "+s(post,"caption"),"postId",s(post,"id")))).get(35,TimeUnit.SECONDS);}
                else{if(!Set.of("FEED","POST","LIKE","COMMENT","COMMENTS").contains(op))throw new IllegalArgumentException("Operazione non disponibile");if(op.equals("FEED"))q.addProperty("kind","reel");result=app.network.call("SOCIAL",q);}
                send(x,200,"application/json",GSON.toJson(result).getBytes(StandardCharsets.UTF_8));
            }catch(Exception ex){send(x,400,"application/json",GSON.toJson(obj("error",Objects.toString(ex.getMessage(),"Operazione non disponibile"))).getBytes(StandardCharsets.UTF_8));}
            finally{slots.release();}
        }
    }
    private static void send(HttpExchange x,int status,String mime,byte[] bytes)throws IOException{x.getResponseHeaders().set("Content-Type",mime+"; charset=utf-8");x.sendResponseHeaders(status,bytes.length);x.getResponseBody().write(bytes);}
    public synchronized void close(){server.stop(0);workers.shutdownNow();cached=null;cachedId="";}
}
