package cyberchat.server;
import java.nio.file.*;
import java.util.Properties;
import static cyberchat.common.Json.*;
/** Host operator tool; this authority is never exposed to a demo or web account. */
public final class AgeManager {
    public static void main(String[] args) throws Exception {
        if (args.length!=2)throw new IllegalArgumentException("Uso: --age verify|revoke|lock|unlock username");
        Properties p=new Properties();
        try (var in=Files.newInputStream(Path.of("config/server.properties"))) {
            p.load(in);
        }
        update(new Database(p), args[0], args[1]);
    }
    public static void update(Database db, String action, String username) throws Exception {
        try (var c=db.connection()) {
            String uid=s(Database.one(c, "SELECT id FROM users WHERE username=?", username), "id");
            if (uid.isEmpty())throw new IllegalArgumentException("Account inesistente");
            c.setAutoCommit(false);
            CoinClub.adjustAge(c, uid, action);
            c.commit();
            System.out.println("Impostazioni età aggiornate per "+username);
        }
    }
}
