package cyberchat.client.service;
import cyberchat.client.controller.ChatController;
import cyberchat.common.*;
import java.io.*;
import static cyberchat.common.Json.*;
public final class SocialFiles {
    public static final int LIMIT=24*1024*1024;
    private final ChatController app;
    public SocialFiles(ChatController app) {
        this.app=app;
    }
    public byte[] transfer(String post, byte[] upload) throws Exception {
        var t=app.network.call("SOCIAL_MEDIA_TICKET", obj("post", post, "op", upload==null?"get":"put"));
        try (var socket=Tls.connect(app.network.tls, app.network.host, (int)l(t, "port"));
        var in=new DataInputStream(socket.getInputStream());
        var out=new DataOutputStream(socket.getOutputStream())) {
            Protocol.write(out, obj("ticket", s(t, "ticket"), "size", upload==null?0:upload.length));
            if (upload!=null) {
                out.write(upload);
                out.flush();
            }
            var answer=Protocol.read(in);
            if (!b(answer, "ok"))throw new IllegalArgumentException(s(answer, "error"));
            if (upload!=null)return new byte[0];
            long n=l(answer, "size");
            if (n<1||n>LIMIT)throw new IOException("Dimensione media non valida");
            byte[] data=new byte[(int)n];
            in.readFully(data);
            return data;
        }
    }
}
