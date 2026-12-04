package cyberchat.tests;
import com.google.gson.*;
import cyberchat.common.*;
import cyberchat.server.*;
import cyberchat.client.controller.ChatController;
import cyberchat.client.service.*;
import cyberchat.client.media.Sounds;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static cyberchat.common.Json.*;
public final class SocialTest {
    static int total;
    interface Job{
        void run()throws Exception;
    }
    static void ok(boolean yes, String label) {
        if (!yes)throw new AssertionError(label);
        System.out.println("PASS "+(++total)+" "+label);
    }
    static void reject(String label, Job job)throws Exception{
        try{
            job.run();
        } catch (Exception expected) {
            ok(true, label);
            return;
        }throw new AssertionError(label);
    }
    static JsonObject soc(ChatController c, String op, Object...pairs)throws Exception{
        var p=obj(pairs);
        p.addProperty("op", op);
        return c.network.call("SOCIAL", p);
    }
    public static Properties settings(String path)throws Exception{
        Properties p=new Properties();
        try (var in=Files.newInputStream(Path.of(path))) {
            p.load(in);
        }return p;
    }
    public static void login(ChatController c, String name, Path folder, Properties cfg)throws Exception{
        int port=Integer.parseInt(cfg.getProperty("port"));
        c.onError=e->{
        };
        c.network.connect("localhost", port, Path.of(cfg.getProperty("tls.truststore")), cfg.getProperty("tls.password"));
        c.network.call("REGISTER", obj("username", name, "name", name, "password", cyberchat.tests.TestSecrets.PRIMARY));
        c.loginBlocking(name, cyberchat.tests.TestSecrets.PRIMARY, "", "localhost", port, folder.resolve(name), cfg);
    }
    public static void friends(ChatController a, ChatController b)throws Exception{
        a.network.call("CONTACT", obj("other", b.userId, "action", "request"));
        b.network.call("CONTACT", obj("other", a.userId, "action", "accept"));
    }
    public static void main(String[] args)throws Exception{
        Setup.ensure();
        Path dir=Files.createTempDirectory("charvis-social-test");
        var cfg=Setup.load();
        var sc=settings("config/server.properties");
        sc.setProperty("database.url", "jdbc:sqlite:"+dir.resolve("server.db"));
        sc.setProperty("port", "19443");
        sc.setProperty("files.port", "19444");
        cfg.setProperty("port", "19443");
        sc.setProperty("club.verifyAge","true");
        try (var server=new ServerMain(sc);
        var a=new ChatController();
        var b=new ChatController();
        var c=new ChatController()) {
            server.start();
            login(a, "alice", dir, cfg);
            login(b, "bruno", dir, cfg);
            login(c, "carla", dir, cfg);
            friends(a, b);
            friends(a, c);
            String cid=s(a.network.call("CONVERSATION_CREATE", obj("kind", "direct", "members", List.of(b.userId))), "id");
            String group=s(a.network.call("CONVERSATION_CREATE", obj("kind", "group", "name", "Gruppo", "members", List.of(c.userId))), "id");
            a.syncBlocking();
            b.syncBlocking();
            c.syncBlocking();
            reject("Uovo rifiutato nel gruppo", ()->soc(a, "STREAK", "conversationId", group, "action", "send"));
            soc(a, "STREAK", "conversationId", cid, "action", "send");
            reject("Il mittente non accetta il proprio uovo", ()->soc(a, "STREAK", "conversationId", cid, "action", "accept"));
            reject("Membro esterno escluso dalla streak", ()->soc(c, "STREAK", "conversationId", cid, "action", "accept"));
            soc(b, "STREAK", "conversationId", cid, "action", "decline");
            soc(b, "STREAK", "conversationId", cid, "action", "send");
            soc(a, "STREAK", "conversationId", cid, "action", "accept");
            a.sendBlocking(cid, "text", obj("text", "Primo"), "", 0);
            a.sendBlocking(cid, "text", obj("text", "Secondo"), "", 0);
            ok(l(o(a.conversation(cid), "streak"), "days")==0, "Una sola persona non completa il giorno");
            b.sendBlocking(cid, "text", obj("text", "Ricambio"), "", 0);
            b.sendBlocking(cid, "text", obj("text", "Ancora"), "", 0);
            ok(l(o(b.conversation(cid), "streak"), "days")==1, "Due partecipanti, un giorno anche dopo altri messaggi");
            reject("Sfondo anticipato rifiutato", ()->soc(b, "STREAK", "conversationId", cid, "action", "wall", "tier", 10));
            try (var db=server.db.connection()) {
                db.setAutoCommit(false);
                long today=Streaks.day(System.currentTimeMillis());
                for (int d=1;d<300;d++) {
                    Streaks.record(db, cid, a.userId, today+d);
                    Streaks.record(db, cid, b.userId, today+d);
                }db.commit();
                db.setAutoCommit(true);
                ok(l(Database.one(db, "SELECT best FROM streaks WHERE conversation_id=?", cid), "best")==300, "300 giorni distinti di attività reciproca simulati");
                for (int tier:Streaks.TIERS)ok(l(soc(a, "STREAK", "conversationId", cid, "action", "wall", "tier", tier), "wallpaper")==tier, "Sfondo "+tier+" sbloccato");
                db.setAutoCommit(false);
                Streaks.record(db, cid, a.userId, today+302);
                Streaks.record(db, cid, b.userId, today+302);
                db.commit();
                ok(l(Database.one(db, "SELECT days FROM streaks WHERE conversation_id=?", cid), "days")==1, "Interruzione azzera il conteggio senza perdere gli sblocchi");
            }
            reject("Area chiusa prima della dichiarazione", ()->soc(a, "COIN_HOME"));
            soc(c, "AGE_DECLARE", "birth", "2020-04-03");
            soc(c, "AGE_DECLARE", "birth", "1990-01-01");
            reject("Seconda dichiarazione non aggira l'età", ()->AgeManager.update(server.db, "verify", "carla"));
            for (var user:List.of(a, b)) {
                soc(user, "AGE_DECLARE", "birth", "1994-01-01");
                reject("Autodichiarazione insufficiente", ()->soc(user, "COIN_HOME"));
            }
            AgeManager.update(server.db, "verify", "alice");
            AgeManager.update(server.db, "verify", "bruno");
            ok(l(soc(a, "COIN_HOME"), "balance")==100, "Dotazione iniziale unica");
            soc(a, "COIN_HOME");
            reject("Invito a minore respinto", ()->soc(a, "COIN_CREATE", "guest", c.userId, "side", "testa", "stake", 5, "nonce", id()));
            var t=soc(a, "COIN_CREATE", "guest", b.userId, "side", "testa", "stake", 10, "nonce", "partita-1");
            String tid=s(t, "id");
            ok(s(soc(a, "COIN_CREATE", "guest", b.userId, "side", "testa", "stake", 10, "nonce", "partita-1"), "id").equals(tid), "Invito idempotente");
            reject("Il lancio richiede accettazione", ()->soc(a, "COIN_FLIP", "table", tid));
            soc(b, "COIN_ACCEPT", "table", tid);
            soc(b, "COIN_CHAT", "table", tid, "text", "Pronto", "nonce", "m1");
            soc(b, "COIN_CHAT", "table", tid, "text", "Pronto", "nonce", "m1");
            ok(a(soc(a, "COIN_INFO", "table", tid), "chat").size()==1, "Chat riservata del tavolo e retry unico");
            try (var ex=Executors.newVirtualThreadPerTaskExecutor()) {
                var r1=ex.submit(()->soc(a, "COIN_FLIP", "table", tid));
                var r2=ex.submit(()->soc(a, "COIN_FLIP", "table", tid));
                ok(s(r1.get(), "result").equals(s(r2.get(), "result")), "Due lanci simultanei danno un solo esito");
            }
            ok(l(soc(a, "COIN_HOME"), "balance")+l(soc(b, "COIN_HOME"), "balance")==200, "Puntate e premio conservano le monete multiplayer");
            try (var db=server.db.connection()) {
                ok(l(Database.one(db, "SELECT COUNT(*) n FROM coin_ledger WHERE reference=?", tid), "n")==3, "Due addebiti e un solo accredito");
            }
            var t2=soc(b, "COIN_CREATE", "guest", a.userId, "side", "croce", "stake", 4, "nonce", id());
            AgeManager.update(server.db, "lock", "bruno");
            reject("Blocco parentale immediato", ()->soc(b, "COIN_HOME"));
            AgeManager.update(server.db, "unlock", "bruno");
            ok(s(soc(a, "COIN_INFO", "table", s(t2, "id")), "state").equals("cancelled"), "Il blocco annulla il tavolo aperto");
            var solo=soc(a, "COIN_CREATE", "side", "croce", "stake", 4, "nonce", id());
            ok(s(soc(a, "COIN_FLIP", "table", s(solo, "id")), "state").equals("done"), "Gioco in solitaria");
            var pic=java.util.Base64.getEncoder().encodeToString(Files.readAllBytes(Path.of("assets/logo-32.png")));
            soc(a, "PROFILE_SAVE", "name", "Alice", "bio", "Laboratorio", "photo", pic, "tags", List.of("java", "foto"));
            soc(b, "INTERESTS", "tags", List.of("java"));
            ok(s(soc(b, "PERSON", "user", a.userId), "photo").equals(pic), "Bio, foto e interessi salvati sul profilo comune");
            ok(a(soc(b, "SUGGEST"), "items").asList().stream().anyMatch(e->s(e.getAsJsonObject(), "id").equals(a.userId)&&l(e.getAsJsonObject(), "common_tags")==1), "Persone suggerite per interessi");
            soc(b, "FOLLOW", "user", a.userId, "on", true);
            soc(b, "FOLLOW", "user", a.userId, "on", true);
            ok(l(soc(a, "PERSON"), "followers")==1&&a(soc(a, "PEOPLE", "user", a.userId, "direction", "followers"), "items").size()==1, "Follower e lista coerenti dopo retry");
            var reel=soc(a, "POST_CREATE", "kind", "reel", "mime", "video/mp4", "caption", "Prova", "alternative", "Anelli in movimento", "silent", true, "nonce", "r1");
            String post=s(reel, "id");
            reject("Un reel incompleto non è pubblico", ()->soc(b, "POST", "post", post));
            var files=new SocialFiles(a);
            reject("File estraneo rifiutato dal validatore MP4", ()->files.transfer(post, new byte[128]));
            byte[] video=Files.readAllBytes(Path.of("assets/demo-reel.mp4"));
            files.transfer(post, video);
            ok(Arrays.equals(video, new SocialFiles(b).transfer(post, null)), "MP4 validato, pubblicato e ricevuto da un altro profilo");
            soc(b, "LIKE", "post", post, "on", true);
            soc(b, "COMMENT", "post", post, "text", "Bellissimo", "nonce", "c1");
            ok(l(soc(a, "POST", "post", post), "likes")==1&&a(soc(a, "COMMENTS", "post", post), "items").size()==1, "Like e commento visibili all'autore");
            for (int i=0;i<9;i++)soc(a, "POST_CREATE", "kind", "post", "caption", "Post "+i, "nonce", "text-"+i);
            JsonArray first=a(soc(b, "FEED"), "items");
            var marker=first.get(7).getAsJsonObject();
            JsonArray second=a(soc(b, "FEED", "before", l(marker, "created"), "cursor", s(marker, "id")), "items");
            Set<String> all=new HashSet<>();
            for (var page:List.of(first, second))for (var v:page)all.add(s(v.getAsJsonObject(), "id"));
            ok(first.size()==8&&second.size()==2&&all.size()==10, "Paginazione senza salti o duplicati");
            ok(a(soc(b, "FEED", "kind", "reel"), "items").size()==1, "Feed verticale filtra i video");
            var service=new FileTransferService(a);
            byte[] original="prova allegato".getBytes();
            var file=service.uploadBytes(cid, "prova.txt", "text/plain", original, n->{
            });
            a.sendBlocking(cid, "file", file, "", 0);
            a.syncBlocking();
            var items=a(a.conversation(cid), "items");
            String attach=s(items.get(items.size()-1).getAsJsonObject(), "id");
            var ids=List.of(s(items.get(0).getAsJsonObject(), "id"), attach);
            Sharing share=new Sharing(a);
            share.forward(cid, ids, List.of(group), "batch");
            share.forward(cid, ids, List.of(group), "batch");
            c.syncBlocking();
            JsonArray copied=a(c.conversation(group), "items");
            ok(copied.size()==2&&b(o(copied.get(0).getAsJsonObject(), "content"), "forwarded"), "Inoltro multiplo ordinato e retry senza duplicati");
            var content=o(copied.get(1).getAsJsonObject(), "content");
            ok(!s(content, "blob").equals(s(file, "blob"))&&Arrays.equals(original, new FileTransferService(c).read(group, content, n->{
            })), "Allegato ricifrato e apribile dal nuovo destinatario");
            ok(a(soc(b, "SOUNDS"), "items").size()==3&&Sounds.wav("orbit").length>1000, "Catalogo soundboard e generazione audio PCM/WAV");
            b.network.call("CONTACT", obj("other", a.userId, "action", "block"));
            reject("Blocco applicato al download del reel", ()->new SocialFiles(b).transfer(post, null));
            ok(a(soc(b, "FEED"), "items").isEmpty()&&l(soc(a, "PERSON"), "followers")==0, "Blocco rimuove follow e contenuti dal feed");
            reject("Tavolo tra utenti bloccati inaccessibile", ()->soc(a, "COIN_INFO", "table", tid));
            reject("Invito al tavolo senza amicizia rifiutato", ()->soc(a, "COIN_CREATE", "guest", b.userId, "stake", 5, "side", "testa", "nonce", id()));
            soc(a, "POST_DELETE", "post", post);
            reject("Media eliminato non recuperabile", ()->new SocialFiles(a).transfer(post, null));
        }System.out.println(total+" verifiche social superate.");
    }
}
