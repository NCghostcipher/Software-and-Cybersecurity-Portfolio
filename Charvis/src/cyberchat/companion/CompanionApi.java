package cyberchat.companion;
import com.google.gson.*;
import cyberchat.client.controller.ChatController;
import cyberchat.client.service.*;
import java.util.*;
import static cyberchat.common.Json.*;
final class CompanionApi {
    final ChatController app;
    final Sharing sharing;
    final SocialFiles media;
    final Properties cfg;
    CompanionApi(ChatController app, Properties cfg) {
        this.app=app;
        this.cfg=cfg;
        sharing=new Sharing(app);
        media=new SocialFiles(app);
    }
    private JsonObject state() {
        var snap=app.snapshot;
        var chats=new JsonArray();
        for (var v:a(snap, "conversations")) {
            var c=v.getAsJsonObject();
            var items=a(c, "items");
            var members=new JsonArray();
            for (var e:a(c, "members")) {
                var m=e.getAsJsonObject();
                members.add(obj("id", s(m, "id"), "name", s(m, "name"), "online", app.online(s(m, "id"))));
            }
            chats.add(obj("id", s(c, "id"), "name", app.conversationName(c), "kind", s(c, "kind"), "role", s(c, "role"), "members", members, "streak", o(c, "streak"), "last", items.isEmpty()?"":s(o(items.get(items.size()-1).getAsJsonObject(), "content"), "text")));
        }
        var ice=new JsonArray();
        for (String type:List.of("stun", "turn")) {
            String url=cfg.getProperty("media."+type, "");
            if (!url.isBlank())ice.add(type.equals("stun")?obj("urls", url):obj("urls", url, "username", cfg.getProperty("media.turn.username", ""), "credential", cfg.getProperty("media.turn.password", "")));
        }
        return obj("me", o(snap, "user"), "chats", chats, "relations", a(snap, "relations"), "online", a(snap, "online"), "statuses", a(snap, "statuses"), "history", app.calls(), "ice", ice);
    }
    JsonObject execute(String op, JsonObject p) throws Exception {
        switch (op) {
            case "state": return state();
            case "phone_state": {var full=state();var me=o(full,"me");var chats=a(full,"chats");for(var row:chats)row.getAsJsonObject().remove("streak");
                var friends=new JsonArray();for(var item:a(full,"relations")){var r=item.getAsJsonObject();if(s(r,"state").equals("accepted"))friends.add(obj("other",s(r,"other"),"name",s(r,"name"),"state","accepted"));}
                return obj("me",obj("id",s(me,"id"),"name",s(me,"name")),"chats",chats,"relations",friends,"ice",a(full,"ice"));}
            case "phone_direct": {String peer=require(p,"user",64);if(!app.relation(peer).equals("accepted"))throw new IllegalArgumentException("Seleziona un amico accettato.");
                var cv=app.network.call("CONVERSATION_CREATE",obj("kind","direct","members",List.of(peer)));app.syncBlocking();return cv;}

            case "typing": {String cid=require(p,"conversationId",64);if(app.conversation(cid).isEmpty())throw new IllegalArgumentException("Chat non disponibile");
                if(b(app.theme(cid),"typing"))app.typing(cid,b(p,"active"));return obj();}

            case "thread": {
                JsonObject cv=app.conversation(require(p, "conversationId", 64));
                if (cv.isEmpty())throw new IllegalArgumentException("Chat non disponibile");
                var rows=new JsonArray();
                for (var e:a(cv, "items")) {
                    var m=e.getAsJsonObject();
                    var content=o(m, "content").deepCopy();
                    content.remove("key");
                    content.remove("blob");
                    content.remove("hash");
                    rows.add(obj("id", s(m, "id"), "sender", s(m, "sender"), "name", app.name(s(m, "sender")), "kind", s(m, "kind"), "created", l(m, "created"), "data", content, "votes", o(m, "votes"), "reactions", o(m, "reactions"), "rsvp", o(m, "rsvp")));
                }
                var items=a(cv, "items");
                if (!items.isEmpty()&&b(app.theme(s(cv, "id")), "readReceipts"))app.network.request("RECEIPT", obj("conversationId", s(cv, "id"), "sequence", l(items.get(items.size()-1).getAsJsonObject(), "sequence"), "read", true));
                return obj("items", rows, "streak", o(cv, "streak"));
            }
            case "say": {
                String cid=require(p, "conversationId", 64), kind=require(p, "kind", 10);
                JsonObject data=o(p, "data");
                require(data, "text", 4000);
                if (!Set.of("text", "poll", "event").contains(kind))throw new IllegalArgumentException("Tipo messaggio non valido");
                if (kind.equals("poll")&&(a(data, "options").size()<2||a(data, "options").size()>10))throw new IllegalArgumentException("Servono da 2 a 10 opzioni");
                var result=sharing.sendOnce(cid, kind, require(p, "nonce", 64), ()->data);
                app.syncBlocking();
                return result;
            }
            case "act": {
                String kind=require(p, "kind", 10);
                if (!Set.of("vote", "reaction", "rsvp", "edit", "delete", "pin").contains(kind))throw new IllegalArgumentException("Azione messaggio non valida");
                String cid=require(p, "conversationId", 64), target=require(p, "target", 64);
                sharing.find(cid, target);
                app.sendBlocking(cid, kind, o(p, "data"), target, 0);
                return obj();
            }
            case "forward": return sharing.forward(require(p, "from", 64), strings(a(p, "messages")), strings(a(p, "destinations")), require(p, "nonce", 64));
            case "social": return app.network.call("SOCIAL", p);
            case "command": {
                String type=require(p, "type", 32);
                if (!Set.of("CONTACT", "CONVERSATION_CREATE", "STATUS_CREATE", "STATUS_DELETE", "PROFILE", "SEARCH_USERS", "GROUP").contains(type))throw new IllegalArgumentException("Comando non disponibile");
                JsonObject result=app.network.call(type, o(p, "data"));
                app.syncBlocking();
                return result;
            }
            default: throw new IllegalArgumentException("Operazione sconosciuta");
        }
    }
}
