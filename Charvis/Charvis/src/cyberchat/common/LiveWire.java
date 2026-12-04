package cyberchat.common;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.security.MessageDigest;
import java.util.*;

/** JSON messages over RFC 6455, or the original binary framing for existing LAN clients. */
public final class LiveWire {
    private final DataInputStream in; private final DataOutputStream out;
    private final boolean web,client;
    private LiveWire(DataInputStream i,DataOutputStream o,boolean web,boolean client){in=i;out=o;this.web=web;this.client=client;}
    private static String line(DataInputStream in)throws IOException {
        StringBuilder s=new StringBuilder();for(int n=0;n<2048;n++){int b=in.read();if(b<0)throw new EOFException();if(b=='\n')return s.toString();if(b!='\r')s.append((char)b);}throw new IOException("Intestazione troppo lunga");
    }
    private static Map<String,String> headers(DataInputStream in)throws IOException {
        Map<String,String> map=new HashMap<>();
        for(int i=0;i<32;i++){String l=line(in);if(l.isEmpty())return map;int k=l.indexOf(':');if(k<1)throw new IOException("Upgrade non valido");map.put(l.substring(0,k).toLowerCase(Locale.ROOT),l.substring(k+1).strip());}
        throw new IOException("Intestazioni oltre limite");
    }
    private static String accept(String key)throws Exception {
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
    }
    public static LiveWire client(javax.net.ssl.SSLSocket s,String host,String path)throws Exception{
        var i=new DataInputStream(new BufferedInputStream(s.getInputStream()));var o=new DataOutputStream(s.getOutputStream());
        String key=Base64.getEncoder().encodeToString(Crypto.random(16));
        o.writeBytes("GET "+path+" HTTP/1.1\r\nHost: "+(host.contains(":")?"["+host+"]":host)+":"+s.getPort()+"\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: "+key+"\r\n\r\n");o.flush();
        if(!line(i).startsWith("HTTP/1.1 101"))throw new IOException("Connessione rifiutata. Verifica indirizzo, modalità e PIN stanza");
        if(!accept(key).equals(headers(i).get("sec-websocket-accept")))throw new IOException("Risposta WebSocket non valida");
        return new LiveWire(i,o,true,true);
    }
    public static LiveWire server(javax.net.ssl.SSLSocket s,java.util.function.Predicate<String> allowed)throws Exception{
        var i=new DataInputStream(new BufferedInputStream(s.getInputStream()));var o=new DataOutputStream(s.getOutputStream());
        i.mark(4);int first=i.read();i.reset();
        if(first!='G'){if(first<0||!allowed.test("/local"))throw new IOException("È richiesto l’invito stanza");return new LiveWire(i,o,false,false);}
        String[] req=line(i).split(" ");Map<String,String> h=headers(i);
        String key=h.getOrDefault("sec-websocket-key","");
        if(req.length!=3||!"GET".equals(req[0])||!"HTTP/1.1".equals(req[2])||h.containsKey("origin")||!"websocket".equalsIgnoreCase(h.get("upgrade"))||!"13".equals(h.get("sec-websocket-version"))||Base64.getDecoder().decode(key).length!=16||!allowed.test(req[1])){
            o.writeBytes("HTTP/1.1 403 Forbidden\r\nConnection: close\r\nContent-Length: 0\r\n\r\n");o.flush();throw new IOException("Invito non valido");
        }
        o.writeBytes("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "+accept(key)+"\r\n\r\n");o.flush();
        return new LiveWire(i,o,true,false);
    }
    public synchronized void write(JsonObject message)throws IOException{
        if(!web){Protocol.write(out,message);return;}
        JsonObject m=message.deepCopy();m.addProperty("protocolVersion",Protocol.VERSION);
        frame(1,Json.GSON.toJson(m).getBytes(StandardCharsets.UTF_8));
    }
    private synchronized void frame(int op,byte[] bytes)throws IOException{
        if(bytes.length>Protocol.MAX_FRAME)throw new IOException("Frame troppo grande");
        out.writeByte(128|op);int mask=client?128:0,n=bytes.length;
        if(n<126)out.writeByte(mask|n);else if(n<=65535){out.writeByte(mask|126);out.writeShort(n);}else{out.writeByte(mask|127);out.writeLong(n);}
        if(client){byte[] key=Crypto.random(4);out.write(key);byte[] copy=bytes.clone();for(int i=0;i<n;i++)copy[i]^=key[i%4];out.write(copy);}else out.write(bytes);out.flush();
    }
    public JsonObject read()throws IOException{
        if(!web)return Protocol.read(in);
        ByteArrayOutputStream all=new ByteArrayOutputStream();boolean started=false;
        while(true){
            int a=in.readUnsignedByte(),b=in.readUnsignedByte(),op=a&15;boolean fin=(a&128)!=0,mask=(b&128)!=0;
            long n=b&127;if(n==126)n=in.readUnsignedShort();else if(n==127)n=in.readLong();
            if((a&112)!=0||mask==client||n<0||n>Protocol.MAX_FRAME||all.size()+n>Protocol.MAX_FRAME||op>=8&&(!fin||n>125))throw new IOException("Frame WebSocket non valido");
            byte[] key=new byte[4];if(mask)in.readFully(key);byte[] part=new byte[(int)n];in.readFully(part);if(mask)for(int j=0;j<part.length;j++)part[j]^=key[j%4];
            if(op==8){frame(8,part);throw new EOFException();}if(op==9){frame(10,part);continue;}if(op==10)continue;
            if(op!=(started?0:1))throw new IOException("Messaggio WebSocket non valido");
            all.write(part);started=true;if(!fin)continue;
            try{var m=Json.parse(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(all.toByteArray())).toString());if(Json.l(m,"protocolVersion")!=Protocol.VERSION)throw new IOException("Versione protocollo");return m;}
            catch(RuntimeException e){throw new IOException("JSON non valido",e);}
        }
    }
}
