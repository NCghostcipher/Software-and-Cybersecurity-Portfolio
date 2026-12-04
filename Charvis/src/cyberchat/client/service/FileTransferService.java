package cyberchat.client.service;

import cyberchat.client.controller.ChatController;
import cyberchat.common.*;
import com.google.gson.*;
import javax.net.ssl.*;
import java.io.*;
import java.nio.file.*;
import java.util.function.*;
import static cyberchat.common.Json.*;

public final class FileTransferService {
    private final ChatController app;
    public FileTransferService(ChatController app){this.app=app;}
    public JsonObject upload(String cid,Path file,IntConsumer progress) throws Exception {
        long size=Files.size(file);if(size>50L*1024*1024)throw new IllegalArgumentException("Il limite per file è 50 MiB");
        return uploadBytes(cid,file.getFileName().toString(),Files.probeContentType(file),Files.readAllBytes(file),progress);
    }
    public JsonObject uploadBytes(String cid,String name,String mime,byte[] plain,IntConsumer progress) throws Exception {
        long size=plain.length;if(size>50L*1024*1024)throw new IllegalArgumentException("Massimo 50 MiB");
        byte[] key=Crypto.random(32),sealed=Crypto.seal(key,plain,"CyberChatAttachment/v1");JsonObject ticket=app.network.call("FILE_TICKET",obj("conversationId",cid,"op","upload"));
        try(SSLSocket s=Tls.connect(app.network.tls,app.network.host,(int)l(ticket,"port"))){DataOutputStream out=new DataOutputStream(s.getOutputStream());DataInputStream in=new DataInputStream(s.getInputStream());Protocol.write(out,obj("ticket",s(ticket,"ticket"),"size",sealed.length,"hash",Crypto.sha(sealed)));
            for(int offset=0;offset<sealed.length;offset+=65536){int n=Math.min(65536,sealed.length-offset);out.write(sealed,offset,n);progress.accept((offset+n)*100/sealed.length);}out.flush();JsonObject r=Protocol.read(in);if(!b(r,"ok"))throw new IOException("Trasferimento non completato");
        }
        JsonObject content=obj("text",name,"name",name,"size",size,"blob",s(ticket,"blob"),"key",Crypto.b64(key),"hash",Crypto.sha(sealed),"mime",mime);
        if(name.toLowerCase(java.util.Locale.ROOT).matches(".*[.](png|jpg|jpeg|bmp|gif)")){
            try(InputStream input=new ByteArrayInputStream(plain)){content.addProperty("preview",cyberchat.client.ui.ChatMedia.thumbnail(input,180));}catch(IOException ignored){}
        }
        return content;
    }
    public void download(String cid,JsonObject content,Path destination,IntConsumer progress) throws Exception {
        byte[] plain=read(cid,content,progress);Path tmp=destination.resolveSibling(destination.getFileName()+".cyber-part");Files.write(tmp,plain);Files.move(tmp,destination,StandardCopyOption.REPLACE_EXISTING);
    }
    public byte[] read(String cid,JsonObject content,IntConsumer progress) throws Exception {
        JsonObject ticket=app.network.call("FILE_TICKET",obj("conversationId",cid,"op","download","blob",s(content,"blob")));
        try(SSLSocket socket=Tls.connect(app.network.tls,app.network.host,(int)l(ticket,"port"))){DataOutputStream out=new DataOutputStream(socket.getOutputStream());DataInputStream in=new DataInputStream(socket.getInputStream());Protocol.write(out,obj("ticket",s(ticket,"ticket")));JsonObject r=Protocol.read(in);long n=l(r,"size");if(n<28||n>50L*1024*1024+28)throw new IOException("Dimensione non valida");ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[65536];long left=n;while(left>0){int count=in.read(buffer,0,(int)Math.min(buffer.length,left));if(count<0)throw new EOFException();bytes.write(buffer,0,count);left-=count;progress.accept((int)((n-left)*100/n));}byte[] sealed=bytes.toByteArray();if(!Crypto.sha(sealed).equals(s(content,"hash")))throw new IOException("Integrità dell'allegato non valida");byte[] plain=Crypto.open(Crypto.un64(s(content,"key")),sealed,"CyberChatAttachment/v1");return plain;}
    }
}
