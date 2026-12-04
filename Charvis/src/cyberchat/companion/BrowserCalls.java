package cyberchat.companion;
import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import java.util.*;
import java.util.function.BooleanSupplier;
import static cyberchat.common.Json.*;
final class BrowserCalls {
    private final ChatController app;
    private final BooleanSupplier nativeBusy;
    private WebEvents.Inbox owner;
    private String call="", cid="", mode="", direction="";
    private final Set<String> peers=new HashSet<>();
    BrowserCalls(ChatController app, BooleanSupplier busy) {
        this.app=app;
        nativeBusy=busy;
    }
    synchronized JsonObject claim(WebEvents.Inbox session) {
        if (nativeBusy.getAsBoolean()||owner!=null&&owner!=session&&!owner.closed&&System.currentTimeMillis()-owner.touched<45000)throw new IllegalArgumentException("Un altro dispositivo gestisce le chiamate");
        if (owner!=session&&owner!=null)release(owner);
        owner=session;
        return obj();
    }
    synchronized boolean busy() {
        return !call.isEmpty();
    }
    synchronized void release(WebEvents.Inbox session) {
        if (owner!=session)return;
        for (String peer:new ArrayList<>(peers))try{
            send(cid, call, peer, "END", obj());
        } catch (Exception ignored) {
        }
        if (!call.isEmpty())app.recordCall(call, cid, mode, direction, "Terminata");
        reset();
        owner=null;
    }
    private void reset() {
        call="";
        cid="";
        peers.clear();
    }
    synchronized boolean inbound(JsonObject e) {
        if (owner==null||owner.closed||System.currentTimeMillis()-owner.touched>45000) {
            if (owner!=null) {
                var expired=owner;
                app.tasks.submit(()->release(expired));
            }return false;
        }
        if (nativeBusy.getAsBoolean())return false;
        String id=s(e, "callId"), action=s(e, "action"), from=s(e, "from"), conversation=s(e, "conversationId");
        if (!action.equals("INVITE")&&(!id.equals(call)||!conversation.equals(cid)||!peers.contains(from)))return false;
        final WebEvents.Inbox destination=owner;
        // Dispatch off the TLS reader: crypto, BUSY and history updates may perform I/O.
        app.tasks.submit(()->{
            synchronized(this) {
                try{
                    if (owner!=destination)return;
                    var data=app.crypto.decrypt(obj("id", "signal:"+s(e, "signalId"), "conversation_id", conversation, "client_id", s(e, "signalId"), "device", s(e, "fromDevice"), "payload", o(e, "payload")));
                    if (action.equals("INVITE")) {
                        if (!call.isEmpty()&&!call.equals(id)) {
                            send(conversation, id, from, "BUSY", obj());
                            return;
                        }
                        if (call.isEmpty()) {
                            call=id;
                            cid=conversation;
                            mode=s(data, "mode");
                            direction="Entrata";
                            app.recordCall(call, cid, mode, direction, "In attesa");
                        }peers.add(from);
                    }
                    destination.add("signal", obj("callId", id, "conversationId", conversation, "from", from, "action", action, "content", data));
                    if (Set.of("REJECT", "BUSY", "END").contains(action)) {
                        peers.remove(from);
                        if (peers.isEmpty()) {
                            app.recordCall(call, cid, mode, direction, action.equals("REJECT")?"Rifiutata":action.equals("BUSY")?"Occupato":"Terminata");
                            reset();
                        }
                    }
                } catch (Exception ignored) {
                    destination.add("callError", obj("text", "Segnale chiamata non disponibile"));
                }
            }
        });
        return true;
    }
    synchronized JsonObject signal(WebEvents.Inbox session, JsonObject p) throws Exception {
        if (owner!=session)throw new IllegalArgumentException("Attiva le chiamate su questo dispositivo");
        String id=require(p, "callId", 64), conv=require(p, "conversationId", 64), peer=require(p, "to", 64), action=require(p, "action", 12);
        JsonObject data=o(p, "content");
        if (!Set.of("INVITE", "ACCEPT", "REJECT", "END", "ICE", "OFFER", "ANSWER", "PEERS", "SOUND", "BUSY").contains(action))throw new IllegalArgumentException("Segnale non valido");
        if (action.equals("INVITE")) {
            if (!call.isEmpty()&&!call.equals(id))throw new IllegalArgumentException("Chiamata già in corso");
            if (call.isEmpty()) {
                call=id;
                cid=conv;
                mode=s(data, "mode");
                direction="Uscita";
                app.recordCall(id, cid, mode, direction, "In attesa");
            }
            peers.add(peer);
        }
        if (!call.equals(id)||!cid.equals(conv)||!peers.contains(peer))throw new IllegalArgumentException("Partecipante assente");
        try{
            send(conv, id, peer, action, data);
        } catch (Exception ex) {
            if (action.equals("INVITE")) {
                peers.remove(peer);
                if (peers.isEmpty()) {
                    app.recordCall(id, cid, mode, direction, "Contatto non disponibile");
                    reset();
                }
            }throw ex;
        }
        if (action.equals("ACCEPT")||action.equals("ANSWER"))app.recordCall(call, cid, mode, direction, "In corso");
        if (action.equals("END")||action.equals("REJECT")) {
            peers.remove(peer);
            if (peers.isEmpty()) {
                app.recordCall(call, cid, mode, direction, action.equals("REJECT")?"Rifiutata":"Terminata");
                reset();
            }
        }
        return obj();
    }
    private void send(String cid, String call, String to, String action, JsonObject data) throws Exception {
        String signal=id();
        var payload=app.crypto.encrypt(data, a(app.conversation(cid), "devices"), cid+":"+signal);
        app.network.call("CALL_SIGNAL", obj("conversationId", cid, "callId", call, "to", to, "action", action, "signalId", signal, "payload", payload));
    }
}
