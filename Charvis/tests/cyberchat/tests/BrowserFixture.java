package cyberchat.tests;
import cyberchat.client.controller.ChatController;
import cyberchat.client.service.SocialFiles;
import cyberchat.common.*;
import cyberchat.companion.*;
import cyberchat.server.*;
import java.nio.file.*;
import java.util.*;
import static cyberchat.common.Json.*;
/** Local QA fixture with synthetic adults. Never used by the application launcher. */
public final class BrowserFixture {
    public static void main(String[] args)throws Exception{
        if (args.length!=1)throw new IllegalArgumentException("Indica una cartella temporanea di collaudo");
        Setup.ensure();
        Path out=Path.of(args[0]);
        Files.createDirectories(out);
        Path work=Files.createTempDirectory(out, "run-");
        var cfg=Setup.load();
        var sc=SocialTest.settings("config/server.properties");
        sc.setProperty("database.url", "jdbc:sqlite:"+work.resolve("server.db"));
        sc.setProperty("port", "20443");
        sc.setProperty("files.port", "20444");
        cfg.setProperty("port", "20443");
        cfg.setProperty("companion.bind", "127.0.0.1");
        cfg.setProperty("companion.address", "127.0.0.1");
        cfg.setProperty("companion.port", "0");
        for (String key:List.of("stun", "turn", "turn.username", "turn.password")) {
            String setting=System.getenv("CHARVIS_TEST_"+key.replace('.', '_').toUpperCase(Locale.ROOT));
            if (setting!=null)cfg.setProperty("media."+key, setting);
        }
        try (var server=new ServerMain(sc);
        var a=new ChatController();
        var b=new ChatController()) {
            server.start();
            SocialTest.login(a, "alice", work, cfg);
            SocialTest.login(b, "bruno", work, cfg);
            SocialTest.friends(a, b);
            String cid=s(a.network.call("CONVERSATION_CREATE", obj("kind", "direct", "members", List.of(b.userId))), "id");
            a.syncBlocking();
            b.syncBlocking();
            a.sendBlocking(cid, "text", obj("text", "Prova dalla chat desktop"), "", 0);
            SocialTest.soc(a, "AGE_DECLARE", "birth", "1990-01-01");
            SocialTest.soc(b, "AGE_DECLARE", "birth", "1991-01-01");
            AgeManager.update(server.db, "verify", "alice");
            AgeManager.update(server.db, "verify", "bruno");
            var post=SocialTest.soc(a, "POST_CREATE", "kind", "reel", "caption", "Carbonio in movimento", "alternative", "Due anelli metallici intrecciati su una griglia verde.", "silent", true, "mime", "video/mp4", "nonce", "fixture-reel");
            new SocialFiles(a).transfer(s(post, "id"), Files.readAllBytes(Path.of("assets/demo-reel.mp4")));
            var identity=LocalHttps.load(cfg);
            try (var reader=new ReelPlayer(a);var ag=new MobileGateway(a, cfg, identity.context(), identity.address(), ()->false);
            var bg=new MobileGateway(b, cfg, identity.context(), identity.address(), ()->false)) {
                for (;;) {
                    Path keyfile=out.resolve("pair.json");
                    var keys=obj("reader",reader.url("feed").toString(),"alice", "https://localhost:"+ag.port(), "bruno", "https://localhost:"+bg.port(), "aCode", ag.newCode(), "bCode", bg.newCode(), "cid", cid, "aId", a.userId, "bId", b.userId, "post", s(post, "id"), "ca", identity.authority().toAbsolutePath().toString());
                    var tmp=Files.createTempFile(out, "keys", ".json");
                    Files.writeString(tmp, GSON.toJson(keys));
                    Files.move(tmp, keyfile, StandardCopyOption.REPLACE_EXISTING);
                    System.out.println("Browser fixture pronta");
                    while (!Files.exists(out.resolve("renew"))&&!Files.exists(out.resolve("stop")))Thread.sleep(250);
                    if (Files.exists(out.resolve("stop")))break;
                    Files.deleteIfExists(out.resolve("renew"));
                }
            }
        }
    }
}
