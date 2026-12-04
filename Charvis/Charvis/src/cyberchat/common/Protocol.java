package cyberchat.common;

import com.google.gson.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;

/** Four byte network-order length plus a versioned UTF-8 JSON object. */
public final class Protocol {
    public static final int VERSION=1, MAX_FRAME=256*1024;
    private Protocol() {}
    public static JsonObject read(DataInputStream in) throws IOException {
        int n=in.readInt();if(n<2||n>MAX_FRAME)throw new IOException("Dimensione frame non valida");
        byte[] data=new byte[n];in.readFully(data);
        try {
            String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data)).toString();
            JsonObject o=Json.parse(s);
            if(Json.l(o,"protocolVersion")!=VERSION)throw new IOException("Versione protocollo non compatibile");return o;
        } catch(RuntimeException|CharacterCodingException e){throw new IOException("JSON non valido",e);}
    }
    public static void write(DataOutputStream out,JsonObject o) throws IOException {
        JsonObject frame=o.deepCopy();frame.addProperty("protocolVersion",VERSION);byte[] data=Json.GSON.toJson(frame).getBytes(StandardCharsets.UTF_8);
        if(data.length>MAX_FRAME)throw new IOException("Richiesta troppo grande");out.writeInt(data.length);out.write(data);out.flush();
    }
}
