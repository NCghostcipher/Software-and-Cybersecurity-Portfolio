package cyberchat.client.service;
import cyberchat.client.controller.ChatController;
import com.google.gson.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static cyberchat.common.Json.*;
public final class Sharing {
    private final ChatController app;
    public Sharing(ChatController app) {
        this.app=app;
    }
    public JsonObject find(String cid, String id) {
        for (JsonElement e:a(app.conversation(cid), "items"))if (s(e.getAsJsonObject(), "id").equals(id))return e.getAsJsonObject();
        throw new IllegalArgumentException("Messaggio non disponibile");
    }
    public JsonObject forward(String from, List<String> messages, List<String> destinations, String batch) throws Exception {
        if (messages.isEmpty()||messages.size()>25||destinations.isEmpty()||destinations.size()>8||batch.isBlank())throw new IllegalArgumentException("Seleziona da 1 a 25 messaggi e da 1 a 8 chat");
        Set<String> wanted=new LinkedHashSet<>(messages);
        List<JsonObject> ordered=new ArrayList<>();
        for (JsonElement value:a(app.conversation(from), "items")) {
            JsonObject m=value.getAsJsonObject();
            if (wanted.remove(s(m, "id")))ordered.add(m);
        }
        if (!wanted.isEmpty())throw new IllegalArgumentException("Uno dei messaggi non è più disponibile");
        int sent=0;
        for (String cid:new LinkedHashSet<>(destinations))for (JsonObject m:ordered) {
            String token=UUID.nameUUIDFromBytes((batch+"|"+cid+"|"+s(m, "id")).getBytes(StandardCharsets.UTF_8)).toString();
            sendOnce(cid, s(m, "kind"), token, ()->{
                JsonObject data=o(m, "content").deepCopy();
                if (b(data, "deleted")||b(data, "unavailable"))throw new IllegalArgumentException("Messaggio eliminato o illeggibile");
                if (s(m, "kind").equals("file")) {
                    FileTransferService files=new FileTransferService(app);
                    byte[] plain=files.read(from, data, n->{
                    });
                    JsonObject fresh=files.uploadBytes(cid, s(data, "name"), s(data, "mime"), plain, n->{
                    });
                    fresh.entrySet().forEach(e->data.add(e.getKey(), e.getValue()));
                }
                data.remove("replyId");
                data.remove("replyText");
                data.addProperty("forwarded", true);
                return data;
            });
            sent++;
        }app.syncBlocking();
        return obj("sent", sent);
    }
    @FunctionalInterface public interface Content {
        JsonObject build() throws Exception;
    }
    public JsonObject sendOnce(String cid, String kind, String nonce, Content factory) throws Exception {
        if (nonce.length()>64||nonce.isBlank())throw new IllegalArgumentException("Identificatore non valido");
        JsonObject cv=app.conversation(cid);
        if (cv.isEmpty())throw new IllegalArgumentException("Chat non disponibile");
        String id=UUID.nameUUIDFromBytes((app.crypto.deviceId+"|"+cid+"|"+nonce).getBytes(StandardCharsets.UTF_8)).toString();
        JsonObject book=app.vault.get("share-journal"), entry=o(book, id);
        if (entry.has("ack"))return o(entry, "ack");
        if (!entry.has("payload")) {
            entry=obj("clientMessageId", id, "conversationId", cid, "kind", kind, "revision", l(cv, "revision"), "payload", app.crypto.encrypt(factory.build(), a(cv, "devices"), cid+":"+id));
            book.add(id, entry);
            app.vault.put("share-journal", book);
        }
        JsonObject ack=app.network.call("MESSAGE_SEND", entry);
        book.add(id, obj("ack", ack));
        if (book.size()>1000) {
            var it=book.entrySet().iterator();
            while (book.size()>800&&it.hasNext()) {
                var old=it.next();
                if (!old.getKey().equals(id)&&old.getValue().getAsJsonObject().has("ack"))it.remove();
            }
        }
        app.vault.put("share-journal", book);
        return ack;
    }
}
